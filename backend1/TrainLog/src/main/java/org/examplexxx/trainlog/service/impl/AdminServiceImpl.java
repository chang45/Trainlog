package org.examplexxx.trainlog.service.impl;

import lombok.RequiredArgsConstructor;
import org.examplexxx.trainlog.constant.UserRoleConstant;
import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.dto.AdminPasswordResetDTO;
import org.examplexxx.trainlog.entity.SysUser;
import org.examplexxx.trainlog.enums.ErrorCode;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mapper.AuthMapper;
import org.examplexxx.trainlog.mapper.CoachMapper;
import org.examplexxx.trainlog.utils.PasswordUtil;
import org.examplexxx.trainlog.websocket.PasswordResetEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.examplexxx.trainlog.service.AdminService;
import org.examplexxx.trainlog.vo.UserVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 管理员管理用户、角色和登录凭据。
 */
@Service
@RequiredArgsConstructor
public class AdminServiceImpl implements AdminService {

    private final AuthMapper authMapper;
    private final CoachMapper coachMapper;

    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher events;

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

    /** {@inheritDoc} */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resetPassword(Long id, AdminPasswordResetDTO dto) {
        requireAdmin();
        if (BaseContext.getPasswordVersion() == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        if (id != null && id.equals(BaseContext.getCurrentId())) {
            throw new BizException(ErrorCode.ADMIN_PASSWORD_RESET_FORBIDDEN);
        }
        String next = dto == null ? null : dto.getNewPassword();
        PasswordUtil.validateNewPassword(next);
        // 在加锁前计算哈希，避免占用管理员和目标账号两行的锁。
        String hash = passwordEncoder.encode(next);
        SysUser target = lockTarget(id);
        if (!UserRoleConstant.USER.equals(target.getRole()) && !UserRoleConstant.COACH.equals(target.getRole())) {
            throw new BizException(ErrorCode.ADMIN_PASSWORD_RESET_FORBIDDEN);
        }
        if (!Integer.valueOf(1).equals(target.getEnabled())) throw new BizException(ErrorCode.ACCOUNT_DISABLED);
        int version = target.getPasswordVersion();
        if (authMapper.changePassword(id, version, hash) != 1) {
            throw new BizException(ErrorCode.CONCURRENT_OPERATION);
        }
        events.publishEvent(new PasswordResetEvent(id, version + 1));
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
        Integer version = BaseContext.getPasswordVersion();
        if (version != null && actor.getPasswordVersion() != version) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        if (target == null) throw new BizException(ErrorCode.RESOURCE_NOT_FOUND);
        return target;
    }

    private void requireAdmin() {
        if (!UserRoleConstant.ADMIN.equalsIgnoreCase(BaseContext.getRole())) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
    }
}
