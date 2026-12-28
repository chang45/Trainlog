# {Name} 业务模块模板

本目录提供模块生成模板（占位符：`{pkg}` 包名、`{Name}` 大驼峰类名、`{lower}` 首字母小写）。

实际执行 `scripts/gen_module.py` 时会按同样结构生成以下文件：

| 模板 | 生成文件 |
| --- | --- |
| `Controller.java.tpl` | `controller/{Name}Controller.java` |
| `Service.java.tpl` | `service/{Name}Service.java` |
| `ServiceImpl.java.tpl` | `service/impl/{Name}ServiceImpl.java` |
| `Mapper.java.tpl` | `mapper/{Name}Mapper.java` |
| `Mapper.xml.tpl` | `resources/mapper/{Name}Mapper.xml` |
| `Entity.java.tpl` | `entity/{Name}.java` |

模板遵守本项目强制约束：

- Controller 只依赖 Service；
- Service 接口 + 实现分离；
- SQL 全部放在 XML；
- 构造器注入（`private final`）。
