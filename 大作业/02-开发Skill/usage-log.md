# Skill 使用记录

以下首组 6 条为原有历史记录，需由本人根据真实交互及 Git 核实，不作为已验证的使用次数。第二组为 2026-12-17 在本机实际执行的验证记录。

| 日期 | Skill | 场景 | 生成物 | 修正 / 反思 |
| --- | --- | --- | --- | --- |
| 2026-11-25 | project-scaffold | 初始化 TrainLog 分层结构 | 15 个分层包 + AGENTS.md | 增加 mq / websocket / task 三个包 |
| 2026-11-26 | module-generator | 训练记录模块 | Controller / Service / Mapper / XML / Entity / DTO / VO | 补充统计聚合 SQL 与索引 |
| 2026-11-27 | module-generator | 饮食模块 | 同上 + 识别任务表 | 补充任务状态字段与 MQ 消费 |
| 2026-12-07 | module-generator | 好友与聊天模块 | 好友/消息 CRUD + WebSocket 端点 | 补充好友关系幂等约束 |
| 2026-12-09 | arch-doc-sync | 新增 AI 助手模块后同步文档 | 模块清单 + 接口数 | 发现文档 6.4 需补 AI 助手映射 |
| 2026-12-14 | test-and-quality | 全量分层与规范检查 | 违规报告 | 修复 CaptchaServiceImpl 明文验证码日志；补齐角色权限校验 |

## 本轮实际执行记录（已运行脚本）

| 日期 | Skill / 命令 | 实际场景和产物 | 验证、修正与反思 |
| --- | --- | --- | --- |
| 2026-12-17 | project-scaffold / `init_project.py` | 独立临时目录生成 19 层包与 resources/mapper | 仅用于验证脚手架，不冒充历史项目初始化；项目已存在时应隔离输出 |
| 2026-12-17 | module-generator / `gen_module.py CourseSample` | 在临时目录生成 Controller、Service、Impl、Mapper、Entity、XML 共 6 文件 | 模板骨架不是完整业务功能，需设计真实字段、约束、DTO 与测试；未纳入业务源码 |
| 2026-12-17 | module-generator / `check-layering.py` | 对临时生成模块执行分层检查 | `[OK]`；静态检查仅检查规则，不代替运行测试 |
| 2026-12-17 | arch-doc-sync / `scan_arch.py` | 真实开发项目扫描 Controller | 17 个 Controller、82 个注解接口（初版漏掉 PATCH；已补充扫描规则，运行 OpenAPI 83 操作为准）；调整为同时扫描架构及真实接口 |
| 2026-12-17 | test-and-quality / `run_checks.py` | 对真实开发项目执行质量门禁 | `[OK] 分层检查通过`；完整单测和前端构建另见 `03-源码/docs/verification.md` |
| 2026-12-17 | arch-doc-sync / `scripts/sync-architecture.mjs` | 依据当前 SQL 和 Markdown 同步 17 表数据字典、21 个 Mermaid 图源 | 导出 PDF 与 SVG 后再核对；图源和运行结果均需保持同步 |

部署 Skill 保留真实启动脚本及配置检查，但本机没有 Docker CLI，尚未成功运行该部署脚本，不计入实际使用成功次数。真实本机的开发服务验证见 `04-演示/部署验证.md`。

