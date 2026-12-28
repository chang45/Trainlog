import http from 'node:http';
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const BASE_URL = process.env.TARGET_URL || 'http://127.0.0.1:18081';
const UID = Number(process.env.TEST_UID || 30);
const USERNAME = process.env.TEST_USERNAME || 'perf_loadtest_20261223';

const here = path.dirname(fileURLToPath(import.meta.url));
const envPath = process.env.ENV_FILE || path.join(here, '..', '..', '.env');
const envText = fs.existsSync(envPath) ? fs.readFileSync(envPath, 'utf8') : '';
const env = Object.fromEntries(
  envText
    .split(/\r?\n/)
    .filter((line) => /^[A-Za-z0-9_]+=/.test(line))
    .map((line) => {
      const i = line.indexOf('=');
      return [line.slice(0, i), line.slice(i + 1)];
    })
);
const JWT_SECRET = process.env.APP_JWT_SECRET || env.APP_JWT_SECRET;
if (!JWT_SECRET) {
  throw new Error('APP_JWT_SECRET 未找到：请设置 ENV_FILE 指向含 APP_JWT_SECRET 的 .env，或直接设置 APP_JWT_SECRET');
}

function createToken() {
  const b64 = (x) => Buffer.from(x).toString('base64url');
  const now = Math.floor(Date.now() / 1000);
  const header = b64(JSON.stringify({ alg: 'HS256', typ: 'JWT' }));
  const payload = b64(
    JSON.stringify({ userId: UID, username: USERNAME, role: 'USER', iat: now, exp: now + 7200 })
  );
  const sig = crypto
    .createHmac('sha256', JWT_SECRET)
    .update(header + '.' + payload)
    .digest('base64url');
  return header + '.' + payload + '.' + sig;
}

const token = createToken();
const base = new URL(BASE_URL);

function requestOnce(agent, requestPath) {
  return new Promise((resolve) => {
    const started = process.hrtime.bigint();
    const req = http.request(
      {
        hostname: base.hostname,
        port: base.port ? Number(base.port) : 80,
        path: requestPath,
        method: 'GET',
        agent,
        headers: { 'admin-token': token, accept: 'application/json' }
      },
      (res) => {
        let data = '';
        res.setEncoding('utf8');
        res.on('data', (chunk) => {
          data += chunk;
        });
        res.on('end', () => {
          const ms = Number(process.hrtime.bigint() - started) / 1e6;
          let ok = false;
          let error = null;
          try {
            const parsed = JSON.parse(data);
            ok = res.statusCode === 200 && parsed.code === 0;
            if (!ok) error = parsed.code === undefined ? 'http-' + res.statusCode : 'biz-' + parsed.code;
          } catch {
            error = 'parse-' + res.statusCode;
          }
          resolve({ ms, ok, error });
        });
      }
    );
    req.setTimeout(30000, () => req.destroy(new Error('timeout')));
    req.on('error', (err) => {
      resolve({
        ms: Number(process.hrtime.bigint() - started) / 1e6,
        ok: false,
        error: err.message || 'network'
      });
    });
    req.end();
  });
}

function pct(sorted, p) {
  if (!sorted.length) return 0;
  const idx = Math.min(sorted.length - 1, Math.ceil((p / 100) * sorted.length) - 1);
  return sorted[Math.max(0, idx)];
}

async function scenario(name, requestPath, concurrency, seconds) {
  const endAt = Date.now() + seconds * 1000;
  const agent = new http.Agent({ keepAlive: true, maxSockets: concurrency, maxFreeSockets: concurrency });
  const latencies = [];
  let requests = 0;
  let okCount = 0;
  const errors = {};
  const worker = async () => {
    while (Date.now() < endAt) {
      const r = await requestOnce(agent, requestPath);
      requests++;
      latencies.push(r.ms);
      if (r.ok) okCount++;
      else errors[r.error] = (errors[r.error] || 0) + 1;
    }
  };
  const started = process.hrtime.bigint();
  await Promise.all(Array.from({ length: concurrency }, () => worker()));
  const elapsed = Number(process.hrtime.bigint() - started) / 1e9;
  agent.destroy();
  const sorted = latencies.sort((a, b) => a - b);
  const result = {
    name,
    concurrency,
    seconds,
    elapsedSeconds: Number(elapsed.toFixed(2)),
    requests,
    successes: okCount,
    failures: requests - okCount,
    rps: Number((requests / elapsed).toFixed(1)),
    p50Ms: Number(pct(sorted, 50).toFixed(2)),
    p90Ms: Number(pct(sorted, 90).toFixed(2)),
    p95Ms: Number(pct(sorted, 95).toFixed(2)),
    p99Ms: Number(pct(sorted, 99).toFixed(2)),
    maxMs: Number((sorted[sorted.length - 1] || 0).toFixed(2)),
    errors
  };
  console.log(JSON.stringify(result));
  await new Promise((resolve) => setTimeout(resolve, 1000));
  return result;
}

const results = [];
const listPath = '/api/training/records?page=1&size=20';
const deepPath = '/api/training/records?page=499&size=20';
const statsPath = '/api/training/stats?days=30';

for (const c of [1, 5, 10, 20]) {
  results.push(await scenario('records-c' + c, listPath, c, c >= 10 ? 20 : 15));
}
for (const c of [1, 5]) {
  results.push(await scenario('stats-c' + c, statsPath, c, 15));
}
for (const c of [1, 5, 10]) {
  results.push(await scenario('deep-records-c' + c, deepPath, c, 15));
}

fs.writeFileSync(
  path.join(here, 'target_results.json'),
  JSON.stringify({ timestamp: new Date().toISOString(), baseUrl: BASE_URL, testUserId: UID, results }, null, 2)
);
