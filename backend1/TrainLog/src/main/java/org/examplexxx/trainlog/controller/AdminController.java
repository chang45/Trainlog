package org.examplexxx.trainlog.controller;

import org.examplexxx.trainlog.constant.ResponseMessageConstant;
import org.examplexxx.trainlog.result.Result;
import org.examplexxx.trainlog.service.AdminService;
import org.examplexxx.trainlog.vo.UserVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理员接口（仅 ADMIN 可访问）。
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    /** 用户列表 */
    @GetMapping("/users")
    public Result<List<UserVO>> users(@RequestParam(required = false) String keyword) {
        return Result.success(adminService.listUsers(keyword));
    }

    /** 启用/禁用用户 */
    @PutMapping("/users/{id}/enabled")
    public Result<Void> setEnabled(@PathVariable Long id, @RequestParam Boolean enabled) {
        adminService.setEnabled(id, enabled);
        return Result.success(ResponseMessageConstant.USER_STATUS_UPDATED, null);
    }
    @PutMapping("/users/{id}/coach")
    public Result<Void> setCoach(@PathVariable Long id, @RequestParam Boolean enabled) {
        adminService.setCoachRole(id, enabled);
        return Result.success(null);
    }
}
