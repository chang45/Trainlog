# TrainLog 项目编码规范（AGENTS.md 模板）

> 本文件是 AI 助手与开发者的共同约定。修改代码前请先阅读。

## 依赖注入

- 统一使用构造器注入，字段声明为 `private final`。
- 禁止 `@Autowired` 字段注入。

## 包结构

```
controller/    XxxController
service/       XxxService（接口）
service/impl/  XxxServiceImpl（实现）
mapper/        XxxMapper（接口），SQL 放 resources/mapper/XxxMapper.xml
entity/        Xxx
dto/           XxxDTO
vo/            XxxVO
config/        XxxConfig
enums/         ErrorCode / 业务枚举
constant/      常量
exception/     BizException + GlobalExceptionHandler
utils/         工具类
```

## 命名

| 类型 | 规范 |
| --- | --- |
| 控制器 | `XxxController` |
| 服务接口/实现 | `XxxService` / `XxxServiceImpl` |
| 数据访问 | `XxxMapper` |
| 入参/出参 | `XxxDTO` / `XxxVO` |
| 常量/枚举 | `XxxConstant` / `Xxx` |

## MyBatis

- 所有 SQL 放 XML，Mapper 接口只保留方法签名。
- 禁止 `${}`，一律 `#{}`。
- 动态条件用 `<if>` / `<set>`，更新避免 null 覆盖。
- 多参数用 `@Param`。

## 异常与错误码

- 业务异常统一抛 `BizException(ErrorCode.XXX)`。
- 错误消息统一放 `ErrorCode`，禁止硬编码中文提示。

## 常量

- 魔法值抽到 `constant/` 或 `enums/`。

## 日志

- 敏感信息（密码、token、secret、验证码）禁止打印明文。
- 操作日志由 `aspect/OperationLogAspect` 统一记录。

## 其他

- 注释用中文。
- 对外接口统一返回 `Result<T>`。
- 编译使用 JDK 17。
