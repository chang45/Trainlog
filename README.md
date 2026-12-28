# TrainLog 健身记录平台

> 《软件体系架构》课程大作业：五视图架构设计 + 全栈实现 + 开发 Skill 包

## 功能

| 模块 | 说明 |
| --- | --- |
| 训练记录 | 增删改查、连续记录单个动作、按类型/日期筛选、CSV 导出 |
| 训练会话 | 会话草稿、多动作原子保存、逐组重量和次数、组间休息倒计时、动作库关联 |
| 训练计划 | 周计划模板、计划项管理、按训练日期与类型自动完成（同日同种训练只计一次） |
| 教练协作 | 邀请绑定、查看授权学员记录、创建与修改周计划、撤销授权 |
| 饮食管理 | 按餐次记录、图片 AI 识别（MQ 异步） |
| AI 分析 | 训练热量、每日热量（BMR/TDEE）、蛋白质目标 |
| AI 助手 | 异步提问（占位消息 + 轮询）、历史对话、数据概览 |
| 好友与聊天 | 搜索、申请/审批、WebSocket 实时消息、未读数 |
| 成就 | 10 类徽章动态计算 |
| 动作库 | 42 个动作、肌群筛选、教学视频 |
| 数据统计 | 7/30/90 天训练量、类型分布 |
| 训练洞察 | 日历、肌群分布、个人最大负重与单次动作训练容量、基于真实记录的 AI 周报 |
| 动作进步曲线 | 按具体动作、30/90/365 天查询每日最大负重、总次数和容量趋势 |
| AI 多会话 | 独立对话、停止生成、重新生成最新回复、后台完成通知 |
| 消息通知 | 教练计划、成就解锁、到期训练提醒与已读状态（站内同步） |
| 管理员 | 用户角色管理、动作/视频库、失败识别任务重试 |

## 技术栈

- **后端**：Java 17 · Spring Boot 4.0.9 · MyBatis · MySQL 5.7 · Redis 7 · RabbitMQ 3 · JWT · Argon2id · 火山方舟 Ark · 阿里云 OSS
- **前端**：Vue 3 · Vite 5 · vue-router 4 · axios

## 快速启动（Docker Compose）

```bash
# 1. 准备环境变量（可选：不填也能用默认值启动）
cp .env.example .env
# 编辑 .env，填入 OSS / Ark 密钥（不填时 AI 会走本地公式降级）

# 2. 一键启动
docker compose up -d --build
```

访问：

| 服务 | 地址 |
| --- | --- |
| 前端 | http://localhost |
| 后端 | http://localhost:8080 |
| Swagger | http://localhost:8080/swagger-ui.html |
| RabbitMQ 管理台 | http://localhost:15672（guest / guest） |

> 首次启动会构建后端 jar 与前端 dist，需要几分钟（取决于网络）。
> MySQL 首次启动会自动建表并导入动作库。已有动作库先执行 `backend1/TrainLog/sql/training_exercise_expansion.sql` 补齐动作，再执行 `backend1/TrainLog/sql/training_exercise_oss.sql` 迁移旧的本地地址。
> 升级修改密码功能时，已有数据库请先执行 `backend1/TrainLog/sql/password_version_upgrade.sql`，为用户表补充密码版本。脚本可重复执行，新库已包含该字段。登录后点击头像，进入「账号设置 → 修改密码」。新密码需 8 至 64 位，包含英文字母和数字，并与原密码不同。修改成功后所有设备需重新登录。`PUT /api/auth/password` 仅接收 `currentPassword` 和 `newPassword`，确认密码只在页面校验。每个账号每分钟默认最多验证 5 次，可以通过 `app.security.password-change-per-minute` 调整。
> 从旧版升级日训练计数规则时，备份数据库并停止旧后端，再对现有数据库执行 `backend1/TrainLog/sql/weekly_task_daily_credit.sql`，去掉同日同类重复的完成关联；所有训练记录与计划保留不变。新建数据库不需要该脚本。
> 升级训练会话功能的旧库需先执行 `backend1/TrainLog/sql/workout_upgrade.sql`（仅新增四张表，可重复执行，不改写现有训练记录），然后更新前后端。站内通知在打开通知页时同步，登录后前台定期刷新；AI 周报复用现有小练助手。
> 升级自动热量估算功能时，已有数据库先执行 `backend1/TrainLog/sql/training_calorie_async.sql`（可重复执行，仅新增字段和索引，不自动回算历史记录）。快速记录和完整训练保存后由独立后台线程池估算热量，AI 不可用时以 MET 公式兜底；手动填写热量优先。数据库任务状态支持多实例抢占、有限重试和超时恢复。
> 升级 AI 多会话前先备份数据库并执行 `backend1/TrainLog/sql/assistant_conversations.sql`，已有消息进入各用户的「历史对话」，脚本可重复执行。同一用户仍只允许一个后台生成任务，可切换其他会话或页面。停止生成保留已写回内容；重新生成最新回复保留旧版本但不加入后续上下文。

