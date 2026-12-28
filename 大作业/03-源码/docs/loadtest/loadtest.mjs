import http from 'node:http';
import crypto from 'node:crypto';
import fs from 'node:fs';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

// 用法（在 03-源码 目录下执行）：
//   ENV_FILE=.env TEST_UID=<压测用户ID> TEST_USERNAME=<压测用户名> node docs/loadtest/loadtest.mjs
// 也可以直接设置 APP_JWT_SECRET 环境变量；TARGET_URL 默认 http://127.0.0.1:18081
const BASE_URL = process.env.TARGET_URL || 'http://127.0.0.1:18081';
const UID = Number(process.env.TEST_UID || 30);
const USERNAME = process.env.TEST_USERNAME || 'perf_loadtest_20261223';
const DURATION_SCALE = Number(process.env.DURATION_SCALE || 1);

const envPath = process.env.ENV_FILE || path.join(path.dirname(fileURLToPath(import.meta.url)), '..', '..', '.env');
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

function token() {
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

const TOKEN = token();
const base = new URL(BASE_URL);
const requestOpts = {
  hostname: base.hostname,
  port: base.port ? Number(base.port) : 80,
  headers: {
    'admin-token': TOKEN,
    accept: 'application/json'
  }
};

function requestOnce(agent, requestPath, method = 'GET', body = null) {
  return new Promise((resolve) => {
    const started = process.hrtime.bigint();
    const options = {
      ...requestOpts,
      path: requestPath,
      method,
      agent
    };
    if (body !== null) {
      options.headers = {
        ...requestOpts.headers,
        'content-type': 'application/json',
        'content-length': Buffer.byteLength(body)
      };
    }
    const req = http.request(options, (res) => {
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
          if (!ok) {
            error = parsed.code === undefined ? 'http-' + res.statusCode : 'biz-' + parsed.code;
          }
        } catch {
          error = 'parse-' + res.statusCode;
        }
        resolve({ ms, ok, error });
      });
    });
    req.setTimeout(20000, () => {
      req.destroy(new Error('timeout'));
    });
    req.on('error', (err) => {
      resolve({
        ms: Number(process.hrtime.bigint() - started) / 1e6,
        ok: false,
        error: err.message || 'network'
      });
    });
    if (body !== null) req.write(body);
    req.end();
  });
}

function percentile(sorted, p) {
  if (!sorted.length) return 0;
  const idx = Math.min(sorted.length - 1, Math.ceil((p / 100) * sorted.length) - 1);
  return sorted[Math.max(0, idx)];
}

