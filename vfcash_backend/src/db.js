'use strict';

const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const { DatabaseSync } = require('node:sqlite');

const DEFAULT_PACKAGES = [
  { id: 'pack_50', titleAr: 'تجربة سريعة', coins: 50, priceEgp: 5, badgeAr: 'سريعة', sortOrder: 1, active: 1 },
  { id: 'pack_100', titleAr: 'حزمة البداية', coins: 100, priceEgp: 10, badgeAr: '', sortOrder: 2, active: 1 },
  { id: 'pack_260', titleAr: 'حزمة الاندفاع', coins: 260, priceEgp: 25, badgeAr: 'توفير 4%', sortOrder: 3, active: 1 },
  { id: 'pack_550', titleAr: 'حزمة التميز', coins: 550, priceEgp: 50, badgeAr: 'توفير 10%', sortOrder: 4, active: 1 },
  { id: 'pack_1200', titleAr: 'الحزمة الذهبية', coins: 1200, priceEgp: 100, badgeAr: 'الأكثر شراءً', sortOrder: 5, active: 1 },
  { id: 'pack_2500', titleAr: 'صندوق البطل', coins: 2500, priceEgp: 200, badgeAr: 'توفير 25%', sortOrder: 6, active: 1 },
  { id: 'pack_3850', titleAr: 'حزمة الفارس', coins: 3850, priceEgp: 300, badgeAr: 'توفير 28%', sortOrder: 7, active: 1 },
  { id: 'pack_6500', titleAr: 'خزنة السلطان', coins: 6500, priceEgp: 500, badgeAr: 'أفضل قيمة', sortOrder: 8, active: 1 },
  { id: 'pack_13500', titleAr: 'كنز الأساطير', coins: 13500, priceEgp: 1000, badgeAr: 'عرض خاص', sortOrder: 9, active: 1 },
  { id: 'pack_28000', titleAr: 'العرش الملكي', coins: 28000, priceEgp: 2000, badgeAr: 'VIP', sortOrder: 10, active: 1 }
];

function createDatabase(dbFilePath) {
  const resolved = path.resolve(dbFilePath);
  fs.mkdirSync(path.dirname(resolved), { recursive: true });
  const db = new DatabaseSync(resolved);

  db.exec(`
    PRAGMA journal_mode = WAL;
    PRAGMA foreign_keys = ON;
    PRAGMA busy_timeout = 5000;

    CREATE TABLE IF NOT EXISTS settings (
      key TEXT PRIMARY KEY,
      value TEXT NOT NULL,
      updated_at INTEGER NOT NULL
    );

    CREATE TABLE IF NOT EXISTS players (
      id TEXT PRIMARY KEY,
      token_hash TEXT UNIQUE NOT NULL,
      display_name TEXT NOT NULL,
      coin_balance INTEGER NOT NULL DEFAULT 0 CHECK (coin_balance >= 0),
      is_blocked INTEGER NOT NULL DEFAULT 0,
      block_reason TEXT,
      created_at INTEGER NOT NULL,
      updated_at INTEGER NOT NULL
    );

    CREATE TABLE IF NOT EXISTS coin_packages (
      id TEXT PRIMARY KEY,
      title_ar TEXT NOT NULL,
      coins INTEGER NOT NULL CHECK (coins > 0),
      price_egp INTEGER NOT NULL CHECK (price_egp > 0),
      badge_ar TEXT NOT NULL DEFAULT '',
      sort_order INTEGER NOT NULL DEFAULT 0,
      active INTEGER NOT NULL DEFAULT 1,
      updated_at INTEGER NOT NULL
    );

    CREATE TABLE IF NOT EXISTS orders (
      id TEXT PRIMARY KEY,
      order_code TEXT UNIQUE NOT NULL,
      player_id TEXT NOT NULL,
      package_id TEXT NOT NULL,
      package_title_ar TEXT NOT NULL,
      coins INTEGER NOT NULL CHECK (coins > 0),
      amount_egp INTEGER NOT NULL CHECK (amount_egp > 0),
      wallet_number TEXT NOT NULL,
      provider TEXT NOT NULL DEFAULT 'MANUAL_VODAFONE_CASH',
      status TEXT NOT NULL CHECK (status IN ('AWAITING_PAYMENT','PENDING_REVIEW','APPROVED','REJECTED','EXPIRED')),
      sender_phone TEXT,
      tx_ref TEXT,
      tx_ref_norm TEXT UNIQUE,
      receipt_filename TEXT,
      receipt_mime TEXT,
      receipt_size INTEGER,
      reject_reason TEXT,
      expires_at INTEGER NOT NULL,
      submitted_at INTEGER,
      reviewed_at INTEGER,
      created_at INTEGER NOT NULL,
      updated_at INTEGER NOT NULL,
      FOREIGN KEY (player_id) REFERENCES players(id)
    );

    CREATE INDEX IF NOT EXISTS idx_orders_player ON orders(player_id, created_at DESC);
    CREATE INDEX IF NOT EXISTS idx_orders_status ON orders(status, created_at DESC);

    CREATE TABLE IF NOT EXISTS blocked_phones (
      phone TEXT PRIMARY KEY,
      reason TEXT NOT NULL,
      created_at INTEGER NOT NULL
    );

    CREATE TABLE IF NOT EXISTS notifications (
      id TEXT PRIMARY KEY,
      player_id TEXT NOT NULL,
      order_id TEXT,
      title_ar TEXT NOT NULL,
      body_ar TEXT NOT NULL,
      coins_delta INTEGER NOT NULL DEFAULT 0,
      is_read INTEGER NOT NULL DEFAULT 0,
      created_at INTEGER NOT NULL,
      FOREIGN KEY (player_id) REFERENCES players(id)
    );

    CREATE INDEX IF NOT EXISTS idx_notifications_player ON notifications(player_id, is_read, created_at DESC);

    CREATE TABLE IF NOT EXISTS ledger_entries (
      id TEXT PRIMARY KEY,
      player_id TEXT NOT NULL,
      order_id TEXT UNIQUE,
      delta INTEGER NOT NULL,
      reason TEXT NOT NULL,
      created_at INTEGER NOT NULL,
      FOREIGN KEY (player_id) REFERENCES players(id)
    );

    CREATE TABLE IF NOT EXISTS audit_logs (
      id TEXT PRIMARY KEY,
      actor TEXT NOT NULL,
      action TEXT NOT NULL,
      target_type TEXT NOT NULL,
      target_id TEXT,
      details_json TEXT NOT NULL,
      ip_address TEXT,
      created_at INTEGER NOT NULL
    );

    CREATE INDEX IF NOT EXISTS idx_audit_created ON audit_logs(created_at DESC);
  `);

  const now = Date.now();
  const upsertSetting = db.prepare(
    'INSERT OR IGNORE INTO settings (key, value, updated_at) VALUES (?, ?, ?)'
  );
  upsertSetting.run('wallet_number', process.env.WALLET_NUMBER || '01026525610', now);
  upsertSetting.run('order_ttl_minutes', '30', now);
  upsertSetting.run('max_open_orders_per_player', '3', now);
  upsertSetting.run('max_daily_orders_per_player', '10', now);
  upsertSetting.run('payment_provider', 'MANUAL_VODAFONE_CASH', now);

  // Seed default packages non-destructively so existing DBs receive newly added tiers
  // while preserving any admin edits to existing packages.
  const insertPkg = db.prepare(`
    INSERT OR IGNORE INTO coin_packages (id, title_ar, coins, price_egp, badge_ar, sort_order, active, updated_at)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
  `);
  for (const p of DEFAULT_PACKAGES) {
    insertPkg.run(p.id, p.titleAr, p.coins, p.priceEgp, p.badgeAr, p.sortOrder, p.active, now);
  }

  return db;
}

