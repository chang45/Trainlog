---
name: module-generator
description: 在 TrainLog 中按分层规范生成一个新的业务模块。当用户要求“新增 XX 功能/模块/接口”，或需要创建 Controller、Service、Mapper、DTO、Entity、数据库迁移脚本时使用。生成代码严格遵守 controller → service → mapper 的单向依赖约定。
---

## 适用场景

- 新增一个业务模块（如“体测记录”“器材管理”）
- 为已有模块补充接口

## 前置条件

- 已确认模块名（大驼峰，如 `BodyTest`）与涉及的数据库表
- 已在架构文档 6.4 映射表登记

## 执行步骤

1. 运行 `scripts/gen_module.py <模块名>`，生成 Controller / Service / ServiceImpl / Mapper / Entity / XML 骨架；根据实际字段补 DTO/VO、迁移与访问控制
2. 在 `resources/mapper/XxxMapper.xml` 中补充 SQL（禁止 `${}`）
3. 在 `enums/ErrorCode` 中补充错误码，禁止硬编码中文提示
4. 运行 `scripts/check-layering.py <源码目录>` 校验依赖方向
5. 执行编译并补充接口文档

## 本项目强制约束（违反即视为错误）

- **禁止** Controller 直接调用 Mapper
- **禁止** 领域层依赖 Spring Web 注解
- 所有对外接口统一返回 `Result<T>`，异常由全局处理器转换
- 错误消息统一放 `ErrorCode`，不写死在业务代码里
- 构造器注入（`private final`），禁止 `@Autowired` 字段注入
- 日志使用 Slf4J，禁止 `System.out.println`
- SQL 全部放 XML，禁止 `${}` 拼接

## 输出物

- Controller / Service / ServiceImpl / Mapper / XML / Entity（DTO/VO 需按需求补充）
- 数据库迁移脚本
- 分层检查报告

## 自检清单

- [ ] 依赖方向无反向引用
- [ ] 没有硬编码魔法值与中文错误消息
- [ ] XML 中没有 `${}` 拼接
- [ ] 编译通过

## 常见错误与反例

- 反例：Controller 直接调用 Mapper 或使用不带 user_id 的 findAll；正确：Service 校验当前用户并传归属条件，Mapper XML 使用参数绑定。
- 反例：直接上线生成骨架；正确：核验 DTO/VO、表迁移、事务、鉴权及 ErrorCode，再编译和测试。
