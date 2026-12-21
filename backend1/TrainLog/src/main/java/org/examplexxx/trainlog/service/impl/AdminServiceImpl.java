package org.examplexxx.trainlog.service.impl;

import org.examplexxx.trainlog.constant.UserRoleConstant;
import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.entity.SysUser;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mapper.AuthMapper;
import org.examplexxx.trainlog.mapper.CoachMapper;
import org.springframework.transaction.annotation.Transactional;
import org.examplexxx.trainlog.service.AdminService;
import org.examplexxx.trainlog.vo.UserVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 管理员功能实现：用户列表、启用/禁用。
 */
@Service
public class AdminServiceImpl implements AdminService {

    private final AuthMapper authMapper;
    private final CoachMapper coachMapper;

    public AdminServiceImpl(AuthMapper authMapper, CoachMapper coachMapper) {
        this.authMapper = authMapper;
        this.coachMapper = coachMapper;
    }

    @Override
    public List<UserVO> listUsers(String keyword) {
        requireAdmin();
        List<SysUser> users = authMapper.findAllUsers(keyword);
        List<UserVO> result = new ArrayList<>();
        if (users != null) {
            for (SysUser user : users) {
                result.add(UserVO.from(user));
            }
        }
        return result;
    }

    @Override
    public void setEnabled(Long id, Boolean enabled) {
        requireAdmin();
        if (id == null) {
            throw new BizException(ErrorCode.PARAM_MISSING, "用户 id");
        }
        if (id.equals(BaseContext.getCurrentId())) {
            // 不允许禁用自己，避免把唯一管理员锁死
            throw new BizException(ErrorCode.CANNOT_ADD_SELF);
        }
        authMapper.updateEnabled(id, Boolean.TRUE.equals(enabled) ? 1 : 0);
    }

    @Override
    @Transactional
    public void setCoachRole(Long id, Boolean coach) {
        requireAdmin();
        if (id == null || id.equals(BaseContext.getCurrentId()) || authMapper.findById(id) == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND);
        }
        if (authMapper.updateRole(id, Boolean.TRUE.equals(coach)
                ? UserRoleConstant.COACH : UserRoleConstant.USER) == 0) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        if (!Boolean.TRUE.equals(coach)) {
            coachMapper.endAllForCoach(id);
            coachMapper.deletePendingForCoach(id);
            coachMapper.rejectPendingForCoach(id);
        }
    }

    private void requireAdmin() {
        if (!UserRoleConstant.ADMIN.equalsIgnoreCase(BaseContext.getRole())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
    }
}
