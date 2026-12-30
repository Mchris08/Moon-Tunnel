const express = require('express');
const pg = require('pg');
const crypto = require('crypto');
const path = require('path');
pg.types.setTypeParser(20, Number);

const DB = process.env.DATABASE_URL;
const pool = new pg.Pool({
  connectionString: DB,
  ssl: DB && !/localhost|127\.0\.0\.1/.test(DB) ? { rejectUnauthorized: false } : false
});
const SECRET = process.env.TOKEN_SECRET || 'change-me';
const ADMIN_PW = process.env.ADMIN_PASSWORD || 'admin123';
const DEFAULTS = {
  reward_minutes: 30, daily_reward_limit: 20, reward_cooldown_s: 30,
  announcement: '', maintenance: false, min_version: 1, update_url: '', social_links: [], min_version_name: '', latest_version_name: '', update_notes: '',
  socials: { telegram: '', whatsapp: '', youtube: '', facebook: '' },
  ads: { provider: 'applovin', sdk_key: '', rewarded_unit: '' }
};

const app = express();
app.use(express.json({ limit: '50kb' }));

const q = (sql, p) => pool.query(sql, p);
const wrap = fn => (req, res) => fn(req, res).catch(e => { console.error(e); res.status(500).json({ error: 'server_error' }); });

async function init() {
  await q(`CREATE TABLE IF NOT EXISTS devices(
    id TEXT PRIMARY KEY, balance_ms BIGINT DEFAULT 0, expires_at BIGINT DEFAULT 0,
    banned BOOLEAN DEFAULT FALSE, created_at BIGINT, last_seen BIGINT)`);
  await q(`CREATE TABLE IF NOT EXISTS rewards(id SERIAL PRIMARY KEY, device_id TEXT, at BIGINT, ms BIGINT)`);
  await q(`CREATE TABLE IF NOT EXISTS servers(
    id SERIAL PRIMARY KEY, name TEXT, protocol TEXT, host TEXT, port INT,
    sni TEXT DEFAULT '', payload TEXT DEFAULT '', dns TEXT DEFAULT '1.1.1.1',
    require_root BOOLEAN DEFAULT FALSE, mobile_only BOOLEAN DEFAULT FALSE,
    enabled BOOLEAN DEFAULT TRUE, extra TEXT DEFAULT '', sort INT DEFAULT 0)`);
  await q(`CREATE TABLE IF NOT EXISTS settings(k TEXT PRIMARY KEY, v TEXT)`);
  const s = await q(`SELECT 1 FROM settings WHERE k='main'`);
  if (!s.rowCount) await q(`INSERT INTO settings VALUES('main',$1)`, [JSON.stringify(DEFAULTS)]);
  const c = await q(`SELECT COUNT(*)::int AS n FROM servers`);
  if (!c.rows[0].n) await q(`INSERT INTO servers(name,protocol,host,port) VALUES('Moon Fast (Auto)','VLESS','example.com',443)`);
}

async function getSettings() {
  const r = await q(`SELECT v FROM settings WHERE k='main'`);
  const s = r.rows[0] ? JSON.parse(r.rows[0].v) : {};
  return { ...DEFAULTS, ...s, socials: { ...DEFAULTS.socials, ...(s.socials || {}) }, ads: { ...DEFAULTS.ads, ...(s.ads || {}) } };
}

async function device(id) {
  if (typeof id !== 'string' || !/^[\w-]{8,64}$/.test(id)) return null;
  const now = Date.now();
  await q(`INSERT INTO devices(id,created_at,last_seen) VALUES($1,$2,$2)
           ON CONFLICT(id) DO UPDATE SET last_seen=$2`, [id, now]);
  return (await q(`SELECT * FROM devices WHERE id=$1`, [id])).rows[0];
}
const view = d => ({ balance_ms: d.balance_ms, expires_at: d.expires_at, server_time: Date.now(), active: d.expires_at > Date.now() });

app.get('/', (req, res) => res.send('Moon Tunnel server OK'));

app.get('/api/config', wrap(async (req, res) => {
  const s = await getSettings();
  const sv = await q(`SELECT id,name,protocol,host,port,sni,payload,dns,require_root,mobile_only,extra FROM servers WHERE enabled ORDER BY sort,id`);
  res.json({ settings: s, servers: sv.rows });
}));

