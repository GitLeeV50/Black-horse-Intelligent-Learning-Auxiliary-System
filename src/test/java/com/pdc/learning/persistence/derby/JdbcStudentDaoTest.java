package com.pdc.learning.persistence.derby;

import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.model.SchoolClass;
import com.pdc.learning.model.Student;
import com.pdc.learning.model.enums.ClassStatus;
import com.pdc.learning.model.enums.Gender;
import com.pdc.learning.model.enums.StudentStatus;
import com.pdc.learning.support.DerbyTestSupport;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * {@link JdbcStudentDao} 单元测试（Normal / Invalid）。
 */
public class JdbcStudentDaoTest {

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
     * Normal：写入学生后正确回填自增 ID，并支持按班级查询及计数。
     */
    @Test
    public void savesAndFindsStudentByClass() {
        SchoolClass schoolClass = db.createClass("CLS-T1", "测试一班", null, 30, ClassStatus.ACTIVE);
        Student savedB = db.studentDao().save(new Student(
                "2026002", "李四", Gender.MALE, "13900000002",
                schoolClass.getId(), LocalDate.of(2026, 9, 1)));
        Student savedA = db.studentDao().save(new Student(
                "2026001", "张三", Gender.UNKNOWN, null,
                schoolClass.getId(), LocalDate.of(2026, 9, 1)));

        assertTrue(savedA.getId() > 0);
        assertTrue(savedB.getId() > savedA.getId() || savedA.getId() > savedB.getId());
        assertEquals(2, db.studentDao().countByClassId(schoolClass.getId()));

        List<Student> byClass = db.studentDao().findByClassId(schoolClass.getId());
        assertEquals(2, byClass.size());
        assertEquals("2026001", byClass.get(0).getStudentNo());
        assertEquals(Gender.UNKNOWN, byClass.get(0).getGender());
        assertEquals(StudentStatus.ACTIVE, byClass.get(0).getStatus());
        assertEquals("2026002", byClass.get(1).getStudentNo());
    }

    /**
     * Invalid：写入引用不存在 classId 的学生时触发外键约束并映射为 BusinessException（SQLState 23503）。
     */
    @Test
    public void rejectsStudentWithUnknownClassId() {
        Student orphan = new Student(
                "2026999", "孤儿学生", Gender.OTHER, null,
                99999L, LocalDate.of(2026, 9, 1));
        try {
            db.studentDao().save(orphan);
            fail("应当因外键约束拒绝保存不存在班级的学生");
        } catch (BusinessException ex) {
            assertTrue(ex.getMessage().contains("关联数据") || ex.getMessage().contains("不存在"));
        }
    }
}
