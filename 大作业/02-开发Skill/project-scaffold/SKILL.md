---
name: project-scaffold
description: 初始化或校验 TrainLog 的工程脚手架与分层规范。当用户要求“新建项目”“补齐目录结构”“检查工程规范”，或需要生成分层包结构、AGENTS.md、配置文件模板时使用。生成结果严格遵守本项目 controller → service → mapper 的单向依赖约定。
---

## 适用场景

- 从零初始化一个符合分层规范的 Spring Boot + Vue 项目
- 检查现有项目是否符合目录结构、命名与依赖规范
- 生成 AGENTS.md、application.yml、.env.example 等工程文件

## 前置条件

- 已确定包名（`org.examplexxx.trainlog`）与模块清单
- 已安装 JDK 17、Maven、Node 18+

## 执行步骤

1. 运行 `scripts/init_project.py <目标目录>`，生成分层包结构与空模块文件
2. 把 `templates/AGENTS.md` 复制到项目根目录
3. 复制 `templates/application.yml` 与 `templates/.env.example`
4. 运行 `scripts/check_naming.py` 检查命名与依赖方向
5. 执行 `mvn -q compile` 确认可编译

## 本项目强制约束（违反即视为错误）

- 分层包：`controller / service / service.impl / mapper / entity / dto / vo / enums / constant / config / interceptor / aspect / exception / result / utils`
- **禁止** Controller 直接调用 Mapper
- **禁止** 领域层（entity）依赖 Spring Web 注解
- 所有 SQL 放 `resources/mapper/*.xml`，禁止 `#{}` 之外的拼接
- 统一构造器注入（`private final`），禁止 `@Autowired` 字段注入
- 密钥全部走环境变量（.env），`.env` 必须在 `.gitignore` 中
- 统一返回 `Result<T>`，错误消息集中 `ErrorCode`

## 输出物

- 分层目录结构
- `AGENTS.md`
- `application.yml` / `.env.example`
- 命名与依赖检查报告

## 自检清单

- [ ] 目录结构与规范一致
- [ ] AGENTS.md 已创建
- [ ] `.env` 已加入 `.gitignore`
- [ ] `mvn compile` 通过

## 常见错误与反例

- 反例：将具体数据库密码/OSS AK/SK写入模板；正确：仅提交公开示例，真实值走本地环境变量。
- 反例：在项目根目录重复创建另一个 src；正确：确认后端实际根路径并保留既有代码。
