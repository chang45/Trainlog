package org.examplexxx.trainlog.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.examplexxx.trainlog.constant.ResponseMessageConstant;
import org.examplexxx.trainlog.dto.AdminPasswordResetDTO;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.result.Result;
import org.examplexxx.trainlog.service.AdminService;
import org.examplexxx.trainlog.vo.UserVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理员接口（仅 ADMIN 可访问）。
 */
@Tag(name = "管理员 · 用户管理")
@SecurityRequirement(name = "loginToken")
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    /** 用户列表 */
    @Operation(summary = "查询用户列表", description = "仅管理员可操作。按关键词筛选账号，便于核对用户身份、角色和启用状态。")
    @GetMapping("/users")
    public Result<List<UserVO>> users(
            @Parameter(description = "搜索关键词") @RequestParam(required = false) String keyword) {
        return Result.success(adminService.listUsers(keyword));
    }

    /**
     * 重置指定用户的密码，使其旧会话失效。
     *
     * @param id 已启用的训练者或教练编号
     * @param dto 管理员设置的新密码
     * @return 重置结果，不回传密码
     * @throws BizException 无权限、账号不可用或新密码不合规时抛出
     */
    @Operation(summary = "重置用户密码", description = "仅管理员可以为已启用的训练者和教练重置密码。重置后用户所有设备需重新登录。")
    @PutMapping("/users/{id}/password")
    public Result<Void> resetPassword(@Parameter(description = "目标用户编号") @PathVariable Long id,
                                      @RequestBody AdminPasswordResetDTO dto) {
        adminService.resetPassword(id, dto);
        return Result.success(ResponseMessageConstant.USER_PASSWORD_RESET, null);
    }

    /** 启用/禁用用户 */
    @Operation(summary = "启用或禁用用户", description = "仅管理员可操作。指定用户编号，enabled 为 true 表示启用，false 表示禁用。")
    @PutMapping("/users/{id}/enabled")
    public Result<Void> setEnabled(
            @Parameter(description = "用户编号") @PathVariable Long id,
            @Parameter(description = "是否启用") @RequestParam Boolean enabled) {
        adminService.setEnabled(id, enabled);
        return Result.success(ResponseMessageConstant.USER_STATUS_UPDATED, null);
    }
    @Operation(summary = "授予或撤销教练角色", description = "仅管理员可操作。指定用户编号，enabled 为 true 表示授予教练角色，false 表示撤销。")
    @PutMapping("/users/{id}/coach")
    public Result<Void> setCoach(
            @Parameter(description = "用户编号") @PathVariable Long id,
            @Parameter(description = "是否授予教练角色") @RequestParam Boolean enabled) {
        adminService.setCoachRole(id, enabled);
        return Result.success(null);
    }
    @Operation(summary = "授予管理员角色", description = "仅管理员可操作。将指定的启用账号升级为管理员，原教练资格及未完成的教练安排随之撤销。")
    @PutMapping("/users/{id}/admin")
    public Result<Void> grantAdmin(
            @Parameter(description = "用户编号") @PathVariable Long id) {
        adminService.grantAdminRole(id);
        return Result.success(null);
    }
}
