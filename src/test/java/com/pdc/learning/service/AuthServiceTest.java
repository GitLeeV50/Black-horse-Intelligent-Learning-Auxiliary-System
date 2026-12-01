package com.pdc.learning.service;

import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.model.Department;
import com.pdc.learning.model.Employee;
import com.pdc.learning.model.enums.EmployeeStatus;
import com.pdc.learning.model.enums.Role;
import com.pdc.learning.support.DerbyTestSupport;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * {@link AuthService} 单元测试（Normal / Invalid）。
 */
public class AuthServiceTest {

    private DerbyTestSupport db;
    private Session session;
    private AuthService authService;

    @Before
    public void setUp() {
        db = DerbyTestSupport.createInitialized();
        session = new Session();
        authService = new AuthService(db.employeeDao(), db.passwordHasher(), session);
    }

    @After
    public void tearDown() {
        db.close();
    }

    /**
     * Normal / Invalid：启用账号凭正确密码可登录并建立会话；禁用账号即使密码正确也拒绝登录。
     */
    @Test
    public void logsInWithValidCredentialsAndRejectsDisabledUser() {
        Department dept = db.createDepartment("计算机学院");
        db.createEmployee("t01", "Teach@123", dept.getId(), Role.TEACHER);
        Employee disabled = db.createEmployee("t02", "Teach@123", dept.getId(), Role.TEACHER);
        disabled.changeStatus(EmployeeStatus.DISABLED);
        db.employeeDao().save(disabled);

        Employee loggedIn = authService.login("T01", "Teach@123");
        assertEquals("t01", loggedIn.getUsername());
        assertTrue(session.isTeacher());
        assertEquals(Long.valueOf(loggedIn.getId()), session.teacherId());

        authService.logout();
        assertFalse(session.currentUser().isPresent());

        try {
            authService.login("t02", "Teach@123");
            fail("应当拒绝已禁用账号登录");
        } catch (BusinessException ex) {
            assertTrue(ex.getMessage().contains("禁用"));
            assertFalse(session.currentUser().isPresent());
        }
    }
}
