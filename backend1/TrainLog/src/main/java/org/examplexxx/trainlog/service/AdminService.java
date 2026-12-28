package org.examplexxx.trainlog.service;

import org.examplexxx.trainlog.dto.AdminPasswordResetDTO;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.vo.UserVO;

import java.util.List;

/**
 * 管理员功能：用户管理。
 */
public interface AdminService {

    List<UserVO> listUsers(String keyword);

    /**
     * 重置用户密码并使旧登录凭据失效。
     *
     * @param id 目标用户编号，不允许管理员账号
     * @param dto 管理员设置的新密码
     * @throws BizException 无权限、账号不可用、新密码不合规或并发更新失败时抛出
     */
    void resetPassword(Long id, AdminPasswordResetDTO dto);

    void setEnabled(Long id, Boolean enabled);
    void setCoachRole(Long id, Boolean coach);
    void grantAdminRole(Long id);
}