教学视频和封面使用私有 OSS。数据库存储不带签名的完整地址，后端通过 `TRAINLOG_OSS_*` 配置生成临时播放链接。部署时需配置对应存储桶的读取权限，管理员上传还需要写入教学视频目录的权限。

## 手动启动（开发）

前置：JDK 17、Maven、Node 18+、MySQL 5.7、Redis、RabbitMQ。

```bash
# 1. 初始化数据库
mysql -u root -p -e "CREATE DATABASE IF NOT EXISTS trainlog DEFAULT CHARSET utf8mb4"
mysql -u root -p trainlog < backend1/TrainLog/sql/00-schema.sql
mysql -u root -p --default-character-set=utf8mb4 trainlog < backend1/TrainLog/sql/training_exercise.sql
mysql -u root -p --default-character-set=utf8mb4 trainlog < backend1/TrainLog/sql/training_exercise_videos.sql
mysql -u root -p --default-character-set=utf8mb4 trainlog < backend1/TrainLog/sql/training_exercise_expansion.sql
mysql -u root -p --default-character-set=utf8mb4 trainlog < backend1/TrainLog/sql/training_exercise_catalog.sql

# 2. 启动后端
cd backend1/TrainLog
mvn spring-boot:run

# 3. 启动前端（另开终端）
cd frontend
npm install
npm run dev
```

访问 http://localhost:5173 。

## 测试账号

| 角色 | 用户名 | 密码 |
| --- | --- | --- |
| 管理员 | admin | 123456 |
| 训练者 / 教练 | 注册新账号；管理员在用户管理中分配 COACH 角色 | 自行设置 |

> 登录需输入图形验证码（按登录页图片输入）。

### 管理员重置用户密码

使用管理员账号进入「管理后台 → 用户管理」，按用户名或昵称查找账号。点击「重置密码」，核对用户名和编号，输入两次新密码后点击「确认重置」。请私下告知用户新密码，并提醒用户登录后自行修改。

- 仅限已启用的训练者和教练。管理员本人可在「账号设置 → 修改密码」中修改自己的密码。
- 重置后，目标账号在所有设备上的旧登录凭据立即失效，下一次受保护请求会要求重新登录。管理员的会话保持有效。
- `PUT /api/admin/users/{id}/password` 仅接收 `newPassword`。密码需 8 至 64 位，包含英文字母和数字。响应和操作日志均不包含密码。已有 `password_version` 字段的数据库无需再次升级。

## 测试与检查

```bash
# 后端单元测试
cd backend1/TrainLog && mvn -Dtest=CoachAccessTests,TrainingExerciseMediaTests,RabbitMqConverterTests,DietRecognitionLeaseManagerTests test

# 分层依赖检查（Skill 脚本）
python 大作业/02-开发Skill/module-generator/scripts/check-layering.py
cd frontend && npm test && npm run build
```

## 目录结构

```
TrainLog/
├── backend1/TrainLog/        # 后端源码
│   ├── src/main/java/...     # 分层代码
│   ├── src/main/resources/   # 配置 + mapper XML
│   ├── sql/                  # 建表脚本（00-schema.sql 为全量）
│   └── Dockerfile
├── frontend/                 # 前端源码
│   ├── src/
│   └── Dockerfile + nginx.conf
├── docker-compose.yml        # 一键启动
├── 大作业/                   # 课程交付物
│   ├── 00-提交清单.md
│   ├── 01-架构设计文档/      # 五视图 + ADR + 图源
│   ├── 02-开发Skill/         # 5 个 Skill 包
│   ├── 03-源码/              # 启动说明
│   ├── 04-演示/              # 图片 / PPT / 视频脚本
│   └── 05-附录/
└── README.md
```

## 架构文档

- 架构设计说明书：`大作业/01-架构设计文档/架构设计说明书.pdf`（可编辑源 `.md`）
- ADR（11 条）：`大作业/01-架构设计文档/adr/`
- 架构图源：`大作业/01-架构设计文档/images/*.mmd`，对应 SVG 渲染图
- Skill 包：`大作业/02-开发Skill/`

## 常见问题

| 问题 | 解决 |
| --- | --- |
| 登录报“网络异常” | 确认后端 8080 已启动 |
| AI 无回复/很慢 | 大模型生成需要 20–40 秒，前端会显示“生成中”；未配置 `ARK_API_KEY` 时自动降级公式 |
| 视频不显示 | 管理端「动作 / 视频库」里配置 B 站链接或上传 mp4 |
| RabbitMQ 报 406 | 先核对声明与已有队列参数；隔离测试队列可重建，业务队列必须先排空、确认数据与迁移方案，切勿直接删除 |
| 端口冲突 | `netstat -ano` 查占用，`taskkill /PID <pid> /F` |

## 设计要点

