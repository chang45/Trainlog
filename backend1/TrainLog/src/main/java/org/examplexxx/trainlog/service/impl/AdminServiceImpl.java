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
    @Transactional
    public void setEnabled(Long id, Boolean enabled) {
        lockTarget(id);
        authMapper.updateEnabled(id, Boolean.TRUE.equals(enabled) ? 1 : 0);
    }

    @Override
    @Transactional
    public void setCoachRole(Long id, Boolean coach) {
        SysUser target = lockTarget(id);
        if (UserRoleConstant.ADMIN.equals(target.getRole())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        String nextRole = Boolean.TRUE.equals(coach) ? UserRoleConstant.COACH : UserRoleConstant.USER;
        if (nextRole.equals(target.getRole())) return;
        changeRole(id, nextRole);
        if (UserRoleConstant.COACH.equals(target.getRole())) clearCoachAccess(id);
    }

    @Override
    @Transactional
    public void grantAdminRole(Long id) {
        SysUser target = lockTarget(id);
        if (!Integer.valueOf(1).equals(target.getEnabled())) {
            throw new BizException(ErrorCode.ACCOUNT_DISABLED);
        }
        if (UserRoleConstant.ADMIN.equals(target.getRole())) return;
        changeRole(id, UserRoleConstant.ADMIN);
        if (UserRoleConstant.COACH.equals(target.getRole())) clearCoachAccess(id);
    }

    private void changeRole(Long id, String role) {
        if (authMapper.updateRole(id, role) == 0) throw new BizException(ErrorCode.FORBIDDEN);
    }

    private void clearCoachAccess(Long id) {
        coachMapper.endAllForCoach(id);
        coachMapper.deletePendingForCoach(id);
        coachMapper.rejectPendingForCoach(id);
    }

    /** 按用户编号顺序加锁，防止管理员并发操作互相禁用或使用失效权限。 */
    private SysUser lockTarget(Long id) {
        requireAdmin();
        Long actorId = BaseContext.getCurrentId();
        if (actorId == null) throw new BizException(ErrorCode.FORBIDDEN);
        if (id == null) throw new BizException(ErrorCode.RESOURCE_NOT_FOUND);
        if (id.equals(actorId)) throw new BizException(ErrorCode.ADMIN_SELF_OPERATION);
        SysUser first = authMapper.lockById(Math.min(actorId, id));
        SysUser second = authMapper.lockById(Math.max(actorId, id));
        SysUser actor = actorId < id ? first : second;
        SysUser target = actorId < id ? second : first;
        if (actor == null || !UserRoleConstant.ADMIN.equals(actor.getRole())
                || !Integer.valueOf(1).equals(actor.getEnabled())) throw new BizException(ErrorCode.FORBIDDEN);
        if (target == null) throw new BizException(ErrorCode.RESOURCE_NOT_FOUND);
        return target;
    }

    private void requireAdmin() {
        if (!UserRoleConstant.ADMIN.equalsIgnoreCase(BaseContext.getRole())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
    }
}