function verLt(a, b) {
  const p = s => String(s || '').trim().replace(/^v/i, '').split('.').map(x => parseInt(x, 10) || 0);
  const x = p(a), y = p(b);
  for (let i = 0; i < Math.max(x.length, y.length); i++) {
    const m = x[i] || 0, n = y[i] || 0;
    if (m !== n) return m < n;
  }
  return false;
}
async function tooOld(req) {
  const s = await getSettings(), b = req.body || {};
  const byName = s.min_version_name && verLt(b.app_version || '0', s.min_version_name);
  const byBuild = +s.min_version > 1 && (+b.app_build || 0) < +s.min_version;
  return byName || byBuild;
}
app.post('/api/status', wrap(async (req, res) => {
  const d = await device(req.body.device_id);
  if (!d) return res.status(400).json({ error: 'bad_device' });
  if (d.banned) return res.status(403).json({ error: 'banned' });
  res.json(view(d));
}));

app.post('/api/connect', wrap(async (req, res) => {
  if (await tooOld(req)) return res.status(426).json({ error: 'update_required', message: 'Please update the app to continue.' });
  const d = await device(req.body.device_id);
  if (!d) return res.status(400).json({ error: 'bad_device' });
  if (d.banned) return res.status(403).json({ error: 'banned' });
  const s = await getSettings();
  if (s.maintenance) return res.status(503).json({ error: 'maintenance' });
  const now = Date.now();
  const ms = (s.free_session_minutes || 9) * 60000;
  const r = await q(`UPDATE devices SET expires_at=$2, balance_ms=0 WHERE id=$1 RETURNING *`, [d.id, now + ms]);
  res.json(view(r.rows[0]));
}));

app.post('/api/disconnect', wrap(async (req, res) => {
  const d = await device(req.body.device_id);
  if (!d) return res.status(400).json({ error: 'bad_device' });
  const now = Date.now();
  const r = await q(`UPDATE devices SET balance_ms=0, expires_at=0 WHERE id=$1 RETURNING *`, [d.id]);
  res.json(view(r.rows[0]));
}));

app.post('/api/reward', wrap(async (req, res) => {
  if (await tooOld(req)) return res.status(426).json({ error: 'update_required', message: 'Please update the app to continue.' });
  const d = await device(req.body.device_id);
  if (!d) return res.status(400).json({ error: 'bad_device' });
  if (d.banned) return res.status(403).json({ error: 'banned' });
  const s = await getSettings();
  const now = Date.now();
  const last = await q(`SELECT MAX(at) AS m FROM rewards WHERE device_id=$1`, [d.id]);
  if (last.rows[0].m && now - last.rows[0].m < s.reward_cooldown_s * 1000) return res.status(429).json({ error: 'too_fast' });
  const cnt = await q(`SELECT COUNT(*)::int AS n FROM rewards WHERE device_id=$1 AND at>$2`, [d.id, now - 86400000]);
  if (cnt.rows[0].n >= s.daily_reward_limit) return res.status(429).json({ error: 'daily_limit' });
  if (d.expires_at <= now) return res.status(409).json({ error: 'not_connected' });
  const ms = s.reward_minutes * 60000;
  await q(`INSERT INTO rewards(device_id,at,ms) VALUES($1,$2,$3)`, [d.id, now, ms]);
  const r = await q(`UPDATE devices SET expires_at=expires_at+$2 WHERE id=$1 RETURNING *`, [d.id, ms]);
  res.json(view(r.rows[0]));
}));

const sign = p => { const b = Buffer.from(JSON.stringify(p)).toString('base64url');
  return b + '.' + crypto.createHmac('sha256', SECRET).update(b).digest('base64url'); };
function verify(t) {
  try { const [b, m] = t.split('.');
    const ok = crypto.createHmac('sha256', SECRET).update(b).digest('base64url');
    if (m.length !== ok.length || !crypto.timingSafeEqual(Buffer.from(m), Buffer.from(ok))) return false;
    return JSON.parse(Buffer.from(b, 'base64url').toString()).exp > Date.now();
  } catch (e) { return false; }
}
const auth = (req, res, next) => verify((req.headers.authorization || '').replace('Bearer ', '')) ? next() : res.status(401).json({ error: 'auth' });

let fails = {};
app.post('/admin/api/login', (req, res) => {
  const ip = req.ip, f = fails[ip] || { n: 0, t: Date.now() };
  if (f.n >= 5 && Date.now() - f.t < 600000) return res.status(429).json({ error: 'locked' });
  if (req.body.password === ADMIN_PW) { delete fails[ip]; return res.json({ token: sign({ exp: Date.now() + 12 * 3600000 }) }); }
  fails[ip] = { n: f.n + 1, t: Date.now() };
  res.status(401).json({ error: 'wrong_password' });
});

