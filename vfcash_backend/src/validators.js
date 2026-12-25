'use strict';

const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');

const MAX_RECEIPT_BYTES = 3 * 1024 * 1024; // 3 MB strict cap
const EGYPT_PHONE_RE = /^01[0125]\d{8}$/;
const TX_REF_RE = /^[A-Z0-9_-]{4,40}$/;

/**
 * Inspects actual file header bytes (magic bytes) rather than trusting client MIME or filename.
 */
function detectImageType(buffer) {
  if (!Buffer.isBuffer(buffer) || buffer.length < 12) return null;
  // PNG: 89 50 4E 47 0D 0A 1A 0A
  if (
    buffer[0] === 0x89 && buffer[1] === 0x50 && buffer[2] === 0x4e && buffer[3] === 0x47 &&
    buffer[4] === 0x0d && buffer[5] === 0x0a && buffer[6] === 0x1a && buffer[7] === 0x0a
  ) {
    return { mime: 'image/png', ext: '.png' };
  }
  // JPEG: FF D8 FF
  if (buffer[0] === 0xff && buffer[1] === 0xd8 && buffer[2] === 0xff) {
    return { mime: 'image/jpeg', ext: '.jpg' };
  }
  // WEBP: RIFF....WEBP
  if (
    buffer.subarray(0, 4).toString('ascii') === 'RIFF' &&
    buffer.subarray(8, 12).toString('ascii') === 'WEBP'
  ) {
    return { mime: 'image/webp', ext: '.webp' };
  }
  return null;
}

function normalizeEgyptPhone(raw) {
  const digits = String(raw || '').replace(/[^\d]/g, '');
  if (digits.startsWith('20') && digits.length === 12) {
    const local = digits.slice(2);
    return EGYPT_PHONE_RE.test(local) ? local : null;
  }
  return EGYPT_PHONE_RE.test(digits) ? digits : null;
}

function normalizeTxRef(raw) {
  const cleaned = String(raw || '').trim().replace(/\s+/g, '').toUpperCase();
  if (!TX_REF_RE.test(cleaned)) return null;
  return cleaned;
}

function sanitizeDisplayName(raw) {
  return String(raw || '')
    .replace(/[^\p{L}\p{N}\s._-]/gu, '')
    .trim()
    .slice(0, 24) || 'كاتب النون';
}

function generateOrderCode() {
  const a = crypto.randomBytes(2).toString('hex').toUpperCase();
  const b = crypto.randomBytes(2).toString('hex').toUpperCase();
  return `NUN-${a}-${b}`;
}

/**
 * Saves a validated receipt image outside public static hosting with a random UUID filename
 * and strict path confinement.
 */
function saveReceiptImage(uploadsDir, base64Data) {
  if (typeof base64Data !== 'string' || base64Data.length === 0) {
    return { error: 'يرجى إرفاق صورة إيصال التحويل' };
  }
  const stripped = base64Data.replace(/^data:image\/[a-zA-Z0-9+.-]+;base64,/, '').trim();
  // Quick upper bound check before decoding
  if (stripped.length > Math.ceil((MAX_RECEIPT_BYTES * 4) / 3) + 64) {
    return { error: 'حجم صورة الإيصال يتجاوز الحد المسموح (3 ميجابايت)' };
  }
  let buf;
  try {
    buf = Buffer.from(stripped, 'base64');
  } catch {
    return { error: 'صيغة الصورة المرفقة غير صالحة' };
  }
  if (buf.length < 32) {
    return { error: 'صورة الإيصال فارغة أو تالفة' };
  }
  if (buf.length > MAX_RECEIPT_BYTES) {
    return { error: 'حجم صورة الإيصال يتجاوز 3 ميجابايت' };
  }
  const detected = detectImageType(buf);
  if (!detected) {
    return { error: 'نوع الملف غير مسموح — ارفع صورة PNG أو JPG أو WEBP فقط' };
  }

  const baseDir = path.resolve(uploadsDir);
  fs.mkdirSync(baseDir, { recursive: true });
  const filename = `rcpt_${crypto.randomUUID()}${detected.ext}`;
  const targetPath = path.resolve(baseDir, filename);
  if (!targetPath.startsWith(baseDir + path.sep)) {
    return { error: 'مسار غير آمن' };
  }
  fs.writeFileSync(targetPath, buf);
  return { filename, mime: detected.mime, size: buf.length };
}

function resolveSafeUploadPath(uploadsDir, filename) {
  if (!filename || typeof filename !== 'string') return null;
  if (!/^rcpt_[a-f0-9-]+\.(png|jpg|webp)$/i.test(filename)) return null;
  const baseDir = path.resolve(uploadsDir);
  const fullPath = path.resolve(baseDir, filename);
  if (!fullPath.startsWith(baseDir + path.sep)) return null;
  return fullPath;
}

module.exports = {
  MAX_RECEIPT_BYTES,
  detectImageType,
  normalizeEgyptPhone,
  normalizeTxRef,
  sanitizeDisplayName,
  generateOrderCode,
  saveReceiptImage,
  resolveSafeUploadPath
};