- **分层单向依赖**：controller → service → mapper，SQL 全在 XML
- **异步链路**：饮食识别走 RabbitMQ（含死信），AI 助手走线程池 + 轮询
- **认证**：JWT + Redis 黑名单，支持主动登出
- **降级**：大模型不可用时自动回退本地公式
- **权限**：`USER` / `COACH` / `ADMIN`，教练需建立有效绑定及数据授权，管理员接口校验角色


## 课程提交副本维护

开发以根目录源码为准；提交前从根目录执行 `powershell -ExecutionPolicy Bypass -File scripts/sync-course.ps1 -RefreshOpenApi`（运行后端后刷新接口文档）。脚本过滤真实环境配置、日志、依赖和构建产物。不提交 `.tools`、`.dsh_tmp` 与运行日志。数据库增量脚本只用于旧库升级，新的空库直接按 Compose 初始化。

教学视频与封面全部托管在私有 OSS 的 `exercise-videos/0e2c52cbcfcb/`，已逐一核验 86 个对象与原本地文件内容一致。旧登录背景已归档至同一桶的 `site-assets/legacy/hero-bg-4efc2475b124867d.jpg`，不参与当前登录页加载；当前登录/注册页面素材仍在 `frontend/src/assets/`，随前端打包，历史 `frontend-public/` 已移除。

正式交付材料位于 `大作业/`；使用 `python scripts/export-course.py` 打包为 `提交成果/s26051403_刘文杰_TrainLog_预提交.zip`。先阅读 `大作业/00-提交清单.md`，预提交版本中仍有本人口播视频、在线地址、教师确认、Git 历史等未完成事项；不要将预演稿标成最终视频。

## 并发控制与可靠性

- **好友关系**：按用户 ID 升序获取 MySQL 行锁，双向好友关系唯一索引 `uk_friend_unordered`，申请的接受/拒绝使用状态条件更新；重新申请时正确更新申请方向。
- **训练计划**：按用户串行执行创建、删除、激活与计划项修改；`uk_active_personal_program` 保证最多一个激活的个人计划；教练和学员前端编辑时携带 `version`，旧版本返回 409，不覆盖其他端修改。
- **教练业务**：邀请、接受、解绑和任务写入遵循一致的用户行锁顺序；已有学员绑定、周任务完成唯一约束继续生效。
- **AI 助手**：每用户最多一个 PENDING 占位任务（数据库唯一约束）；事务提交后调度独立线程池（2–6 线程、12 个排队位），满载明确返回失败状态；数据库时间统一超时回收（120 秒，每 15 秒扫描），迟到结果无法覆盖终态。
- **饮食识别**：`requestId` 由客户端生成并在网络重试中复用；`(user_id,request_id)` 唯一索引防止重复任务；每用户每分钟最多 6 次新提交、最多 3 个待处理任务；单后端实例最多 4 个饮食模型调用。原有 RabbitMQ 领取、租约、重试与死信机制保持不变；管理端实时展示待投递、排队、处理中和最早任务年龄，积压达到 100 条或等待达 300 秒时每分钟记录告警。

现有数据库升级：先停止旧版后端、备份数据库，在 **已有 TrainLog 数据库** 内执行 `backend1/TrainLog/sql/concurrency_upgrade.sql`，然后重新编译并启动后端。迁移支持重复执行，不删除业务数据；若历史数据违反新增唯一约束，应先检查重复记录再处理。全新环境直接使用 `backend1/TrainLog/sql/00-schema.sql`。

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

升级旧库：第一阶段脚本后执行 `backend1/TrainLog/sql/concurrency_upgrade_phase2.sql`，再重启后端并更新前端。新增列有默认值，旧聊天记录编号为 NULL，不删除历史数据。新建库直接使用同目录 00-schema.sql。

边界：Redis Pub/Sub 仅作实时通知（不是可靠消息队列），最终以 MySQL 持久化与 HTTP 补拉为准。通用重复提交是短时防护，不替代关键业务唯一索引；Redis 租约续期失效后无法提供跨存储的绝对 fencing，数据库唯一约束及条件更新继续兜底。日志指标为实例启动以来的内存计数，不是持久化审计告警；超过容量会丢弃日志但有计数。连接数与线程池参数为单实例限制，生产集群容量需要额外压测与监控。测试设置 `TRAINLOG_REDIS_TEST=true` 时启用真实 Redis 租约/幂等测试，并配置本机 Redis；测试使用独立键，不清空 Redis 数据库。

实际接口自测：设置 TRAINLOG_LIVE_SMOKE=true，并使用 trainlog_context_test_<独立后缀> 专用数据库（导入 00-schema.sql），启动 Maven 测试 LiveConcurrencySmokeTests。测试使用独立 Redis DB 15 和随机服务端端口，检查真实 HTTP、WebSocket 以及重连补拉；不要连接生产数据库。当前完整后端回归 42/42，前端 3/3 + 构建成功。
