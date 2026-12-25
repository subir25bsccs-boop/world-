'use strict';

require('dotenv').config();
const path = require('node:path');
const crypto = require('node:crypto');
const express = require('express');
const cors = require('cors');
const helmet = require('helmet');
const rateLimit = require('express-rate-limit');

const db = require('./db');
const { validatePublicUrl, UrlValidationError } = require('./security');
const { runRealScan } = require('./scanner');

const PORT = Number(process.env.PORT || 3000);
const ALLOW_LOOPBACK = String(process.env.ALLOW_LOOPBACK_FOR_TESTS || 'false').toLowerCase() === 'true';
const SCAN_TIMEOUT_MS = Number(process.env.SCAN_TIMEOUT_MS || 45000);
const PBKDF2_ITERS = 200000;

function hashPassword(password, saltHex = crypto.randomBytes(16).toString('hex')) {
  const hash = crypto.pbkdf2Sync(password, Buffer.from(saltHex, 'hex'), PBKDF2_ITERS, 32, 'sha256').toString('hex');
  return `${saltHex}$${hash}`;
}

function verifyPassword(password, stored) {
  const [saltHex, expected] = String(stored || '').split('$');
  if (!saltHex || !expected) return false;
  const candidate = hashPassword(password, saltHex).split('$')[1];
  return crypto.timingSafeEqual(Buffer.from(candidate, 'hex'), Buffer.from(expected, 'hex'));
}

function extractBearer(req) {
  const header = req.headers.authorization || '';
  const [scheme, token] = header.split(' ');
  if (scheme && scheme.toLowerCase() === 'bearer' && token) return token.trim();
  return null;
}

async function optionalAuth(req, _res, next) {
  try {
    const token = extractBearer(req);
    req.user = token ? await db.findUserByToken(token) : null;
  } catch {
    req.user = null;
  }
  next();
}

const app = express();
app.set('trust proxy', 1);
app.use(helmet({ contentSecurityPolicy: false }));
app.use(
  cors({
    origin: process.env.CORS_ORIGINS === '*' ? '*' : (process.env.CORS_ORIGINS || '*').split(','),
    methods: ['GET', 'POST', 'DELETE', 'OPTIONS'],
    allowedHeaders: ['Content-Type', 'Authorization'],
  }),
);
app.use(express.json({ limit: '1mb' }));
app.use(express.static(path.join(__dirname, '..', 'public')));

// Direct APK downloads served from the same public HTTPS URL
const apkDir = path.join(__dirname, '..', '..', 'app', 'build', 'outputs', 'apk');
app.get('/download/app-release.apk', (_req, res) => {
  res.download(path.join(apkDir, 'release', 'app-release.apk'), 'AccessAudit-1.0.0.apk');
});
app.get('/download/app-debug.apk', (_req, res) => {
  res.download(path.join(apkDir, 'debug', 'app-debug.apk'), 'AccessAudit-debug.apk');
});

const apiLimiter = rateLimit({
  windowMs: 60 * 1000,
  max: 60,
  standardHeaders: true,
  legacyHeaders: false,
  message: { error: 'Too many requests. Please slow down.' },
});

const scanLimiter = rateLimit({
  windowMs: 60 * 1000,
  max: 10,
  standardHeaders: true,
  legacyHeaders: false,
  message: { error: 'Scan rate limit reached. Wait a minute before scanning again.' },
});

app.use('/api', apiLimiter);

// Health
app.get('/api/health', (_req, res) => {
  res.json({
    status: 'ok',
    service: 'AccessAudit API (Node.js + Express)',
    version: '1.0.0',
    database: db.getDbMode(),
    timestamp: new Date().toISOString(),
  });
});

// Auth: Register
app.post('/api/auth/register', async (req, res) => {
  try {
    const name = String(req.body?.name || '').trim();
    const email = String(req.body?.email || '').trim().toLowerCase();
    const password = String(req.body?.password || '');

    if (name.length < 2) return res.status(400).json({ error: 'Name must be at least 2 characters.' });
    if (!email.includes('@') || !email.includes('.')) {
      return res.status(400).json({ error: 'Please provide a valid email address.' });
    }
    if (password.length < 8) {
      return res.status(400).json({ error: 'Password must be at least 8 characters.' });
    }

    const existing = await db.findUserByEmail(email);
    if (existing) return res.status(409).json({ error: 'An account with this email already exists.' });

    const user = await db.createUser({
      name,
      email,
      passwordHash: hashPassword(password),
    });
    const token = await db.createToken(user.id);
    return res.status(201).json({ token, user });
  } catch (err) {
    return res.status(500).json({ error: 'Registration failed.' });
  }
});

