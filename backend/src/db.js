'use strict';

const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const { Pool } = require('pg');

const DATA_DIR = path.join(__dirname, '..', 'data');
const STORE_PATH = path.join(DATA_DIR, 'store.json');

let pool = null;
let mode = 'file';

function createEmptyStore() {
  return { users: [], tokens: [], scans: [], resetTokens: [] };
}

function readStore() {
  if (!fs.existsSync(DATA_DIR)) fs.mkdirSync(DATA_DIR, { recursive: true });
  if (!fs.existsSync(STORE_PATH)) {
    const empty = createEmptyStore();
    fs.writeFileSync(STORE_PATH, JSON.stringify(empty, null, 2), 'utf8');
    return empty;
  }
  return JSON.parse(fs.readFileSync(STORE_PATH, 'utf8'));
}

function writeStore(store) {
  if (!fs.existsSync(DATA_DIR)) fs.mkdirSync(DATA_DIR, { recursive: true });
  fs.writeFileSync(STORE_PATH, JSON.stringify(store, null, 2), 'utf8');
}

async function initDb() {
  const dbUrl = process.env.DATABASE_URL?.trim();
  if (dbUrl) {
    pool = new Pool({
      connectionString: dbUrl,
      ssl: process.env.NODE_ENV === 'production' ? { rejectUnauthorized: false } : false,
    });
    await pool.query(`
      CREATE TABLE IF NOT EXISTS users (
        id TEXT PRIMARY KEY,
        name TEXT NOT NULL,
        email TEXT UNIQUE NOT NULL,
        password_hash TEXT NOT NULL,
        created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
      );
      CREATE TABLE IF NOT EXISTS auth_tokens (
        token TEXT PRIMARY KEY,
        user_id TEXT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
        created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
      );
      CREATE TABLE IF NOT EXISTS scans (
        id TEXT PRIMARY KEY,
        user_id TEXT REFERENCES users(id) ON DELETE SET NULL,
        requested_url TEXT NOT NULL,
        final_url TEXT,
        page_title TEXT,
        status TEXT NOT NULL,
        score_overall INTEGER,
        wcag_status TEXT,
        total_violations INTEGER NOT NULL DEFAULT 0,
        critical_count INTEGER NOT NULL DEFAULT 0,
        serious_count INTEGER NOT NULL DEFAULT 0,
        moderate_count INTEGER NOT NULL DEFAULT 0,
        minor_count INTEGER NOT NULL DEFAULT 0,
        passed_count INTEGER NOT NULL DEFAULT 0,
        incomplete_count INTEGER NOT NULL DEFAULT 0,
        duration_ms INTEGER,
        issues_json JSONB NOT NULL DEFAULT '[]'::jsonb,
        created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
      );
    `);
    mode = 'postgres';
  } else {
    readStore();
    mode = 'file';
  }
  return mode;
}

function getDbMode() {
  return mode;
}

async function findUserByEmail(email) {
  const normalized = email.trim().toLowerCase();
  if (mode === 'postgres') {
    const res = await pool.query('SELECT * FROM users WHERE email = $1', [normalized]);
    return res.rows[0] || null;
  }
  const store = readStore();
  return store.users.find((u) => u.email === normalized) || null;
}

async function findUserById(id) {
  if (mode === 'postgres') {
    const res = await pool.query('SELECT id, name, email, created_at FROM users WHERE id = $1', [id]);
    return res.rows[0] || null;
  }
  const store = readStore();
  const user = store.users.find((u) => u.id === id);
  return user ? { id: user.id, name: user.name, email: user.email, created_at: user.created_at } : null;
}

async function createUser({ name, email, passwordHash }) {
  const id = crypto.randomUUID();
  const normalized = email.trim().toLowerCase();
  const createdAt = new Date().toISOString();

  if (mode === 'postgres') {
    await pool.query(
      'INSERT INTO users (id, name, email, password_hash, created_at) VALUES ($1, $2, $3, $4, $5)',
      [id, name.trim(), normalized, passwordHash, createdAt],
    );
  } else {
    const store = readStore();
    store.users.push({ id, name: name.trim(), email: normalized, password_hash: passwordHash, created_at: createdAt });
    writeStore(store);
  }
  return { id, name: name.trim(), email: normalized, created_at: createdAt };
}

async function createToken(userId) {
  const token = crypto.randomBytes(48).toString('base64url');
  const createdAt = new Date().toISOString();
  if (mode === 'postgres') {
    await pool.query('INSERT INTO auth_tokens (token, user_id, created_at) VALUES ($1, $2, $3)', [
      token,
      userId,
      createdAt,
    ]);
  } else {
    const store = readStore();
    store.tokens.push({ token, user_id: userId, created_at: createdAt });
    writeStore(store);
  }
  return token;
}

async function findUserByToken(token) {
  if (!token) return null;
  if (mode === 'postgres') {
    const res = await pool.query(
      `SELECT u.id, u.name, u.email, u.created_at
       FROM auth_tokens t
       JOIN users u ON u.id = t.user_id
       WHERE t.token = $1`,
      [token],
    );
    return res.rows[0] || null;
  }
  const store = readStore();
  const row = store.tokens.find((t) => t.token === token);
  if (!row) return null;
  return findUserById(row.user_id);
}

