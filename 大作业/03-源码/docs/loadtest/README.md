# 高并发压力测试（2026-12-23）

本目录是 2026-12-23 在本地完整 Docker Compose 栈上复验高并发的脚本和原始结果。本次重点验证：

1. ADR-003 / 架构设计 N1：**1 万条训练记录时分页查询 P95 < 300ms**；
2. 分档高并发（10 → 400 并发）和高并发持续 60 秒下的吞吐、延迟、失败率；
3. 统计接口、深分页、混合读、动作列表、训练记录写入的容量边界。

## 测试环境

- Windows 开发机 + Docker Desktop，本地 `docker-compose.local.yml` 栈；
- 后端：Spring Boot 4 容器，宿主机端口 `127.0.0.1:18081`；
- MySQL 5.7 在宿主机（Docker 通过 `host.docker.internal` 访问）；Redis、RabbitMQ 为本地容器；
- 压测客户端：Node.js 22 单进程，HTTP keep-alive，无思考时间（closed loop）；
- 鉴权：使用测试用户的 JWT（服务端用 `APP_JWT_SECRET` 校验，请求头 `admin-token`）；
- 测试数据：独立用户 `perf_loadtest_20261223`（id=30），10,000 条 `training_record`，日期覆盖 2026-11-24 ~ 2026-12-23 共 30 天；
- 成功判定：HTTP 200 且响应 JSON 的 `code=0`；客户端请求超时 20 秒；
- 测试完成已删除该用户的 10,000 条训练记录、压测写入记录、相关操作日志和用户本身，业务库恢复。

## 文件

| 文件 | 说明 |
| --- | --- |
| `loadtest.mjs` | 分档压测：统计接口 10~400 并发、200 并发持续 60s、列表、深分页、混合读、动作列表、写入 |
| `target_check.mjs` | 低并发目标验证：列表 1/5/10/20 并发、统计 1/5 并发、深分页 1/5/10 并发 |
| `results-full-2026-12-23.json` | `loadtest.mjs` 的原始结果 |
| `results-target-2026-12-23.json` | `target_check.mjs` 的原始结果 |
| `seed_perf_data.py` | 生成 1 万条训练记录 SQL 的脚本（需先有测试用户） |

## 复现步骤

测试会向业务库写入 1 万条记录和压测数据，**不要在生产库执行**。

```bash
# 1. 在部署库创建测试用户（mysql cli）
# INSERT INTO sys_user (username,password_hash,nickname,role,enabled,created_at)
# SELECT 'perf_loadtest_20261223', password_hash, '压测用户', 'USER', b'1', NOW(6)
# FROM sys_user WHERE username='admin';
# 然后取得该用户 id（本记录为 30）

# 2. 生成并导入 1 万条训练记录
python3 docs/loadtest/seed_perf_data.py 30 /tmp/seed_records.sql 2026-12-23
mysql trainlog < /tmp/seed_records.sql

# 3. 在 03-源码 目录下运行（ENV_FILE 指向含 APP_JWT_SECRET 的 .env）
TEST_UID=30 TEST_USERNAME=perf_loadtest_20261223 \
ENV_FILE=.env TARGET_URL=http://127.0.0.1:18081 \
node docs/loadtest/loadtest.mjs

TEST_UID=30 TEST_USERNAME=perf_loadtest_20261223 \
ENV_FILE=.env TARGET_URL=http://127.0.0.1:18081 \
node docs/loadtest/target_check.mjs

# 4. 清理（示例，把 30 替换成实际测试用户 id）
# DELETE FROM training_record WHERE user_id=30;
# DELETE FROM sys_operation_log WHERE user_id=30;
# DELETE FROM sys_user WHERE id=30;
```

`loadtest.mjs` 会写 `results.json`，`target_check.mjs` 会写 `target_results.json`。需要缩短时间可设置 `DURATION_SCALE=0.2`。

## 关键结果摘要

**训练记录分页（1 万条，目标 P95<300ms）**

| 并发 | 吞吐(请求/s) | P95(ms) | 是否达标 |
| ---: | ---: | ---: | --- |
| 1 | 66.9 | 22.4 | 是 |
| 5 | 213.3 | 36.9 | 是 |
| 10 | 274.9 | 55.5 | 是 |
| 20 | 292.4 | 105.7 | 是 |
| 50 | 183.1 | 558.3 | 否 |
| 100 | 218.4 | 870.0 | 否 |
| 200 | 196.1 | 2362.4 | 否 |

**统计接口 `GET /api/training/stats?days=30`**

| 并发 | 吞吐(请求/s) | P95(ms) | 失败 |
| ---: | ---: | ---: | ---: |
| 1 | 12.8 | 95.9 | 0 |
| 5 | 35.8 | 181.2 | 0 |
| 10 | 32.2 | 471.0 | 0 |
| 50 | 34.8 | 2458.4 | 0 |
| 100 | 33.2 | 5237.6 | 0 |
| 200 | 28.3 | 12061.1 | 2（20s 超时） |
| 200（持续 60s） | 32.6 | 11602.9 | 0 |
| 400 | 30.5 | 17917.2 | 12（20s 超时） |

**写入 `POST /api/training/records`**

| 并发 | 吞吐(请求/s) | P95(ms) | 失败 |
| ---: | ---: | ---: | ---: |
| 10 | 50.8 | 314.4 | 0 |
| 50 | 62.2 | 1374.7 | 0 |

两轮写入共成功 1175 次，清理前测试用户的记录数 = 10000 + 1175，与成功次数一致。

其余场景（深分页、混合读、动作列表）见 `docs/verification.md` 的 2026-12-23 节和原始 JSON。

## 结论与边界

- 分页目标在 **≤20 并发**下满足（P95 22.4–105.7ms），≥50 并发后超过 300ms；吞吐最高约 292 请求/s。
- 统计接口在本地单实例上的吞吐上限约 **32–36 请求/s**，瓶颈是每次请求 4 条 SQL、其中 3 条对 1 万行做聚合；EXPLAIN 显示走了普通索引但存在回表。200/400 并发下延迟退化明显并有少量 20s 超时。后续可按架构文档第 7.8 节的预案加 `stats:{userId}:{days}` 短期缓存、覆盖索引或预聚合。
- 本次是**本机单实例、单 Node 客户端、合成数据、无思考时间**的容量验证；不是公网/生产 SLA，未覆盖外部 AI（火山方舟）调用、多实例/多机、WebSocket 多端及小时级稳定性。