function writeAudit(db, { actor, action, targetType, targetId = null, details = {}, ip = '' }) {
  const id = `aud_${crypto.randomUUID()}`;
  db.prepare(`
    INSERT INTO audit_logs (id, actor, action, target_type, target_id, details_json, ip_address, created_at)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
  `).run(id, actor, action, targetType, targetId, JSON.stringify(details), ip || '', Date.now());
}

function getSetting(db, key, fallback = '') {
  const row = db.prepare('SELECT value FROM settings WHERE key = ?').get(key);
  return row ? row.value : fallback;
}

function setSetting(db, key, value) {
  db.prepare(`
    INSERT INTO settings (key, value, updated_at) VALUES (?, ?, ?)
    ON CONFLICT(key) DO UPDATE SET value = excluded.value, updated_at = excluded.updated_at
  `).run(key, String(value), Date.now());
}

function hashPassword(password) {
  const salt = crypto.randomBytes(16).toString('hex');
  const derived = crypto.scryptSync(password, salt, 64).toString('hex');
  return `scrypt:${salt}:${derived}`;
}

function verifyPassword(password, storedHash) {
  if (typeof password !== 'string' || typeof storedHash !== 'string') return false;
  const parts = storedHash.split(':');
  if (parts.length !== 3 || parts[0] !== 'scrypt') return false;
  const [, salt, hex] = parts;
  const derived = crypto.scryptSync(password, salt, 64);
  const expected = Buffer.from(hex, 'hex');
  if (derived.length !== expected.length) return false;
  return crypto.timingSafeEqual(derived, expected);
}

function hashToken(rawToken) {
  return crypto.createHash('sha256').update(String(rawToken)).digest('hex');
}

function withTransaction(db, fn) {
  db.exec('BEGIN IMMEDIATE');
  try {
    const result = fn();
    db.exec('COMMIT');
    return result;
  } catch (err) {
    try { db.exec('ROLLBACK'); } catch (_) {}
    throw err;
  }
}

module.exports = {
  createDatabase,
  writeAudit,
  getSetting,
  setSetting,
  hashPassword,
  verifyPassword,
  hashToken,
  withTransaction
};
