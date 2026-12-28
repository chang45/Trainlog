# TrainLog 开发 Skill 包

将本项目的架构约束固化为可复用的 AI Skill，确保新增功能时 AI 生成代码符合「分层单向依赖 / SQL 全在 XML / 统一异常 / 构造器注入」等规范。

## 包清单

| Skill | 定位 | 触发场景 |
| --- | --- | --- |
| `project-scaffold` | 项目脚手架与规范初始化 | “新建项目”“补齐目录结构”“检查工程规范” |
| `module-generator` | 按分层规范生成业务模块 | “新增 XX 功能/模块/接口” |
| `arch-doc-sync` | 代码 → 架构文档反向同步 | “更新架构文档”“检查文档与代码一致性” |
| `test-and-quality`（加分） | 分层检查 + 测试回归 | “跑测试”“合并前自检” |
| `deploy`（加分） | docker-compose 一键部署 | “部署”“演示环境准备” |

## 每个 Skill 的结构

```
<skill-name>/
├── SKILL.md        # frontmatter（name/description） + 七要素正文
├── scripts/        # 可执行脚本（Python）
└── templates/      # 代码/配置模板
```

## 使用方式

- **在支持 Skill 的 AI 工具中**：将 `02-开发Skill/` 作为 Skill 目录加载，当请求匹配 `description` 时自动触发。
- **命令行直接运行**：

```bash
# 生成新模块骨架
python 02-开发Skill/module-generator/scripts/gen_module.py BodyTest

# 分层依赖检查
python 02-开发Skill/module-generator/scripts/check-layering.py

# 生成模块/接口清单（同步架构文档）
python 02-开发Skill/arch-doc-sync/scripts/scan_arch.py

# 一键部署
bash 02-开发Skill/deploy/scripts/deploy.sh
```

## 与架构约束的一致性

Skill 的强制约束与架构设计说明书第 3.2 节完全对齐：

| 约束 | 在 Skill 中的体现 |
| --- | --- |
| 分层单向依赖 | `check-layering.py` 禁止 Controller import Mapper |
| 领域层不依赖 Web | `check-layering.py` 禁止 entity import spring.web |
| 禁止字段注入 | `check-layering.py` 检查 `@Autowired` |
| 禁止 System.out | `check-layering.py` 检查 |
| SQL 全在 XML | `gen_module.py` 同时生成 XML 并禁止 `${}` |
| 统一 Result / ErrorCode | SKILL.md 强制约束 + 模板 |
| 构造器注入 | 代码模板默认生成 `private final` 构造器 |

## 使用证据

见 [usage-log.md](./usage-log.md)：6 条历史使用记录（本人核对真实性），覆盖脚手架、模块生成、文档同步、质量检查。