async function deleteToken(token) {
  if (!token) return;
  if (mode === 'postgres') {
    await pool.query('DELETE FROM auth_tokens WHERE token = $1', [token]);
  } else {
    const store = readStore();
    store.tokens = store.tokens.filter((t) => t.token !== token);
    writeStore(store);
  }
}

async function saveScan(scan) {
  if (mode === 'postgres') {
    await pool.query(
      `INSERT INTO scans (
        id, user_id, requested_url, final_url, page_title, status,
        score_overall, wcag_status, total_violations, critical_count,
        serious_count, moderate_count, minor_count, passed_count,
        incomplete_count, duration_ms, issues_json, created_at
      ) VALUES (
        $1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17::jsonb,$18
      )`,
      [
        scan.id,
        scan.user_id || null,
        scan.requested_url,
        scan.final_url,
        scan.page_title,
        scan.status,
        scan.score_overall,
        scan.wcag_status,
        scan.total_violations,
        scan.critical_count,
        scan.serious_count,
        scan.moderate_count,
        scan.minor_count,
        scan.passed_count,
        scan.incomplete_count,
        scan.duration_ms,
        JSON.stringify(scan.issues || []),
        scan.created_at,
      ],
    );
  } else {
    const store = readStore();
    store.scans.unshift(scan);
    writeStore(store);
  }
  return scan;
}

function mapPgScan(row) {
  if (!row) return null;
  return {
    id: row.id,
    user_id: row.user_id,
    requested_url: row.requested_url,
    final_url: row.final_url,
    page_title: row.page_title,
    status: row.status,
    score_overall: row.score_overall,
    wcag_status: row.wcag_status,
    total_violations: row.total_violations,
    critical_count: row.critical_count,
    serious_count: row.serious_count,
    moderate_count: row.moderate_count,
    minor_count: row.minor_count,
    passed_count: row.passed_count,
    incomplete_count: row.incomplete_count,
    duration_ms: row.duration_ms,
    issues: Array.isArray(row.issues_json) ? row.issues_json : [],
    created_at: row.created_at instanceof Date ? row.created_at.toISOString() : row.created_at,
  };
}

async function listScans({ search = '', limit = 50, userId = null } = {}) {
  if (mode === 'postgres') {
    const params = [];
    const clauses = [];
    if (userId) {
      params.push(userId);
      clauses.push(`user_id = $${params.length}`);
    }
    if (search.trim()) {
      params.push(`%${search.trim()}%`);
      clauses.push(`(requested_url ILIKE $${params.length} OR COALESCE(page_title,'') ILIKE $${params.length})`);
    }
    params.push(Math.min(Math.max(limit, 1), 100));
    const where = clauses.length ? `WHERE ${clauses.join(' AND ')}` : '';
    const res = await pool.query(
      `SELECT * FROM scans ${where} ORDER BY created_at DESC LIMIT $${params.length}`,
      params,
    );
    return res.rows.map(mapPgScan);
  }
  const store = readStore();
  let items = store.scans;
  if (userId) items = items.filter((s) => !s.user_id || s.user_id === userId);
  if (search.trim()) {
    const q = search.trim().toLowerCase();
    items = items.filter(
      (s) =>
        (s.requested_url || '').toLowerCase().includes(q) ||
        (s.page_title || '').toLowerCase().includes(q),
    );
  }
  return items.slice(0, Math.min(Math.max(limit, 1), 100));
}

async function getScanById(id) {
  if (mode === 'postgres') {
    const res = await pool.query('SELECT * FROM scans WHERE id = $1', [id]);
    return mapPgScan(res.rows[0]);
  }
  const store = readStore();
  return store.scans.find((s) => s.id === id) || null;
}

async function deleteScanById(id) {
  if (mode === 'postgres') {
    const res = await pool.query('DELETE FROM scans WHERE id = $1', [id]);
    return res.rowCount > 0;
  }
  const store = readStore();
  const before = store.scans.length;
  store.scans = store.scans.filter((s) => s.id !== id);
  writeStore(store);
  return store.scans.length < before;
}

async function getDashboardStats(userId = null) {
  const scans = await listScans({ limit: 100, userId });
  const totalWebsitesScanned = scans.length;
  const totalIssues = scans.reduce((acc, s) => acc + (s.total_violations || 0), 0);
  const criticalIssues = scans.reduce((acc, s) => acc + (s.critical_count || 0), 0);
  const scored = scans.filter((s) => typeof s.score_overall === 'number');
  const averageScore = scored.length
    ? Math.round(scored.reduce((acc, s) => acc + s.score_overall, 0) / scored.length)
    : null;
  return {
    total_websites_scanned: totalWebsitesScanned,
    total_accessibility_issues: totalIssues,
    critical_issues: criticalIssues,
    average_accessibility_score: averageScore,
    recent_scans: scans.slice(0, 10),
  };
}

module.exports = {
  initDb,
  getDbMode,
  findUserByEmail,
  findUserById,
  createUser,
  createToken,
  findUserByToken,
  deleteToken,
  saveScan,
  listScans,
  getScanById,
  deleteScanById,
  getDashboardStats,
};
