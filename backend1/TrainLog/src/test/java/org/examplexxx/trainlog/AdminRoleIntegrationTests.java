package org.examplexxx.trainlog;

import org.examplexxx.trainlog.context.BaseContext;
import org.examplexxx.trainlog.entity.SysUser;
import org.examplexxx.trainlog.mapper.AuthMapper;
import org.examplexxx.trainlog.service.AdminService;
import org.examplexxx.trainlog.exception.BizException;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestConstructor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class AdminRoleIntegrationTests {
    private final AuthMapper users;
    private final AdminService service;

    AdminRoleIntegrationTests(AuthMapper users, AdminService service) {
        this.users = users;
        this.service = service;
    }

    private SysUser temporaryUser() {
        SysUser u = new SysUser();
        u.setUsername("admin-test-" + UUID.randomUUID().toString().substring(0, 12));
        u.setPasswordHash("test-only-disabled-login");
        u.setEnabled(1);
        u.setCreatedAt(LocalDateTime.now());
        u.setLoginCount(0);
        users.insert(u);
        return u;
    }

    @Test
    @Transactional
    void grantedUserCanManageUsersAndRolePersists() {
        SysUser admin = temporaryUser();
        SysUser target = temporaryUser();
        SysUser another = temporaryUser();
        users.updateRole(admin.getId(), "ADMIN");
        try {
            BaseContext.setCurrentId(target.getId());
            BaseContext.setRole("USER");
            assertThrows(BizException.class, () -> service.grantAdminRole(another.getId()));

            BaseContext.setCurrentId(admin.getId());
            BaseContext.setRole("ADMIN");
            service.grantAdminRole(target.getId());
            assertEquals("ADMIN", users.findById(target.getId()).getRole());
            assertEquals(1, service.listUsers(target.getUsername()).get(0).getEnabled());

            BaseContext.setCurrentId(target.getId());
            BaseContext.setRole("ADMIN");
            service.grantAdminRole(another.getId());
            assertEquals("ADMIN", users.findById(another.getId()).getRole());
            assertThrows(BizException.class, () -> service.setCoachRole(admin.getId(), true));
        } finally {
            BaseContext.clear();
        }
    }
}
