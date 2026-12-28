# TrainLog 提交源码（与开发仓库同步）

本目录是可独立构建的源码副本。按评分要求保留后端、前端、SQL、启动脚本、配置示例、测试和 OpenAPI；不含 `node_modules`、`target`、真实 `.env`、日志及编辑器缓存。

## 目录

- `backend/`：Spring Boot 4.0.9 / MyBatis / JDK 17；`sql/00-schema.sql` 为空库全量结构，其他 SQL 含基础动作种子和已有库的升级脚本。
- `frontend/`：Vue 3、Vite 5、Three.js、axios；含回归测试。
- `frontend/src/assets/`：当前登录页的界面图片和视频随前端构建；教学媒体经私有 OSS 临时签名访问，不复制到提交副本。
- `docs/api/openapi.yaml`：从真实运行接口生成并按最新源码增补，72 路径、84 操作（采用 YAML 1.2 兼容 JSON 表示）。
- `docker-compose.yml`、`.env.example`、`AGENTS.md`：启动与规范；`docs/verification.md` 记录实测。

## Docker Compose 启动（推荐）

前置：Docker Engine 与 Compose 插件。保持在本目录执行：

安全注意：`APP_JWT_SECRET` 必须在 `.env` 配置新的随机强密钥；公开模板不再提供固定默认值。部署时不要复用开发机旧密钥。轮换现有环境的 JWT 密钥会使旧 token 失效，应在计划内进行。

```powershell
Copy-Item .env.example .env
# 编辑 .env，设置数据库密码、随机 JWT 密钥；需要 AI/教学媒体时填 Ark 和 OSS 配置。
docker compose config --quiet
docker compose up -d --build
docker compose ps
```

- 前端：http://localhost（Nginx）。后端文档：http://localhost:8080/swagger-ui.html。
- MySQL、Redis、RabbitMQ、后端诊断端口只绑定本机回环地址；Nginx 作为统一入口。
- 初次启动连网拉取镜像及依赖，时间受网络影响。MySQL 一次性初始化 17 表及 42 个动作；已有数据卷不自动重跑迁移，旧数据库升级先备份并按版本执行对应增量 SQL。
- ARK_API_KEY/ARK_MODEL、OSS 凭据按需配置。未配置时训练记录、计划、手工饮食等可运行；公式型 AI 功能可降级，图片识别或私有教学视频需真实外部服务。

## 手工启动（无 Docker）

前置：JDK 17+、Maven、Node 22、MySQL 5.7、Redis、RabbitMQ，先创建一个空数据库 `trainlog`，再顺序执行 `backend/sql/00-schema.sql`、`training_exercise.sql`、`training_exercise_videos.sql`、`training_exercise_expansion.sql`。不要对已有生产数据库重复执行全量结构。

```powershell
cd backend
Copy-Item src/main/resources/application-dev.example.yml src/main/resources/application-dev.yml
# 配置数据库等真实环境变量，示例不能替代本机密码。
mvn spring-boot:run
# 另开终端，回到提交目录
cd frontend
npm ci
npm run dev
```

浏览器访问 http://localhost:5173。登录需要图形验证码。初始化账号为配置的 `TRAINLOG_SEED_USERNAME`（默认 admin），初次密码由 `TRAINLOG_SEED_PASSWORD` 指定；注册独立普通账号，由管理员授予一个测试账号 COACH 角色。正式部署使用独立强密码及匿名演示数据，不使用真实个人账号。

## 回归测试

```powershell
cd backend
mvn '-Dtest=CoachAccessTests,TrainingExerciseMediaTests,RabbitMqConverterTests,DietRecognitionLeaseManagerTests' test
# 另开终端，回到提交目录
cd frontend
npm test
npm run build
```

CoachMapperIntegrationTests、DietRecognitionIntegrationTests 和 Spring 上下文测试涉及本地中间件或专用测试库。请只在隔离环境按测试说明执行，不使用生产数据。

## 并发控制与可靠性

- **好友关系**：按用户 ID 升序获取 MySQL 行锁，双向好友关系唯一索引 `uk_friend_unordered`，申请的接受/拒绝使用状态条件更新；重新申请时正确更新申请方向。
- **训练计划**：按用户串行执行创建、删除、激活与计划项修改；`uk_active_personal_program` 保证最多一个激活的个人计划；教练和学员前端编辑时携带 `version`，旧版本返回 409，不覆盖其他端修改。
- **教练业务**：邀请、接受、解绑和任务写入遵循一致的用户行锁顺序；已有学员绑定、周任务完成唯一约束继续生效。
- **AI 助手**：每用户最多一个 PENDING 占位任务（数据库唯一约束）；事务提交后调度独立线程池（2–6 线程、12 个排队位），满载明确返回失败状态；数据库时间统一超时回收（120 秒，每 15 秒扫描），迟到结果无法覆盖终态。
- **饮食识别**：`requestId` 由客户端生成并在网络重试中复用；`(user_id,request_id)` 唯一索引防止重复任务；每用户每分钟最多 6 次新提交、最多 3 个待处理任务；单后端实例最多 4 个饮食模型调用。原有 RabbitMQ 领取、租约、重试与死信机制保持不变；管理端实时展示待投递、排队、处理中和最早任务年龄，积压达到 100 条或等待达 300 秒时每分钟记录告警。