app.get('/admin/api/stats', auth, wrap(async (req, res) => {
  const now = Date.now();
  const a = await q(`SELECT COUNT(*)::int AS devices, COUNT(*) FILTER (WHERE expires_at>$1)::int AS active FROM devices`, [now]);
  const r = await q(`SELECT COUNT(*)::int AS n FROM rewards WHERE at>$1`, [now - 86400000]);
  const s = await q(`SELECT COUNT(*)::int AS n FROM servers`);
  res.json({ ...a.rows[0], rewards_24h: r.rows[0].n, servers: s.rows[0].n });
}));

const SF = ['name', 'protocol', 'host', 'port', 'sni', 'payload', 'dns', 'require_root', 'mobile_only', 'enabled', 'extra', 'sort'];
app.get('/admin/api/servers', auth, wrap(async (req, res) => res.json((await q(`SELECT * FROM servers ORDER BY sort,id`)).rows)));
app.post('/admin/api/servers', auth, wrap(async (req, res) => {
  const b = req.body;
  const r = await q(`INSERT INTO servers(name,protocol,host,port,sni,payload,dns,require_root,mobile_only,enabled,extra,sort)
    VALUES($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12) RETURNING *`,
    [b.name, b.protocol, b.host, +b.port || 443, b.sni || '', b.payload || '', b.dns || '1.1.1.1', !!b.require_root, !!b.mobile_only, b.enabled !== false, b.extra || '', +b.sort || 0]);
  res.json(r.rows[0]);
}));
app.put('/admin/api/servers/:id', auth, wrap(async (req, res) => {
  const b = req.body;
  const r = await q(`UPDATE servers SET name=$2,protocol=$3,host=$4,port=$5,sni=$6,payload=$7,dns=$8,require_root=$9,mobile_only=$10,enabled=$11,extra=$12,sort=$13 WHERE id=$1 RETURNING *`,
    [req.params.id, b.name, b.protocol, b.host, +b.port || 443, b.sni || '', b.payload || '', b.dns || '1.1.1.1', !!b.require_root, !!b.mobile_only, b.enabled !== false, b.extra || '', +b.sort || 0]);
  res.json(r.rows[0]);
}));
app.delete('/admin/api/servers/:id', auth, wrap(async (req, res) => { await q(`DELETE FROM servers WHERE id=$1`, [req.params.id]); res.json({ ok: true }); }));

app.get('/admin/api/settings', auth, wrap(async (req, res) => res.json(await getSettings())));
app.put('/admin/api/settings', auth, wrap(async (req, res) => {
  const b = req.body, s = await getSettings();
  const n = { ...s, ...b, socials: { ...s.socials, ...(b.socials || {}) }, ads: { ...s.ads, ...(b.ads || {}) } };
  ['reward_minutes', 'daily_reward_limit', 'reward_cooldown_s', 'min_version'].forEach(k => n[k] = +n[k] || DEFAULTS[k]);
  n.maintenance = !!n.maintenance;
  await q(`UPDATE settings SET v=$1 WHERE k='main'`, [JSON.stringify(n)]);
  res.json(n);
}));

app.get('/admin/api/devices', auth, wrap(async (req, res) => {
  const t = '%' + (req.query.q || '') + '%';
  res.json((await q(`SELECT * FROM devices WHERE id ILIKE $1 ORDER BY last_seen DESC LIMIT 100`, [t])).rows);
}));
app.post('/admin/api/devices/:id/ban', auth, wrap(async (req, res) => {
  await q(`UPDATE devices SET banned=$2 WHERE id=$1`, [req.params.id, !!req.body.banned]); res.json({ ok: true }); }));
app.post('/admin/api/devices/:id/grant', auth, wrap(async (req, res) => {
  await q(`UPDATE devices SET balance_ms=balance_ms+$2 WHERE id=$1`, [req.params.id, Math.round((+req.body.minutes || 0) * 60000)]); res.json({ ok: true }); }));

app.get('/privacy', wrap(async (req, res) => {
  const st = await getSettings();
  const em = String(st.contact_email || '').replace(/[&<>"']/g, c => '&#' + c.charCodeAt(0) + ';');
  const html = require('fs').readFileSync(path.join(__dirname, 'public', 'privacy.html'), 'utf8')
    .replace('{{CONTACT_EMAIL}}', em || 'not set yet');
  res.type('html').send(html);
}));
app.get('/admin', (req, res) => res.sendFile(path.join(__dirname, 'public', 'admin.html')));

init().then(() => app.listen(process.env.PORT || 3000, () => console.log('Moon Tunnel server running')))
  .catch(e => { console.error('DB init failed', e.message); process.exit(1); });
app.get('/admin/export', (req, res) => res.sendFile(path.join(__dirname, 'public', 'export.html')));
