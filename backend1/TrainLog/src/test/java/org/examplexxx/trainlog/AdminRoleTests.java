package org.examplexxx.trainlog;

import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.entity.SysUser;
import org.examplexxx.trainlog.exception.BizException;
import org.examplexxx.trainlog.mapper.AuthMapper;
import org.examplexxx.trainlog.mapper.CoachMapper;
import org.examplexxx.trainlog.service.impl.AdminServiceImpl;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminRoleTests {
    private final AuthMapper users = mock(AuthMapper.class);
    private final CoachMapper coach = mock(CoachMapper.class);
    private final AdminServiceImpl service = new AdminServiceImpl(users, coach,
            mock(PasswordEncoder.class), mock(ApplicationEventPublisher.class));

    @AfterEach
    void clearContext() { BaseContext.clear(); }

    private SysUser user(long id, String role, int enabled) {
        SysUser u = new SysUser();
        u.setId(id);
        u.setRole(role);
        u.setEnabled(enabled);
        return u;
    }

    private void actor(String role, int enabled) {
        BaseContext.setCurrentId(10L);
        BaseContext.setRole("ADMIN");
        when(users.lockById(10L)).thenReturn(user(10L, role, enabled));
    }

    @Test
    void adminPromotesUserAndDuplicateGrantIsSafe() {
        actor("ADMIN", 1);
        SysUser target = user(20L, "USER", 1);
        when(users.lockById(20L)).thenReturn(target);
        when(users.updateRole(20L, "ADMIN")).thenReturn(1);
        service.grantAdminRole(20L);
        verify(users).updateRole(20L, "ADMIN");
        target.setRole("ADMIN");
        service.grantAdminRole(20L);
        verify(users, times(1)).updateRole(20L, "ADMIN");
        verifyNoInteractions(coach);
    }

    @Test
    void promotingCoachRevokesCoachRelationshipsAndPendingTasks() {
        actor("ADMIN", 1);
        when(users.lockById(20L)).thenReturn(user(20L, "COACH", 1));
        when(users.updateRole(20L, "ADMIN")).thenReturn(1);
        service.grantAdminRole(20L);
        verify(coach).endAllForCoach(20L);
        verify(coach).deletePendingForCoach(20L);
        verify(coach).rejectPendingForCoach(20L);
    }

    @Test
    void ordinaryUserCannotGrantAdminPrivileges() {
        BaseContext.setCurrentId(10L);
        BaseContext.setRole("USER");
        assertThrows(BizException.class, () -> service.grantAdminRole(20L));
        verifyNoInteractions(users, coach);
    }

    @Test
    void staleAdminSessionCannotGrantPrivileges() {
        actor("ADMIN", 0);
        when(users.lockById(20L)).thenReturn(user(20L, "USER", 1));
        assertThrows(BizException.class, () -> service.grantAdminRole(20L));
        verify(users, never()).updateRole(anyLong(), anyString());
    }

    @Test
    void disabledUserAndSelfCannotBePromoted() {
        actor("ADMIN", 1);
        when(users.lockById(20L)).thenReturn(user(20L, "USER", 0));
        assertThrows(BizException.class, () -> service.grantAdminRole(20L));
        assertThrows(BizException.class, () -> service.grantAdminRole(10L));
        verify(users, never()).updateRole(anyLong(), anyString());
    }

    @Test
    void coachEndpointCannotDemoteAdmin() {
        actor("ADMIN", 1);
        when(users.lockById(20L)).thenReturn(user(20L, "ADMIN", 1));
        assertThrows(BizException.class, () -> service.setCoachRole(20L, true));
        verify(users, never()).updateRole(anyLong(), anyString());
    }
}
