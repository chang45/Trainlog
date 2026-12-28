package {pkg}.controller;

import {pkg}.entity.{Name};
import {pkg}.result.Result;
import {pkg}.service.{Name}Service;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * {Name} 接口。{Name} 业务模块的接入层，只调用 Service，不直接访问 Mapper。
 */
@RestController
@RequestMapping("/api/{lower}")
public class {Name}Controller {

    private final {Name}Service {lower}Service;

    public {Name}Controller({Name}Service {lower}Service) {
        this.{lower}Service = {lower}Service;
    }

    /** 列表查询 */
    @GetMapping
    public Result<List<{Name}>> list() {
        return Result.success({lower}Service.list());
    }
}
