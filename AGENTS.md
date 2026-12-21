# TrainLog 项目编码规范

> 本文件是 AI 助手与开发者的共同约定。修改代码前请先阅读。
> 项目：`backend1/TrainLog`（Spring Boot 4 + MyBatis + MySQL）

## 依赖注入

- **统一使用构造器注入**，字段声明为 `private final`。
- **禁止** `@Autowired` 字段注入（`grep @Autowired` 应为 0）。
- 示例：

```java
private final OperationLogMapper operationLogMapper;

public OperationLogServiceImpl(OperationLogMapper operationLogMapper) {
    this.operationLogMapper = operationLogMapper;
}
```

- 例外：`@Value` 字段注入可以保留。

## 包结构

```
controller/    XxxController
service/       XxxService（接口）
service/impl/  XxxServiceImpl（实现，包名小写）
mapper/        XxxMapper（接口），SQL 放 resources/mapper/XxxMapper.xml
entity/        Xxx（数据库实体）
dto/           XxxDTO / XxxQuery（入参）
vo/            XxxVO（出参）
config/        XxxConfig（配置类）
properties/    XxxProperties（@ConfigurationProperties）
constant/      XxxConstant（final class + static final）
enums/         Xxx / XxxEnum（枚举，如 ErrorCode、TrainingType）
exception/     BizException + GlobalExceptionHandler
aspect/        XxxAspect
interceptor/   XxxInterceptor
mq/            XxxProducer / XxxConsumer
task/          XxxTask / AdminSeeder
utils/         XxxUtil
result/        Result / PageResult
```

## 命名

| 类型 | 命名规范 |
| --- | --- |
| 控制器 | `XxxController` |
| 服务接口 | `XxxService` |
| 服务实现 | `XxxServiceImpl` |
| 数据访问 | `XxxMapper` |
| 入参 | `XxxDTO`（查询对象可用 `XxxQuery`） |
| 出参 | `XxxVO` |
| 配置类 | `XxxConfig` |
| 配置属性 | `XxxProperties` |
| 常量 | `XxxConstant` |
| 工具 | `XxxUtil` |
| 切面 | `XxxAspect` |
| 拦截器 | `XxxInterceptor` |
| 异常 | `XxxException` |

## MyBatis

- **所有 SQL 放 XML**（`resources/mapper/*.xml`），Mapper 接口只保留方法签名。
- **禁止 `${}`**（SQL 注入风险），一律用 `#{}`。
- 动态条件用 `<if>` / `<set>`；更新时避免把 null 字段覆盖成 null。
- 多参数用 `@Param` 标注。

## 异常与错误码

- 业务异常统一抛 `BizException(ErrorCode.XXX)`。
- 错误消息统一放 `enums/ErrorCode`，**禁止**在代码里硬编码中文提示。
- 全局异常处理在 `exception/GlobalExceptionHandler`。

## 常量

- 魔法值（字符串 / 数字）抽到 `constant/XxxConstant` 或 `enums/`。
- **禁止**在业务代码里写 `"PENDING"`、`"auth:login:fail:"`、`"BREAKFAST"` 等字面量。

## 日志

- 敏感信息（密码、token、secret）**禁止**打印明文。
- 接口操作日志由 `aspect/OperationLogAspect` 统一记录，只记录写操作（POST / PUT / DELETE / PATCH）。

## 其他

- 注释用中文。
- 对外接口统一返回 `Result<T>`。
- 新增接口需在 controller 包内（被操作日志切点覆盖）。
- 新增 SQL 后同步更新 `resources/mapper/*.xml`，不要写在注解里。

## 编译

- JDK 17。
- Maven 编译时确保 `JAVA_HOME` 指向 17+，否则 `instanceof` 模式匹配 / `switch` 表达式会报「需要')'」。
- 手动 javac 编译时加 `-parameters`（否则 Spring 无法按参数名注入）。
