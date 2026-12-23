package org.examplexxx.trainlog.service;

import org.examplexxx.trainlog.vo.UserVO;

import java.util.List;

/**
 * 管理员功能：用户管理。
 */
public interface AdminService {

    List<UserVO> listUsers(String keyword);

    void setEnabled(Long id, Boolean enabled);
    void setCoachRole(Long id, Boolean coach);
    void grantAdminRole(Long id);
}
