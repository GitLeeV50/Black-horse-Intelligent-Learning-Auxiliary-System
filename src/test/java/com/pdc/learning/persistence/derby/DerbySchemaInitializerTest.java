package com.pdc.learning.persistence.derby;

import com.pdc.learning.model.Department;
import com.pdc.learning.support.DerbyTestSupport;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * {@link DerbySchemaInitializer} 与 {@link DerbySeedImporter} 幂等性测试（Boundary）。
 */
public class DerbySchemaInitializerTest {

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
     * Boundary：连续执行两次幂等建表与内置种子初始化，不抛异常、数据行不翻倍且自增主键可正常续增。
     */
    @Test
    public void initializesSchemaIdempotentlyOnRepeatedStartup() {
        db.seedImporter().initializeAndSeed(null);
        db.seedImporter().initializeAndSeed(null);

        assertEquals(3, db.departmentDao().count());
        assertEquals(5, db.employeeDao().count());
        assertEquals(5, db.courseDao().count());
        assertEquals(3, db.classDao().count());
        assertEquals(8, db.classCourseDao().count());
        assertEquals(21, db.studentDao().count());
        assertEquals(61, db.scoreDao().count());

        Department created = db.departmentDao().save(new Department("软件工程系", "幂等后新增部门"));
        assertTrue(created.getId() > 3);
        assertEquals(4, db.departmentDao().count());
    }
}