async function runScenario({ name, paths, concurrency, seconds, bodyFactory }) {
  const durationMs = seconds * 1000 * DURATION_SCALE;
  const agent = new http.Agent({
    keepAlive: true,
    maxSockets: concurrency,
    maxFreeSockets: concurrency
  });
  const latencies = [];
  let requests = 0;
  let successes = 0;
  const errors = {};
  const endAt = Date.now() + durationMs;
  let counter = 0;

  const worker = async () => {
    while (Date.now() < endAt) {
      const index = counter++;
      const target = paths[index % paths.length];
      const body = bodyFactory ? bodyFactory(index) : null;
      const result = await requestOnce(agent, target.path, target.method || 'GET', body);
      requests++;
      latencies.push(result.ms);
      if (result.ok) {
        successes++;
      } else {
        errors[result.error] = (errors[result.error] || 0) + 1;
      }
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
    plannedSeconds: seconds * DURATION_SCALE,
    elapsedSeconds: Number(elapsed.toFixed(2)),
    requests,
    successes,
    failures: requests - successes,
    errorRatePct: requests ? Number((((requests - successes) / requests) * 100).toFixed(3)) : 0,
    rps: Number((requests / elapsed).toFixed(1)),
    successRps: Number((successes / elapsed).toFixed(1)),
    p50Ms: Number(percentile(sorted, 50).toFixed(2)),
    p90Ms: Number(percentile(sorted, 90).toFixed(2)),
    p95Ms: Number(percentile(sorted, 95).toFixed(2)),
    p99Ms: Number(percentile(sorted, 99).toFixed(2)),
    maxMs: Number((sorted[sorted.length - 1] || 0).toFixed(2)),
    errors
  };
  console.log(JSON.stringify(result));
  return result;
}

const readPaths = {
  stats: { path: '/api/training/stats?days=30' },
  records: { path: '/api/training/records?page=1&size=20' },
  deepRecords: { path: '/api/training/records?page=499&size=20' },
  exercises: { path: '/api/exercises' }
};

const today = '2026-12-23';
const writeBody = (n) =>
  JSON.stringify({
    title: '压测写入',
    category: 'STRENGTH',
    type: 'CHEST',
    trainingDate: today,
    durationMinutes: 30 + (n % 30),
    sets: 3,
    reps: 10,
    weightKg: 50,
    calories: 250,
    intensity: 7,
    notes: `perf-write-${Date.now()}-${n}`
  });

const results = [];
const scenarios = [  { name: 'stats-warmup', paths: [readPaths.stats], concurrency: 5, seconds: 3, warmup: true },
  { name: 'stats-c10', paths: [readPaths.stats], concurrency: 10, seconds: 15 },
  { name: 'stats-c50', paths: [readPaths.stats], concurrency: 50, seconds: 20 },
  { name: 'stats-c100', paths: [readPaths.stats], concurrency: 100, seconds: 20 },
  { name: 'stats-c200', paths: [readPaths.stats], concurrency: 200, seconds: 20 },
  { name: 'stats-c400', paths: [readPaths.stats], concurrency: 400, seconds: 20 },
  { name: 'stats-c200-endurance', paths: [readPaths.stats], concurrency: 200, seconds: 60 },
  { name: 'records-c50', paths: [readPaths.records], concurrency: 50, seconds: 15 },
  { name: 'records-c100', paths: [readPaths.records], concurrency: 100, seconds: 20 },
  { name: 'records-c200', paths: [readPaths.records], concurrency: 200, seconds: 20 },
  { name: 'deep-records-c50', paths: [readPaths.deepRecords], concurrency: 50, seconds: 15 },
  { name: 'deep-records-c100', paths: [readPaths.deepRecords], concurrency: 100, seconds: 20 },
  { name: 'mixed-read-c100', paths: [readPaths.stats, readPaths.records, readPaths.deepRecords], concurrency: 100, seconds: 20 },
  { name: 'mixed-read-c200', paths: [readPaths.stats, readPaths.records, readPaths.deepRecords], concurrency: 200, seconds: 20 },
  { name: 'exercises-c50', paths: [readPaths.exercises], concurrency: 50, seconds: 15 },
  { name: 'exercises-c100', paths: [readPaths.exercises], concurrency: 100, seconds: 15 },
  { name: 'write-c10', paths: [{ path: '/api/training/records', method: 'POST' }], concurrency: 10, seconds: 10, bodyFactory: writeBody },
  { name: 'write-c50', paths: [{ path: '/api/training/records', method: 'POST' }], concurrency: 50, seconds: 10, bodyFactory: writeBody }
];

// 预检：确认测试 JWT 有效、接口返回业务成功
{
  const agent = new http.Agent({ keepAlive: true });
  const preflight = await requestOnce(agent, readPaths.stats.path);
  console.log('PREFLIGHT ' + JSON.stringify(preflight));
  agent.destroy();
  if (!preflight.ok) {
    process.exit(1);
  }
}

for (const scenario of scenarios) {
  const result = await runScenario(scenario);
  if (!scenario.warmup) {
    results.push(result);
  }
  // 给服务和数据库一点缓冲，避免上一轮队列影响下一轮
  await new Promise((resolve) => setTimeout(resolve, 1500));
}

const output = {
  timestamp: new Date().toISOString(),
  baseUrl: BASE_URL,
  testUserId: UID,
  testData: '10,000 training records across 30 days',
  results
};
const outPath = path.join(path.dirname(fileURLToPath(import.meta.url)), 'results.json');
fs.writeFileSync(outPath, JSON.stringify(output, null, 2), 'utf8');
console.log('RESULTS_FILE=' + outPath);
