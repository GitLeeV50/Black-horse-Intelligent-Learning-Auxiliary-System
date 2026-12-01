package com.pdc.learning.service;

import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.model.ClassCourse;
import com.pdc.learning.model.Course;
import com.pdc.learning.model.Department;
import com.pdc.learning.model.Employee;
import com.pdc.learning.model.SchoolClass;
import com.pdc.learning.model.Score;
import com.pdc.learning.model.Student;
import com.pdc.learning.model.enums.ClassStatus;
import com.pdc.learning.model.enums.Role;
import com.pdc.learning.support.DerbyTestSupport;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * {@link ScoreService} 单元测试（Boundary / Invalid）。
 */
public class ScoreServiceTest {

    private DerbyTestSupport db;
    private Session session;
    private ScoreService scoreService;
    private Employee teacher1;
    private Employee teacher2;
    private ClassCourse cc1;
    private ClassCourse cc2;
    private Student student1;
    private Student student2;

    @Before
    public void setUp() {
        db = DerbyTestSupport.createInitialized();
        session = new Session();
        Department dept = db.createDepartment("计算机学院");
        teacher1 = db.createEmployee("t01", "Teach@123", dept.getId(), Role.TEACHER);
        teacher2 = db.createEmployee("t02", "Teach@123", dept.getId(), Role.TEACHER);

        Course c1 = db.createCourse("C001", "高等数学");
        Course c2 = db.createCourse("C002", "程序设计");
        SchoolClass schoolClass = db.createClass("CLS-01", "计科一班", teacher1.getId(), 30, ClassStatus.ACTIVE);

        cc1 = db.createClassCourse(schoolClass.getId(), c1.getId(), teacher1.getId());
        cc2 = db.createClassCourse(schoolClass.getId(), c2.getId(), teacher2.getId());
        student1 = db.createStudent("2026001", "陈晨", schoolClass.getId());
        student2 = db.createStudent("2026002", "李雷", schoolClass.getId());

        scoreService = new ScoreService(
                db.scoreDao(), db.studentDao(), db.classCourseDao(), db.classDao(), session);
    }

    @After
    public void tearDown() {
        db.close();
    }

    /**
     * Boundary / Invalid：边界分值 0.0 与 100.0 允许录入；-0.1、100.1 与 NaN 拒绝录入。
     */
    @Test
    public void acceptsBoundaryScoresZeroAndHundredAndRejectsOutOfRange() {
        session.login(teacher1);

        Score zero = scoreService.record(student1.getId(), cc1.getId(), 0.0);
        Score hundred = scoreService.record(student2.getId(), cc1.getId(), 100.0);
        assertEquals(0.0, zero.getScore(), 0.001);
        assertEquals(100.0, hundred.getScore(), 0.001);

        double[] invalidValues = {-0.1, 100.1, Double.NaN};
        for (double bad : invalidValues) {
            try {
                scoreService.record(student1.getId(), cc1.getId(), bad);
                fail("非法分数应当被拒绝：" + bad);
            } catch (BusinessException ex) {
                assertTrue(ex.getMessage().contains("0–100"));
            }
        }
    }

    /**
     * Invalid：教师尝试录入或查询非本人任课教学任务的成绩时被权限拦截。
     */
    @Test
    public void forbidsTeacherEditingUnassignedClassCourseScore() {
        session.login(teacher1);

        try {
            scoreService.record(student1.getId(), cc2.getId(), 85.0);
            fail("教师不应能操作他人任课教学任务的成绩");
        } catch (BusinessException ex) {
            assertTrue(ex.getMessage().contains("无权"));
        }
    }
}
