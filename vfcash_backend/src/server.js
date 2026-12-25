'use strict';

const http = require('node:http');
const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const { URL } = require('node:url');

const {
  createDatabase,
  writeAudit,
  getSetting,
  setSetting,
  hashPassword,
  verifyPassword,
  hashToken,
  withTransaction
} = require('./db');
const { getPaymentProvider } = require('./paymentProvider');
const {
  normalizeEgyptPhone,
  normalizeTxRef,
  sanitizeDisplayName,
  generateOrderCode,
  saveReceiptImage,
  resolveSafeUploadPath
} = require('./validators');

const MAX_JSON_BODY = 6 * 1024 * 1024; // 6 MB (safe headroom for base64 of <=3 MB image + JSON fields)

function createApp(options = {}) {
  const dbPath = options.dbPath || process.env.DB_PATH || path.join(__dirname, '..', 'data', 'vfcash.sqlite');
  const uploadsDir = options.uploadsDir || path.join(path.dirname(path.resolve(dbPath)), 'uploads');
  const adminHtmlPath = path.join(__dirname, '..', 'public', 'admin.html');
  const sessionSecret = process.env.SESSION_SECRET || crypto.randomBytes(32).toString('hex');
  const allowedOrigins = (process.env.ALLOWED_ORIGINS || '')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean);

  fs.mkdirSync(uploadsDir, { recursive: true });
  const db = createDatabase(dbPath);

  // Simple in-memory sliding-window rate limiter
  const rateBuckets = new Map();
  function checkRateLimit(bucketKey, maxHits, windowMs) {
    const now = Date.now();
    const list = (rateBuckets.get(bucketKey) || []).filter((t) => now - t < windowMs);
    if (list.length >= maxHits) {
      rateBuckets.set(bucketKey, list);
      return false;
    }
    list.push(now);
    rateBuckets.set(bucketKey, list);
    return true;
  }

  // Signed stateless admin session tokens (held in browser memory only)
  function signAdminToken(username = 'admin') {
    const payload = Buffer.from(JSON.stringify({
      sub: username,
      role: 'admin',
      exp: Date.now() + 8 * 60 * 60 * 1000
    })).toString('base64url');
    const sig = crypto.createHmac('sha256', sessionSecret).update(payload).digest('base64url');
    return `${payload}.${sig}`;
  }

  function verifyAdminToken(req) {
    const header = req.headers.authorization || '';
    if (!header.startsWith('Bearer ')) return null;
    const token = header.slice(7).trim();
    const dot = token.indexOf('.');
    if (dot <= 0) return null;
    const payload = token.slice(0, dot);
    const sig = token.slice(dot + 1);
    const expected = crypto.createHmac('sha256', sessionSecret).update(payload).digest('base64url');
    const a = Buffer.from(sig);
    const b = Buffer.from(expected);
    if (a.length !== b.length || !crypto.timingSafeEqual(a, b)) return null;
    try {
      const data = JSON.parse(Buffer.from(payload, 'base64url').toString('utf8'));
      if (data.role !== 'admin' || typeof data.exp !== 'number' || data.exp < Date.now()) return null;
      return data;
    } catch {
      return null;
    }
  }

  function isEnvAdminPasswordSet() {
    return Boolean(process.env.ADMIN_PASSWORD && process.env.ADMIN_PASSWORD.trim().length > 0);
  }

  function getStoredAdminHash() {
    const val = getSetting(db, 'admin_password_hash', '');
    return val.startsWith('scrypt:') ? val : null;
  }

  function isAdminConfigured() {
    return isEnvAdminPasswordSet() || Boolean(getStoredAdminHash());
  }

  function verifyAdminPassword(candidate) {
    if (typeof candidate !== 'string' || candidate.length === 0) return false;
    if (isEnvAdminPasswordSet()) {
      const expected = Buffer.from(process.env.ADMIN_PASSWORD);
      const actual = Buffer.from(candidate);
      if (expected.length !== actual.length) return false;
      return crypto.timingSafeEqual(expected, actual);
    }
    const storedHash = getStoredAdminHash();
    if (!storedHash) return false;
    return verifyPassword(candidate, storedHash);
  }

  function getClientIp(req) {
    const fwd = String(req.headers['x-forwarded-for'] || '').split(',')[0].trim();
    return fwd || req.socket.remoteAddress || 'unknown';
  }

  function expireStaleOrders() {
    const now = Date.now();
    const res = db.prepare(`
      UPDATE orders
      SET status = 'EXPIRED', updated_at = ?
      WHERE status = 'AWAITING_PAYMENT' AND expires_at < ?
    `).run(now, now);
    return res.changes;
  }

  function setSecurityHeaders(req, res) {
    res.setHeader('X-Content-Type-Options', 'nosniff');
    res.setHeader('Referrer-Policy', 'strict-origin-when-cross-origin');
    const origin = req.headers.origin;
    if (origin && allowedOrigins.includes(origin)) {
      res.setHeader('Access-Control-Allow-Origin', origin);
      res.setHeader('Vary', 'Origin');
      res.setHeader('Access-Control-Allow-Headers', 'Content-Type, Authorization, X-Player-Token');
      res.setHeader('Access-Control-Allow-Methods', 'GET, POST, PUT, PATCH, DELETE, OPTIONS');
    }
  }

  function sendJson(res, statusCode, body) {
    const json = JSON.stringify(body);
    res.writeHead(statusCode, {
      'Content-Type': 'application/json; charset=utf-8',
      'Cache-Control': 'no-store'
    });
    res.end(json);
  }

  function readJsonBody(req) {
    return new Promise((resolve, reject) => {
      let size = 0;
      let settled = false;
      const chunks = [];
      const fail = (err) => {
        if (settled) return;
        settled = true;
        reject(err);
      };
      req.on('data', (chunk) => {
        if (settled) return;
        size += chunk.length;
        if (size > MAX_JSON_BODY) {
          fail(Object.assign(new Error('حجم الطلب كبير جداً'), { statusCode: 413 }));
          req.destroy();
          return;
        }
        chunks.push(chunk);
      });
      req.on('aborted', () => {
        fail(Object.assign(new Error('انقطع رفع البيانات من الجهاز قبل الاكتمال، حاول مجدداً'), { statusCode: 400 }));
      });
      req.on('close', () => {
        if (!settled && !req.complete) {
          fail(Object.assign(new Error('أُغلق الاتصال قبل اكتمال إرسال البيانات'), { statusCode: 400 }));
        }
      });
      req.on('end', () => {
        if (settled) return;
        if (chunks.length === 0) {
          settled = true;
          return resolve({});
        }
        try {
          const parsed = JSON.parse(Buffer.concat(chunks).toString('utf8'));
          settled = true;
          resolve(parsed);
        } catch {
          fail(Object.assign(new Error('تنسيق JSON غير صالح'), { statusCode: 400 }));
        }
      });
      req.on('error', fail);
    });
  }

  function requirePlayer(req, res) {
    const rawToken = String(req.headers['x-player-token'] || '').trim();
    if (rawToken.length < 16) {
      sendJson(res, 401, { error: 'يرجى تسجيل جلسة اللاعب أولاً' });
      return null;
    }
    const tokenHash = hashToken(rawToken);
    const player = db.prepare('SELECT * FROM players WHERE token_hash = ?').get(tokenHash);
    if (!player) {
      sendJson(res, 401, { error: 'جلسة اللاعب غير صالحة' });
      return null;
    }
    return player;
  }

  function requireAdmin(req, res) {
    const admin = verifyAdminToken(req);
    if (!admin) {
      sendJson(res, 401, { error: 'مطلوب تسجيل دخول الأدمن' });
      return null;
    }
    return admin;
  }

  function mapPackage(row) {
    return {
      id: row.id,
      titleAr: row.title_ar,
      coins: row.coins,
      priceEgp: row.price_egp,
      badgeAr: row.badge_ar || '',
      sortOrder: row.sort_order,
      active: Boolean(row.active)
    };
  }

  function mapOrderPublic(row) {
    return {
      id: row.id,
      orderCode: row.order_code,
      packageId: row.package_id,
      packageTitleAr: row.package_title_ar,
      coins: row.coins,
      amountEgp: row.amount_egp,
      walletNumber: row.wallet_number,
      provider: row.provider,
      status: row.status,
      senderPhone: row.sender_phone || '',
      txRef: row.tx_ref || '',
      hasReceipt: Boolean(row.receipt_filename),
      rejectReason: row.reject_reason || '',
      expiresAt: row.expires_at,
      submittedAt: row.submitted_at,
      reviewedAt: row.reviewed_at,
      createdAt: row.created_at
    };
  }

  async function handleRequest(req, res) {
    setSecurityHeaders(req, res);
    if (req.method === 'OPTIONS') {
      res.writeHead(204);
      res.end();
      return;
    }

    const url = new URL(req.url || '/', 'http://localhost');
    const pathname = url.pathname;
    const ip = getClientIp(req);

    try {
      expireStaleOrders();

      // Health check
      if (req.method === 'GET' && pathname === '/api/health') {
        return sendJson(res, 200, { ok: true, time: Date.now() });
      }

      // Serve Arabic RTL Admin Web Dashboard
      if (req.method === 'GET' && (pathname === '/' || pathname === '/admin' || pathname === '/admin/')) {
        if (!fs.existsSync(adminHtmlPath)) {
          res.writeHead(404);
          res.end('Admin UI not found');
          return;
        }
        const html = fs.readFileSync(adminHtmlPath, 'utf8');
        res.writeHead(200, {
          'Content-Type': 'text/html; charset=utf-8',
          'Cache-Control': 'no-store'
        });
        res.end(html);
        return;
      }

      // =======================================================================
      // PLAYER ROUTES
      // =======================================================================

      // 1. Register / resume server-side player session (zero trust in client balance)
      if (req.method === 'POST' && pathname === '/api/player/session') {
        if (!checkRateLimit(`session:${ip}`, 30, 60_000)) {
          return sendJson(res, 429, { error: 'محاولات كثيرة، حاول بعد دقيقة' });
        }
        const body = await readJsonBody(req);
        const existingToken = String(body.playerToken || '').trim();
        const displayName = sanitizeDisplayName(body.displayName);

        if (existingToken.length >= 16) {
          const existing = db.prepare('SELECT * FROM players WHERE token_hash = ?').get(hashToken(existingToken));
          if (existing) {
            db.prepare('UPDATE players SET display_name = ?, updated_at = ? WHERE id = ?')
              .run(displayName, Date.now(), existing.id);
            return sendJson(res, 200, {
              playerId: existing.id,
              playerToken: existingToken,
              displayName,
              coinBalance: existing.coin_balance,
              isBlocked: Boolean(existing.is_blocked),
              blockReason: existing.block_reason || ''
            });
          }
        }

        const now = Date.now();
        const playerId = `ply_${crypto.randomUUID()}`;
        const rawToken = crypto.randomBytes(24).toString('hex');
        db.prepare(`
          INSERT INTO players (id, token_hash, display_name, coin_balance, is_blocked, created_at, updated_at)
          VALUES (?, ?, ?, 0, 0, ?, ?)
        `).run(playerId, hashToken(rawToken), displayName, now, now);

        return sendJson(res, 201, {
          playerId,
          playerToken: rawToken,
          displayName,
          coinBalance: 0,
          isBlocked: false,
          blockReason: ''
        });
      }

      // 2. Public store catalog (always server-authoritative prices & wallet number)
      if (req.method === 'GET' && pathname === '/api/store/catalog') {
        const pkgs = db.prepare(
          'SELECT * FROM coin_packages WHERE active = 1 ORDER BY sort_order ASC, price_egp ASC'
        ).all().map(mapPackage);
        return sendJson(res, 200, {
          walletNumber: getSetting(db, 'wallet_number', '01026525610'),
          provider: getSetting(db, 'payment_provider', 'MANUAL_VODAFONE_CASH'),
          orderTtlMinutes: Number(getSetting(db, 'order_ttl_minutes', '30')),
          packages: pkgs,
          noticeAr: 'التأكيد يتم يدوياً بعد وصول المبلغ للمحفظة — لا نطلب أبداً الرقم السري أو OTP.'
        });
      }

      // 3. Player balance & unread notifications
      if (req.method === 'GET' && pathname === '/api/player/me') {
        const player = requirePlayer(req, res);
        if (!player) return;
        const notifications = db.prepare(
          'SELECT id, order_id, title_ar, body_ar, coins_delta, is_read, created_at FROM notifications WHERE player_id = ? ORDER BY created_at DESC LIMIT 30'
        ).all(player.id).map((n) => ({
          id: n.id,
          orderId: n.order_id,
          titleAr: n.title_ar,
          bodyAr: n.body_ar,
          coinsDelta: n.coins_delta,
          isRead: Boolean(n.is_read),
          createdAt: n.created_at
        }));
        return sendJson(res, 200, {
          playerId: player.id,
          displayName: player.display_name,
          coinBalance: player.coin_balance,
          isBlocked: Boolean(player.is_blocked),
          blockReason: player.block_reason || '',
          notifications
        });
      }

      // Mark notifications read
      if (req.method === 'POST' && pathname === '/api/player/notifications/read') {
        const player = requirePlayer(req, res);
        if (!player) return;
        db.prepare('UPDATE notifications SET is_read = 1 WHERE player_id = ?').run(player.id);
        return sendJson(res, 200, { ok: true });
      }

      // Explicit anti-tamper trap: reject any direct client attempt to set balance
      if (pathname === '/api/player/balance' || pathname === '/api/player/add-coins') {
        const ipLog = ip;
        writeAudit(db, {
          actor: 'untrusted_client',
          action: 'TAMPER_ATTEMPT_BALANCE',
          targetType: 'player',
          details: { path: pathname, method: req.method },
          ip: ipLog
        });
        return sendJson(res, 403, { error: 'غير مسموح بتعديل الرصيد من اللعبة. الرصيد يُحسب على السيرفر فقط.' });
      }

      // 4. Create purchase order (SERVER ignores any client-sent coins/price/status/balance!)
      if (req.method === 'POST' && pathname === '/api/orders') {
        const player = requirePlayer(req, res);
        if (!player) return;
        if (player.is_blocked) {
          return sendJson(res, 403, { error: `حسابك محظور: ${player.block_reason || 'نشاط مخالف'}` });
        }
        if (!checkRateLimit(`create_order:${player.id}`, 10, 60_000)) {
          return sendJson(res, 429, { error: 'تجاوزت الحد المؤقت لإنشاء الطلبات' });
        }

        const body = await readJsonBody(req);
        // Log suspicious client tamper attempts (never use these values!)
        if ('coins' in body || 'priceEgp' in body || 'amountEgp' in body || 'balance' in body || 'status' in body) {
          writeAudit(db, {
            actor: player.id,
            action: 'CLIENT_SENT_PRICE_OR_BALANCE_IGNORED',
            targetType: 'order',
            details: {
              packageId: String(body.packageId || ''),
              suspiciousFields: Object.keys(body).filter((k) =>
                ['coins', 'priceEgp', 'amountEgp', 'balance', 'status', 'coinBalance'].includes(k)
              )
            },
            ip
          });
        }

        const packageId = String(body.packageId || '').trim();
        const pkg = db.prepare('SELECT * FROM coin_packages WHERE id = ? AND active = 1').get(packageId);
        if (!pkg) {
          return sendJson(res, 404, { error: 'الباقة المختارة غير متاحة حالياً' });
        }

        const maxOpen = Number(getSetting(db, 'max_open_orders_per_player', '3'));
        const maxDaily = Number(getSetting(db, 'max_daily_orders_per_player', '10'));
        const openCount = db.prepare(
          "SELECT COUNT(*) AS cnt FROM orders WHERE player_id = ? AND status IN ('AWAITING_PAYMENT','PENDING_REVIEW')"
        ).get(player.id).cnt;
        if (openCount >= maxOpen) {
          return sendJson(res, 429, { error: `لديك ${openCount} طلبات مفتوحة بالفعل — أكملها أو انتظر المراجعة` });
        }

        const dayStart = Date.now() - 24 * 60 * 60 * 1000;
        const dailyCount = db.prepare(
          'SELECT COUNT(*) AS cnt FROM orders WHERE player_id = ? AND created_at >= ?'
        ).get(player.id, dayStart).cnt;
        if (dailyCount >= maxDaily) {
          return sendJson(res, 429, { error: 'وصلت للحد اليومي للطلبات، حاول غداً' });
        }

        const now = Date.now();
        const ttlMin = Number(getSetting(db, 'order_ttl_minutes', '30'));
        const walletNumber = getSetting(db, 'wallet_number', '01026525610');
        const provider = getPaymentProvider(getSetting(db, 'payment_provider', 'MANUAL_VODAFONE_CASH'));
        const orderId = `ord_${crypto.randomUUID()}`;
        const orderCode = generateOrderCode();
        const expiresAt = now + ttlMin * 60 * 1000;

        // Authoritative price & coins read strictly from coin_packages table
        db.prepare(`
          INSERT INTO orders (
            id, order_code, player_id, package_id, package_title_ar,
            coins, amount_egp, wallet_number, provider, status,
            expires_at, created_at, updated_at
          ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'AWAITING_PAYMENT', ?, ?, ?)
        `).run(
          orderId, orderCode, player.id, pkg.id, pkg.title_ar,
          pkg.coins, pkg.price_egp, walletNumber, provider.code,
          expiresAt, now, now
        );

        const created = db.prepare('SELECT * FROM orders WHERE id = ?').get(orderId);
        return sendJson(res, 201, {
          order: mapOrderPublic(created),
          instructions: provider.buildPaymentInstructions({
            orderCode,
            amountEgp: pkg.price_egp,
            walletNumber,
            expiresAt
          })
        });
      }

      // 5. Submit transfer proof (sender phone + transaction ref + validated receipt image)
      const submitMatch = pathname.match(/^\/api\/orders\/([^/]+)\/submit$/);
      if (req.method === 'POST' && submitMatch) {
        const player = requirePlayer(req, res);
        if (!player) return;
        if (player.is_blocked) {
          return sendJson(res, 403, { error: 'حسابك محظور من تقديم الطلبات' });
        }
        if (!checkRateLimit(`submit:${player.id}`, 8, 60_000)) {
          return sendJson(res, 429, { error: 'محاولات كثيرة، انتظر قليلاً' });
        }

        const orderId = decodeURIComponent(submitMatch[1]);
        const order = db.prepare('SELECT * FROM orders WHERE id = ? AND player_id = ?').get(orderId, player.id);
        if (!order) {
          return sendJson(res, 404, { error: 'الطلب غير موجود' });
        }
        if (order.status === 'EXPIRED' || (order.status === 'AWAITING_PAYMENT' && order.expires_at < Date.now())) {
          db.prepare("UPDATE orders SET status = 'EXPIRED', updated_at = ? WHERE id = ?").run(Date.now(), order.id);
          return sendJson(res, 400, { error: 'انتهت صلاحية هذا الطلب، أنشئ طلباً جديداً' });
        }
        if (order.status !== 'AWAITING_PAYMENT') {
          return sendJson(res, 409, { error: 'تم إرسال إثبات هذا الطلب مسبقاً' });
        }

        const body = await readJsonBody(req);
        // Never allow PIN or OTP fields to be stored or accepted!
        if ('pin' in body || 'otp' in body || 'walletPin' in body) {
          return sendJson(res, 400, { error: 'ممنوع إرسال الرقم السري للمحفظة أو كود OTP' });
        }

        const senderPhone = normalizeEgyptPhone(body.senderPhone);
        if (!senderPhone) {
          return sendJson(res, 400, { error: 'أدخل رقم هاتف مصري صحيح مكون من 11 رقم (010 / 011 / 012 / 015)' });
        }

        const blockedPhone = db.prepare('SELECT * FROM blocked_phones WHERE phone = ?').get(senderPhone);
        if (blockedPhone) {
          return sendJson(res, 403, { error: 'هذا الرقم محظور بسبب نشاط مشبوه' });
        }

        const txRefNorm = normalizeTxRef(body.txRef);
        if (!txRefNorm) {
          return sendJson(res, 400, { error: 'رقم العملية غير صالح (4–40 حرف أو رقم إنجليزي)' });
        }

        // Check duplicate transaction ID across ALL non-expired orders
        const dup = db.prepare('SELECT id, order_code FROM orders WHERE tx_ref_norm = ? AND id != ?').get(txRefNorm, order.id);
        if (dup) {
          writeAudit(db, {
            actor: player.id,
            action: 'DUPLICATE_TX_REF_BLOCKED',
            targetType: 'order',
            targetId: order.id,
            details: { txRefNorm, existingOrderId: dup.id },
            ip
          });
          return sendJson(res, 409, { error: 'رقم العملية مستخدم من قبل في طلب آخر' });
        }

        const savedImg = saveReceiptImage(uploadsDir, body.receiptBase64);
        if (savedImg.error) {
          return sendJson(res, 400, { error: savedImg.error });
        }

        const now = Date.now();
        try {
          withTransaction(db, () => {
            const update = db.prepare(`
              UPDATE orders
              SET sender_phone = ?, tx_ref = ?, tx_ref_norm = ?,
                  receipt_filename = ?, receipt_mime = ?, receipt_size = ?,
                  status = 'PENDING_REVIEW', submitted_at = ?, updated_at = ?
              WHERE id = ? AND player_id = ? AND status = 'AWAITING_PAYMENT'
            `).run(
              senderPhone, String(body.txRef).trim(), txRefNorm,
              savedImg.filename, savedImg.mime, savedImg.size,
              now, now, order.id, player.id
            );
            if (update.changes !== 1) {
              throw Object.assign(new Error('تعذر تحديث حالة الطلب'), { statusCode: 409 });
            }
          });
        } catch (err) {
          // Clean up uploaded file if DB constraint rejects duplicate tx_ref
          const p = resolveSafeUploadPath(uploadsDir, savedImg.filename);
          if (p && fs.existsSync(p)) {
            try { fs.unlinkSync(p); } catch (_) {}
          }
          if (String(err.message || '').includes('UNIQUE')) {
            return sendJson(res, 409, { error: 'رقم العملية مستخدم من قبل في طلب آخر' });
          }
          throw err;
        }

        const updated = db.prepare('SELECT * FROM orders WHERE id = ?').get(order.id);
        return sendJson(res, 200, {
          messageAr: 'تم استلام إثبات التحويل بنجاح، والطلب الآن قيد المراجعة اليدوية.',
          order: mapOrderPublic(updated)
        });
      }

      // 6. Player order history ("مشترياتي")
      if (req.method === 'GET' && pathname === '/api/orders/my') {
        const player = requirePlayer(req, res);
        if (!player) return;
        const rows = db.prepare(
          'SELECT * FROM orders WHERE player_id = ? ORDER BY created_at DESC LIMIT 100'
        ).all(player.id);
        return sendJson(res, 200, {
          coinBalance: player.coin_balance,
          orders: rows.map(mapOrderPublic)
        });
      }

      // =======================================================================
      // ADMIN ROUTES
      // =======================================================================

      if (req.method === 'GET' && pathname === '/api/admin/status') {
        const admin = verifyAdminToken(req);
        return sendJson(res, 200, {
          configured: isAdminConfigured(),
          envManaged: isEnvAdminPasswordSet(),
          authenticated: Boolean(admin)
        });
      }

      // One-time bootstrap claim when ADMIN_PASSWORD env is empty & no hash exists yet
      if (req.method === 'POST' && pathname === '/api/admin/setup') {
        if (isAdminConfigured()) {
          return sendJson(res, 409, { error: 'كلمة سر الأدمن معدة بالفعل' });
        }
        if (!checkRateLimit(`admin_setup:${ip}`, 10, 60_000)) {
          return sendJson(res, 429, { error: 'حاول لاحقاً' });
        }
        const body = await readJsonBody(req);
        const password = String(body.password || '');
        if (password.length < 10) {
          return sendJson(res, 400, { error: 'اختر كلمة سر قوية (10 أحرف على الأقل)' });
        }
        const saved = withTransaction(db, () => {
          if (getStoredAdminHash()) return false;
          setSetting(db, 'admin_password_hash', hashPassword(password));
          writeAudit(db, {
            actor: 'admin',
            action: 'ADMIN_BOOTSTRAP_SETUP',
            targetType: 'settings',
            details: { method: 'first_run_claim' },
            ip
          });
          return true;
        });
        if (!saved) {
          return sendJson(res, 409, { error: 'تم إعداد كلمة السر بالفعل' });
        }
        return sendJson(res, 201, { token: signAdminToken('admin') });
      }

      if (req.method === 'POST' && pathname === '/api/admin/login') {
        if (!checkRateLimit(`admin_login:${ip}`, 6, 15 * 60_000)) {
          return sendJson(res, 429, { error: 'تم قفل محاولات الدخول مؤقتاً (15 دقيقة)' });
        }
        if (!isAdminConfigured()) {
          return sendJson(res, 409, { error: 'يجب تعيين كلمة سر الأدمن أولاً' });
        }
        const body = await readJsonBody(req);
        if (!verifyAdminPassword(String(body.password || ''))) {
          writeAudit(db, {
            actor: 'unknown',
            action: 'ADMIN_LOGIN_FAILED',
            targetType: 'admin',
            ip
          });
          return sendJson(res, 401, { error: 'كلمة السر غير صحيحة' });
        }
        writeAudit(db, { actor: 'admin', action: 'ADMIN_LOGIN_OK', targetType: 'admin', ip });
        return sendJson(res, 200, { token: signAdminToken('admin') });
      }

      // Admin overview: stats + orders (with search & status filter)
      if (req.method === 'GET' && pathname === '/api/admin/orders') {
        if (!requireAdmin(req, res)) return;
        const statusFilter = String(url.searchParams.get('status') || '').trim().toUpperCase();
        const q = String(url.searchParams.get('q') || '').trim();
        const params = [];
        let where = 'WHERE 1=1';
        if (['AWAITING_PAYMENT', 'PENDING_REVIEW', 'APPROVED', 'REJECTED', 'EXPIRED'].includes(statusFilter)) {
          where += ' AND o.status = ?';
          params.push(statusFilter);
        }
        if (q) {
          const like = `%${q}%`;
          where += ' AND (o.order_code LIKE ? OR o.sender_phone LIKE ? OR o.tx_ref LIKE ? OR p.display_name LIKE ? OR o.player_id LIKE ?)';
          params.push(like, like, like, like, like);
        }
        const rows = db.prepare(`
          SELECT o.*, p.display_name, p.coin_balance, p.is_blocked
          FROM orders o
          JOIN players p ON p.id = o.player_id
          ${where}
          ORDER BY o.created_at DESC
          LIMIT 200
        `).all(...params);

        return sendJson(res, 200, {
          orders: rows.map((r) => ({
            ...mapOrderPublic(r),
            playerId: r.player_id,
            playerName: r.display_name,
            playerBalance: r.coin_balance,
            playerBlocked: Boolean(r.is_blocked)
          }))
        });
      }

      // Admin protected receipt image stream
      const receiptMatch = pathname.match(/^\/api\/admin\/orders\/([^/]+)\/receipt$/);
      if (req.method === 'GET' && receiptMatch) {
        if (!requireAdmin(req, res)) return;
        const orderId = decodeURIComponent(receiptMatch[1]);
        const row = db.prepare('SELECT receipt_filename, receipt_mime FROM orders WHERE id = ?').get(orderId);
        if (!row || !row.receipt_filename) {
          return sendJson(res, 404, { error: 'لا توجد صورة إيصال لهذا الطلب' });
        }
        const filePath = resolveSafeUploadPath(uploadsDir, row.receipt_filename);
        if (!filePath || !fs.existsSync(filePath)) {
          return sendJson(res, 404, { error: 'ملف الإيصال غير موجود على السيرفر' });
        }
        res.writeHead(200, {
          'Content-Type': row.receipt_mime || 'image/jpeg',
          'Cache-Control': 'private, no-store',
          'X-Content-Type-Options': 'nosniff'
        });
        fs.createReadStream(filePath).pipe(res);
        return;
      }

      // Admin approve order (ATOMIC + IDEMPOTENT: double-click NEVER double-credits!)
      const approveMatch = pathname.match(/^\/api\/admin\/orders\/([^/]+)\/approve$/);
      if (req.method === 'POST' && approveMatch) {
        if (!requireAdmin(req, res)) return;
        const orderId = decodeURIComponent(approveMatch[1]);
        const now = Date.now();

        const result = withTransaction(db, () => {
          const order = db.prepare('SELECT * FROM orders WHERE id = ?').get(orderId);
          if (!order) return { status: 404, body: { error: 'الطلب غير موجود' } };
          if (order.status === 'APPROVED') {
            return { status: 409, body: { error: 'تم قبول هذا الطلب وإضافة العملات مسبقاً (حماية منع التكرار)' } };
          }
          if (order.status !== 'PENDING_REVIEW') {
            return { status: 400, body: { error: 'لا يمكن قبول طلب إلا إذا كان قيد المراجعة' } };
          }

          const upd = db.prepare(`
            UPDATE orders SET status = 'APPROVED', reviewed_at = ?, updated_at = ?
            WHERE id = ? AND status = 'PENDING_REVIEW'
          `).run(now, now, order.id);

          if (upd.changes !== 1) {
            return { status: 409, body: { error: 'تم التعامل مع الطلب بالفعل' } };
          }

          // Atomic ledger entry (UNIQUE order_id prevents double-credit at DB layer too)
          db.prepare(`
            INSERT INTO ledger_entries (id, player_id, order_id, delta, reason, created_at)
            VALUES (?, ?, ?, ?, 'VFCASH_ORDER_APPROVED', ?)
          `).run(`ldg_${crypto.randomUUID()}`, order.player_id, order.id, order.coins, now);

          db.prepare(`
            UPDATE players SET coin_balance = coin_balance + ?, updated_at = ? WHERE id = ?
          `).run(order.coins, now, order.player_id);

          db.prepare(`
            INSERT INTO notifications (id, player_id, order_id, title_ar, body_ar, coins_delta, created_at)
            VALUES (?, ?, ?, ?, ?, ?, ?)
          `).run(
            `ntf_${crypto.randomUUID()}`,
            order.player_id,
            order.id,
            'تم شحن عملاتك بنجاح!',
            `تمت الموافقة على الطلب ${order.order_code} وإضافة ${order.coins} عملة لرصيدك.`,
            order.coins,
            now
          );

          writeAudit(db, {
            actor: 'admin',
            action: 'ORDER_APPROVED',
            targetType: 'order',
            targetId: order.id,
            details: { orderCode: order.order_code, playerId: order.player_id, coins: order.coins, amountEgp: order.amount_egp, txRef: order.tx_ref },
            ip
          });

          const updatedPlayer = db.prepare('SELECT coin_balance FROM players WHERE id = ?').get(order.player_id);
          return {
            status: 200,
            body: {
              ok: true,
              orderId: order.id,
              coinsAdded: order.coins,
              newBalance: updatedPlayer.coin_balance
            }
          };
        });

        return sendJson(res, result.status, result.body);
      }

      // Admin reject order with mandatory reason
      const rejectMatch = pathname.match(/^\/api\/admin\/orders\/([^/]+)\/reject$/);
      if (req.method === 'POST' && rejectMatch) {
        if (!requireAdmin(req, res)) return;
        const orderId = decodeURIComponent(rejectMatch[1]);
        const body = await readJsonBody(req);
        const reason = String(body.reason || '').trim().slice(0, 200);
        if (reason.length < 3) {
          return sendJson(res, 400, { error: 'يرجى كتابة سبب واضح للرفض' });
        }
        const now = Date.now();

        const result = withTransaction(db, () => {
          const order = db.prepare('SELECT * FROM orders WHERE id = ?').get(orderId);
          if (!order) return { status: 404, body: { error: 'الطلب غير موجود' } };
          if (order.status !== 'PENDING_REVIEW') {
            return { status: 400, body: { error: 'لا يمكن رفض طلب تمت مراجعته بالفعل' } };
          }
          db.prepare(`
            UPDATE orders SET status = 'REJECTED', reject_reason = ?, reviewed_at = ?, updated_at = ?
            WHERE id = ? AND status = 'PENDING_REVIEW'
          `).run(reason, now, now, order.id);

          db.prepare(`
            INSERT INTO notifications (id, player_id, order_id, title_ar, body_ar, coins_delta, created_at)
            VALUES (?, ?, ?, ?, ?, 0, ?)
          `).run(
            `ntf_${crypto.randomUUID()}`,
            order.player_id,
            order.id,
            'تم رفض طلب الشحن',
            `الطلب ${order.order_code}: ${reason}`,
            now
          );

          writeAudit(db, {
            actor: 'admin',
            action: 'ORDER_REJECTED',
            targetType: 'order',
            targetId: order.id,
            details: { orderCode: order.order_code, reason },
            ip
          });
          return { status: 200, body: { ok: true } };
        });

        return sendJson(res, result.status, result.body);
      }

      // Admin sales stats (daily & monthly)
      if (req.method === 'GET' && pathname === '/api/admin/stats') {
        if (!requireAdmin(req, res)) return;
        const now = Date.now();
        const dayStart = now - 24 * 60 * 60 * 1000;
        const monthStart = now - 30 * 24 * 60 * 60 * 1000;

        const daily = db.prepare(`
          SELECT COUNT(*) AS count, COALESCE(SUM(amount_egp),0) AS revenueEgp, COALESCE(SUM(coins),0) AS coins
          FROM orders WHERE status = 'APPROVED' AND reviewed_at >= ?
        `).get(dayStart);
        const monthly = db.prepare(`
          SELECT COUNT(*) AS count, COALESCE(SUM(amount_egp),0) AS revenueEgp, COALESCE(SUM(coins),0) AS coins
          FROM orders WHERE status = 'APPROVED' AND reviewed_at >= ?
        `).get(monthStart);
        const pending = db.prepare("SELECT COUNT(*) AS count FROM orders WHERE status = 'PENDING_REVIEW'").get().count;
        const rejected = db.prepare("SELECT COUNT(*) AS count FROM orders WHERE status = 'REJECTED'").get().count;
        const blockedPlayers = db.prepare('SELECT COUNT(*) AS count FROM players WHERE is_blocked = 1').get().count;

        return sendJson(res, 200, { daily, monthly, pending, rejected, blockedPlayers });
      }

      // Admin packages list / create / update / delete
      if (req.method === 'GET' && pathname === '/api/admin/packages') {
        if (!requireAdmin(req, res)) return;
        const pkgs = db.prepare('SELECT * FROM coin_packages ORDER BY sort_order ASC, price_egp ASC').all().map(mapPackage);
        return sendJson(res, 200, { packages: pkgs });
      }

      if (req.method === 'POST' && pathname === '/api/admin/packages') {
        if (!requireAdmin(req, res)) return;
        const body = await readJsonBody(req);
        const titleAr = String(body.titleAr || '').trim().slice(0, 40);
        const coins = Math.floor(Number(body.coins));
        const priceEgp = Math.floor(Number(body.priceEgp));
        const badgeAr = String(body.badgeAr || '').trim().slice(0, 28);
        const active = body.active === false ? 0 : 1;
        const maxSortRow = db.prepare('SELECT COALESCE(MAX(sort_order), 0) AS maxSort FROM coin_packages').get();
        const sortOrder = Number.isFinite(Number(body.sortOrder))
          ? Math.max(0, Math.min(9999, Math.floor(Number(body.sortOrder))))
          : Number(maxSortRow.maxSort) + 1;

        if (!titleAr || !Number.isFinite(coins) || coins <= 0 || !Number.isFinite(priceEgp) || priceEgp <= 0) {
          return sendJson(res, 400, { error: 'تأكد من اسم الباقة وعدد العملات والسعر (> 0)' });
        }

        const requestedId = String(body.id || '').trim();
        const safeId = /^[a-zA-Z0-9_-]{3,40}$/.test(requestedId)
          ? requestedId
          : `pack_${coins}_${crypto.randomBytes(3).toString('hex')}`;

        const dup = db.prepare('SELECT id FROM coin_packages WHERE id = ?').get(safeId);
        if (dup) {
          return sendJson(res, 409, { error: 'معرّف الباقة مستخدم بالفعل' });
        }

        db.prepare(`
          INSERT INTO coin_packages (id, title_ar, coins, price_egp, badge_ar, sort_order, active, updated_at)
          VALUES (?, ?, ?, ?, ?, ?, ?, ?)
        `).run(safeId, titleAr, coins, priceEgp, badgeAr, sortOrder, active, Date.now());

        writeAudit(db, {
          actor: 'admin',
          action: 'PACKAGE_CREATED',
          targetType: 'package',
          targetId: safeId,
          details: { titleAr, coins, priceEgp, badgeAr, sortOrder, active: Boolean(active) },
          ip
        });
        const created = db.prepare('SELECT * FROM coin_packages WHERE id = ?').get(safeId);
        return sendJson(res, 201, { package: mapPackage(created) });
      }

      const pkgMatch = pathname.match(/^\/api\/admin\/packages\/([^/]+)$/);
      if (req.method === 'PUT' && pkgMatch) {
        if (!requireAdmin(req, res)) return;
        const id = decodeURIComponent(pkgMatch[1]);
        const body = await readJsonBody(req);
        const titleAr = String(body.titleAr || '').trim().slice(0, 40);
        const coins = Math.floor(Number(body.coins));
        const priceEgp = Math.floor(Number(body.priceEgp));
        const badgeAr = String(body.badgeAr || '').trim().slice(0, 28);
        const active = body.active === false ? 0 : 1;

        if (!titleAr || !Number.isFinite(coins) || coins <= 0 || !Number.isFinite(priceEgp) || priceEgp <= 0) {
          return sendJson(res, 400, { error: 'تأكد من اسم الباقة وعدد العملات والسعر (> 0)' });
        }

        const existing = db.prepare('SELECT id, sort_order FROM coin_packages WHERE id = ?').get(id);
        if (!existing) {
          return sendJson(res, 404, { error: 'الباقة غير موجودة' });
        }
        const sortOrder = body.sortOrder !== undefined && Number.isFinite(Number(body.sortOrder))
          ? Math.max(0, Math.min(9999, Math.floor(Number(body.sortOrder))))
          : existing.sort_order;

        db.prepare(`
          UPDATE coin_packages
          SET title_ar = ?, coins = ?, price_egp = ?, badge_ar = ?, sort_order = ?, active = ?, updated_at = ?
          WHERE id = ?
        `).run(titleAr, coins, priceEgp, badgeAr, sortOrder, active, Date.now(), id);

        writeAudit(db, {
          actor: 'admin',
          action: 'PACKAGE_UPDATED',
          targetType: 'package',
          targetId: id,
          details: { titleAr, coins, priceEgp, badgeAr, sortOrder, active: Boolean(active) },
          ip
        });
        const updated = db.prepare('SELECT * FROM coin_packages WHERE id = ?').get(id);
        return sendJson(res, 200, { package: mapPackage(updated) });
      }

      if (req.method === 'DELETE' && pkgMatch) {
        if (!requireAdmin(req, res)) return;
        const id = decodeURIComponent(pkgMatch[1]);
        const existing = db.prepare('SELECT * FROM coin_packages WHERE id = ?').get(id);
        if (!existing) {
          return sendJson(res, 404, { error: 'الباقة غير موجودة' });
        }
        db.prepare('DELETE FROM coin_packages WHERE id = ?').run(id);
        writeAudit(db, {
          actor: 'admin',
          action: 'PACKAGE_DELETED',
          targetType: 'package',
          targetId: id,
          details: { titleAr: existing.title_ar, coins: existing.coins, priceEgp: existing.price_egp },
          ip
        });
        return sendJson(res, 200, { ok: true, id });
      }

      // Admin settings (wallet number, limits)
      if (req.method === 'GET' && pathname === '/api/admin/settings') {
        if (!requireAdmin(req, res)) return;
        return sendJson(res, 200, {
          walletNumber: getSetting(db, 'wallet_number', '01026525610'),
          orderTtlMinutes: Number(getSetting(db, 'order_ttl_minutes', '30')),
          maxOpenOrdersPerPlayer: Number(getSetting(db, 'max_open_orders_per_player', '3')),
          maxDailyOrdersPerPlayer: Number(getSetting(db, 'max_daily_orders_per_player', '10'))
        });
      }

      if (req.method === 'PUT' && pathname === '/api/admin/settings') {
        if (!requireAdmin(req, res)) return;
        const body = await readJsonBody(req);
        const wallet = normalizeEgyptPhone(body.walletNumber);
        if (!wallet) {
          return sendJson(res, 400, { error: 'رقم المحفظة يجب أن يكون رقماً مصرياً صحيحاً (11 رقم)' });
        }
        const ttl = Math.max(5, Math.min(240, Math.floor(Number(body.orderTtlMinutes) || 30)));
        const maxOpen = Math.max(1, Math.min(10, Math.floor(Number(body.maxOpenOrdersPerPlayer) || 3)));
        const maxDaily = Math.max(1, Math.min(50, Math.floor(Number(body.maxDailyOrdersPerPlayer) || 10)));

        setSetting(db, 'wallet_number', wallet);
        setSetting(db, 'order_ttl_minutes', String(ttl));
        setSetting(db, 'max_open_orders_per_player', String(maxOpen));
        setSetting(db, 'max_daily_orders_per_player', String(maxDaily));
        writeAudit(db, {
          actor: 'admin',
          action: 'SETTINGS_UPDATED',
          targetType: 'settings',
          details: { walletNumber: wallet, orderTtlMinutes: ttl, maxOpen, maxDaily },
          ip
        });
        return sendJson(res, 200, { ok: true, walletNumber: wallet, orderTtlMinutes: ttl });
      }

      // Admin block/unblock player or phone
      if (req.method === 'POST' && pathname === '/api/admin/block') {
        if (!requireAdmin(req, res)) return;
        const body = await readJsonBody(req);
        const block = body.block !== false;
        const reason = String(body.reason || 'نشاط احتيالي').trim().slice(0, 160);
        if (body.playerId) {
          db.prepare('UPDATE players SET is_blocked = ?, block_reason = ?, updated_at = ? WHERE id = ?')
            .run(block ? 1 : 0, block ? reason : null, Date.now(), String(body.playerId));
          writeAudit(db, {
            actor: 'admin',
            action: block ? 'PLAYER_BLOCKED' : 'PLAYER_UNBLOCKED',
            targetType: 'player',
            targetId: String(body.playerId),
            details: { reason },
            ip
          });
        }
        if (body.phone) {
          const phone = normalizeEgyptPhone(body.phone);
          if (phone) {
            if (block) {
              db.prepare('INSERT OR REPLACE INTO blocked_phones (phone, reason, created_at) VALUES (?, ?, ?)')
                .run(phone, reason, Date.now());
            } else {
              db.prepare('DELETE FROM blocked_phones WHERE phone = ?').run(phone);
            }
            writeAudit(db, {
              actor: 'admin',
              action: block ? 'PHONE_BLOCKED' : 'PHONE_UNBLOCKED',
              targetType: 'phone',
              targetId: phone,
              details: { reason },
              ip
            });
          }
        }
        return sendJson(res, 200, { ok: true });
      }

      // Admin audit logs
      if (req.method === 'GET' && pathname === '/api/admin/audit') {
        if (!requireAdmin(req, res)) return;
        const logs = db.prepare('SELECT * FROM audit_logs ORDER BY created_at DESC LIMIT 100').all().map((l) => ({
          id: l.id,
          actor: l.actor,
          action: l.action,
          targetType: l.target_type,
          targetId: l.target_id,
          details: l.details_json,
          ipAddress: l.ip_address,
          createdAt: l.created_at
        }));
        return sendJson(res, 200, { logs });
      }

      return sendJson(res, 404, { error: 'المسار غير موجود' });
    } catch (err) {
      const code = err.statusCode || 500;
      if (code >= 500) console.error('[VfCashBackend]', err);
      return sendJson(res, code, { error: code >= 500 ? 'خطأ داخلي في السيرفر' : err.message });
    }
  }

  const server = http.createServer((req, res) => {
    res.on('error', () => {
      // Ignore write errors when a mobile client drops mid-response
    });
    handleRequest(req, res);
  });
  server.keepAliveTimeout = 65_000;
  server.headersTimeout = 66_000;
  server.requestTimeout = 60_000;

  return { server, db, uploadsDir };
}

if (require.main === module) {
  const port = Number(process.env.PORT || 4050);
  const host = process.env.HOST || '0.0.0.0';
  const { server } = createApp();
  server.listen(port, host, () => {
    console.log(`Nūn Vodafone Cash backend running on http://${host === '0.0.0.0' ? 'localhost' : host}:${port}`);
    console.log(`Admin dashboard: http://localhost:${port}/admin`);
  });
}

module.exports = { createApp };
