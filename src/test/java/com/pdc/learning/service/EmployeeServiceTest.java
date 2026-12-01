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
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * {@link EmployeeService} 单元测试（Boundary / Invalid）。
 */
public class EmployeeServiceTest {

    private DerbyTestSupport db;
    private Session session;
    private EmployeeService employeeService;
    private Department dept;

    @Before
    public void setUp() {
        db = DerbyTestSupport.createInitialized();
        session = new Session();
        dept = db.createDepartment("教务部");
        employeeService = new EmployeeService(
                db.employeeDao(), db.departmentDao(), db.classDao(),
                db.classCourseDao(), db.passwordHasher(), session);
    }

    @After
    public void tearDown() {
        db.close();
    }

    /**
     * Boundary / Invalid：仅剩一名启用管理员时，禁止禁用、删除或降级为教师；新增第二名管理员后允许禁用。
     */
    @Test
    public void protectsLastActiveAdminFromDisableAndDelete() {
        Employee admin1 = db.createEmployee("admin1", "Admin@123", dept.getId(), Role.ADMIN);
        session.login(admin1);

        try {
            employeeService.changeStatus(admin1.getId(), EmployeeStatus.DISABLED);
            fail("仅剩一名启用管理员时不应允许禁用");
        } catch (BusinessException ex) {
            assertTrue(ex.getMessage().contains("最后一个"));
        }

        try {
            employeeService.changeRole(admin1.getId(), Role.TEACHER);
            fail("仅剩一名启用管理员时不应允许降级");
        } catch (BusinessException ex) {
            assertTrue(ex.getMessage().contains("最后一个"));
        }

        // 添加第二名管理员后，禁止删除自身仍拦截，但允许禁用其中一名
        Employee admin2 = db.createEmployee("admin2", "Admin@123", dept.getId(), Role.ADMIN);
        try {
            employeeService.delete(admin1.getId());
            fail("不能删除当前登录账号");
        } catch (BusinessException ex) {
            assertTrue(ex.getMessage().contains("当前登录"));
        }

        employeeService.changeStatus(admin2.getId(), EmployeeStatus.DISABLED);
        Employee updated = db.employeeDao().findById(admin2.getId()).orElseThrow();
        assertEquals(EmployeeStatus.DISABLED, updated.getStatus());
    }
}