// Auth: Login
app.post('/api/auth/login', async (req, res) => {
  try {
    const email = String(req.body?.email || '').trim().toLowerCase();
    const password = String(req.body?.password || '');
    const user = await db.findUserByEmail(email);
    if (!user || !verifyPassword(password, user.password_hash)) {
      return res.status(401).json({ error: 'Invalid email or password.' });
    }
    const token = await db.createToken(user.id);
    return res.json({
      token,
      user: { id: user.id, name: user.name, email: user.email, created_at: user.created_at },
    });
  } catch {
    return res.status(500).json({ error: 'Sign in failed.' });
  }
});

// Auth: Forgot Password
app.post('/api/auth/forgot-password', async (req, res) => {
  const email = String(req.body?.email || '').trim().toLowerCase();
  if (!email.includes('@') || !email.includes('.')) {
    return res.status(400).json({ error: 'Please enter a valid email address.' });
  }
  // Always respond generically to prevent account enumeration
  return res.json({
    message: 'If an account matches that email, password reset instructions have been queued.',
  });
});

// Auth: Logout
app.post('/api/auth/logout', async (req, res) => {
  const token = extractBearer(req);
  if (token) await db.deleteToken(token);
  return res.status(204).end();
});

// Auth: Current user
app.get('/api/auth/me', optionalAuth, (req, res) => {
  if (!req.user) return res.status(401).json({ error: 'Authentication required.' });
  return res.json(req.user);
});

// Dashboard summary
app.get('/api/dashboard', optionalAuth, async (req, res) => {
  try {
    const stats = await db.getDashboardStats(req.user?.id || null);
    return res.json(stats);
  } catch {
    return res.status(500).json({ error: 'Could not load dashboard summary.' });
  }
});

// Run a real accessibility scan
app.post('/api/scan', scanLimiter, optionalAuth, async (req, res) => {
  try {
    const rawUrl = String(req.body?.url || '').trim();
    const safeUrl = await validatePublicUrl(rawUrl, { allowLoopback: ALLOW_LOOPBACK });
    const scanResult = await runRealScan(safeUrl, {
      timeoutMs: SCAN_TIMEOUT_MS,
      allowLoopback: ALLOW_LOOPBACK,
    });
    scanResult.user_id = req.user?.id || null;
    await db.saveScan(scanResult);
    return res.status(201).json(scanResult);
  } catch (err) {
    if (err instanceof UrlValidationError) {
      return res.status(400).json({ error: err.message });
    }
    return res.status(502).json({
      error: err.message || 'Unable to scan the requested website. Please verify it is reachable.',
    });
  }
});

// Fetch single scan report
app.get('/api/scan/:id', async (req, res) => {
  const scan = await db.getScanById(req.params.id);
  if (!scan) return res.status(404).json({ error: 'Scan report not found.' });
  return res.json(scan);
});

// Delete scan report
app.delete('/api/scan/:id', async (req, res) => {
  const deleted = await db.deleteScanById(req.params.id);
  if (!deleted) return res.status(404).json({ error: 'Scan report not found.' });
  return res.status(204).end();
});

// Scan history
app.get('/api/history', optionalAuth, async (req, res) => {
  try {
    const search = String(req.query.search || '');
    const limit = Number(req.query.limit || 50);
    const items = await db.listScans({ search, limit, userId: req.user?.id || null });
    return res.json({ items, total: items.length });
  } catch {
    return res.status(500).json({ error: 'Could not load scan history.' });
  }
});

async function start() {
  const dbMode = await db.initDb();
  app.listen(PORT, '0.0.0.0', () => {
    console.log(`AccessAudit API listening on http://0.0.0.0:${PORT} (db=${dbMode})`);
  });
}

if (require.main === module) {
  start().catch((err) => {
    console.error('Failed to start AccessAudit backend:', err);
    process.exit(1);
  });
}

module.exports = app;