现有数据库升级：先停止旧版后端、备份数据库，在 **已有 TrainLog 数据库** 内执行 `backend/sql/concurrency_upgrade.sql`，然后重新编译并启动后端。迁移支持重复执行，不删除业务数据；若历史数据违反新增唯一约束，应先检查重复记录再处理。全新环境直接使用 `backend/sql/00-schema.sql`。

真实数据库并发回归测试：`BusinessConcurrencyIntegrationTests` 仅在设置 `TRAINLOG_CONCURRENCY_TEST_DB=trainlog_concurrency_test_<独立后缀>` 时启用。给该专用空库导入 `00-schema.sql`，同时设置 MySQL 用户名和密码环境变量，运行 `mvn -Dtest=BusinessConcurrencyIntegrationTests test`；测试用模拟 AI 和限流器，不调用真实模型或投递生产消息。模型调用并发上限是单实例容量，横向扩容时应通过网关或共享配额进一步限制总量。


## 第二阶段并发控制（2026-12-18）

| 模块 | 实现与参数 |
|---|---|
| WebSocket 聊天 | 每用户每实例最多 8 个会话，连接独立 FIFO（100 条待发送、5 秒发送超时）；慢连接断开后补拉。客户端生成 `clientMessageId`，数据库 `(from_user_id, client_message_id)` 唯一约束，同编号同内容重试返回已有消息；不同内容冲突。消息事务提交后经 Redis Pub/Sub 向各实例广播；客户端按数据库 ID 去重、指数退避重连、15 秒定期补拉、5 秒未收 ACK 使用原编号 HTTP 重试。 |
| 聊天已读 | 显式 `POST /api/chat/read?friendId=...&throughId=...`，按会话 ID 游标只更新该游标及之前的未读消息；后到消息不被提前清除。历史读取本身不再改动已读状态。 |
| 登录注册 | Redis token 租约续期 + 校验所有权 + Lua 原子释放；连续失败累加、到阈值封禁与成功清理均验证持锁 token 原子执行；累计登录次数 SQL 原子加一且检查 enabled，注册数据库唯一约束兜底。 |
| 个人资料 | 用户行锁 + `profileVersion` 乐观锁；用户资料、营养目标同一事务，头像也增加版本；旧版本返回 HTTP 409。 |
| 操作日志 | 独立 2–4 线程、500 队列，满载拒绝并计数、不阻塞主业务；写入失败独立计数，每分钟汇总告警；管理员 `GET /api/admin/operation-logs/metrics` 查看本实例指标。 |
| 全局接口 | 登录后的普通写请求使用 `X-Request-Id` 及请求指纹，Redis 租约互斥、成功编号保留 60 秒；业务失败释放，允许重试。并发冲突返回 409、基础设施暂时不可用返回 503。聊天、异步识别、助手等专用幂等接口采用自身业务策略，登出及已读不重复拦截。 |

升级旧库：第一阶段脚本后执行 `backend/sql/concurrency_upgrade_phase2.sql`，再重启后端并更新前端。新增列有默认值，旧聊天记录编号为 NULL，不删除历史数据。新建库直接使用同目录 00-schema.sql。

边界：Redis Pub/Sub 仅作实时通知（不是可靠消息队列），最终以 MySQL 持久化与 HTTP 补拉为准。通用重复提交是短时防护，不替代关键业务唯一索引；Redis 租约续期失效后无法提供跨存储的绝对 fencing，数据库唯一约束及条件更新继续兜底。日志指标为实例启动以来的内存计数，不是持久化审计告警；超过容量会丢弃日志但有计数。连接数与线程池参数为单实例限制，生产集群容量需要额外压测与监控。测试设置 `TRAINLOG_REDIS_TEST=true` 时启用真实 Redis 租约/幂等测试，并配置本机 Redis；测试使用独立键，不清空 Redis 数据库。

实际接口自测：设置 TRAINLOG_LIVE_SMOKE=true，并使用 trainlog_context_test_<独立后缀> 专用数据库（导入 00-schema.sql），启动 Maven 测试 LiveConcurrencySmokeTests。测试使用独立 Redis DB 15 和随机服务端端口，检查真实 HTTP、WebSocket 以及重连补拉；不要连接生产数据库。当前完整后端回归 42/42，前端 3/3 + 构建成功。
