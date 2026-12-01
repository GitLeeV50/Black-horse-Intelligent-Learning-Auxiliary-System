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

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * {@link Session} 权限边界回归测试（Invalid）。
 */
public class SessionAndAccessTest {

    private DerbyTestSupport db;
    private Session session;
    private AuthService authService;
    private EmployeeService employeeService;

    @Before
    public void setUp() {
        db = DerbyTestSupport.createInitialized();
        session = new Session();
        authService = new AuthService(db.employeeDao(), db.passwordHasher(), session);
        employeeService = new EmployeeService(
                db.employeeDao(), db.departmentDao(), db.classDao(),
                db.classCourseDao(), db.passwordHasher(), session);
    }

    @After
    public void tearDown() {
        db.close();
    }

    /**
     * Invalid（缺陷回归 9de55d6）：管理员在存在第二名管理员时禁用自己，当前会话必须立即失去管理权限。
     */
    @Test
    public void revokesPermissionImmediatelyWhenCurrentAdminDisabled() {
        Department dept = db.createDepartment("教务部");
        Employee admin1 = db.createEmployee("admin1", "Admin@123", dept.getId(), Role.ADMIN);
        db.createEmployee("admin2", "Admin@123", dept.getId(), Role.ADMIN);

        authService.login("admin1", "Admin@123");
        assertTrue(session.isAdmin());

        employeeService.changeStatus(admin1.getId(), EmployeeStatus.DISABLED);

        assertFalse(session.isAdmin());
        try {
            session.requireAdmin();
            fail("账号被禁用后当前会话应立即丧失管理权限");
        } catch (BusinessException ex) {
            assertTrue(ex.getMessage().contains("禁用"));
        }
    }
}
