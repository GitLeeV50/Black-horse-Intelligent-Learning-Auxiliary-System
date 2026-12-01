package com.pdc.learning.persistence.derby;

import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.model.Department;
import com.pdc.learning.support.DerbyTestSupport;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * {@link JdbcDepartmentDao} 单元测试（Invalid）。
 */
public class JdbcDepartmentDaoTest {

    private DerbyTestSupport db;

    @Before
    public void setUp() {
        db = DerbyTestSupport.createInitialized();
    }

    @After
    public void tearDown() {
        db.close();
    }

    /**
     * Invalid：重复插入同名部门时触发唯一约束并被翻译为 BusinessException（SQLState 23505）。
     */
    @Test
    public void rejectsDuplicateDepartmentName() {
        db.departmentDao().save(new Department("计算机学院", "原始描述"));
        try {
            db.departmentDao().save(new Department("计算机学院", "重复名称"));
            fail("应当因唯一约束拒绝重复部门名称");
        } catch (BusinessException ex) {
            assertTrue(ex.getMessage().contains("唯一性约束") || ex.getMessage().contains("已存在"));
        }
    }
}
