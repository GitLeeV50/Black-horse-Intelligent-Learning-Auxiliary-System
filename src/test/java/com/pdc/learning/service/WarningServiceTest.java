package com.pdc.learning.service;

import com.pdc.learning.dto.WarningLevel;
import com.pdc.learning.dto.WarningResult;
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

import java.time.LocalDateTime;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * {@link WarningService} 单元测试（Boundary）。
 */
public class WarningServiceTest {

    private DerbyTestSupport db;
    private WarningService warningService;
    private SchoolClass schoolClass;
    private ClassCourse cc1;
    private ClassCourse cc2;
    private ClassCourse cc3;
    private ClassCourse cc4;

    @Before
    public void setUp() {
        db = DerbyTestSupport.createInitialized();
        Session session = new Session();
        Department dept = db.createDepartment("教务部");
        Employee admin = db.createEmployee("admin", "Admin@123", dept.getId(), Role.ADMIN);
        session.login(admin);

        schoolClass = db.createClass("CLS-01", "计科一班", null, 30, ClassStatus.ACTIVE);
        Course c1 = db.createCourse("C001", "高数");
        Course c2 = db.createCourse("C002", "Java");
        Course c3 = db.createCourse("C003", "数据结构");
        Course c4 = db.createCourse("C004", "英语");

        cc1 = db.createClassCourse(schoolClass.getId(), c1.getId(), null);
        cc2 = db.createClassCourse(schoolClass.getId(), c2.getId(), null);
        cc3 = db.createClassCourse(schoolClass.getId(), c3.getId(), null);
        cc4 = db.createClassCourse(schoolClass.getId(), c4.getId(), null);

        StatisticsService statisticsService = new StatisticsService(
                db.studentDao(), db.classDao(), db.classCourseDao(),
                db.scoreDao(), db.courseDao(), db.employeeDao(), session);
        warningService = new WarningService(
                statisticsService, session, db.studentDao(), db.classDao(), db.classCourseDao());
    }

    @After
    public void tearDown() {
        db.close();
    }

    /**
     * Boundary：
     * - 均分 59.9 且无挂科时触发 R4(<60) + R6(<65)，取 MODERATE；
     * - 均分 60.0 且无挂科时仅触发 R6(<65)，降为 MILD；
     * - 3 门不及格且均分 < 50 时同时命中 R1/R2/R4/R6，取最高 SEVERE。
     */
    @Test
    public void evaluatesBoundaryAverageAndMultipleRulesToHighestLevel() {
        LocalDateTime now = LocalDateTime.of(2026, 10, 15, 10, 0);

        // 学生 A：单科 59.9 -> 1 门不及格(R5) + <60(R4) + <65(R6) -> MODERATE
        // 改用 2 门：60.0 与 59.8 -> 无严格均分界线？直接用两门 60.0 与 59.8 平均 59.9 且 1 门挂科不行，
        // 为精确验证 59.9 vs 60.0，均分 59.9 且仅 1 门挂科 vs 两门均 >= 60 时不可能，
        // 但 60.0 刚好由 60.0 组成（0 门不及格，均分 60.0 -> MILD）；若对比 59.9 也可同时验证 R4 与 R6！
        Student borderBelow60 = db.createStudent("2026001", "边界下", schoolClass.getId());
        db.scoreDao().save(new Score(borderBelow60.getId(), cc1.getId(), 59.9, now));
        WarningResult belowResult = warningService.evaluateStudent(borderBelow60.getId());
        assertEquals(WarningLevel.MODERATE, belowResult.level());
        assertTrue(belowResult.hitRules().stream().anyMatch(h -> h.startsWith("R4")));
        assertTrue(belowResult.hitRules().stream().anyMatch(h -> h.startsWith("R6")));

        Student borderExact60 = db.createStudent("2026002", "边界六十", schoolClass.getId());
        db.scoreDao().save(new Score(borderExact60.getId(), cc1.getId(), 60.0, now));
        WarningResult exact60Result = warningService.evaluateStudent(borderExact60.getId());
        assertEquals(WarningLevel.MILD, exact60Result.level());
        assertTrue(exact60Result.hitRules().stream().noneMatch(h -> h.startsWith("R4")));
        assertTrue(exact60Result.hitRules().stream().anyMatch(h -> h.startsWith("R6")));

        // 学生 C：3 门不及格（40/45/50）且 1 门及格（61），均分 49.0 < 50 -> 命中 R1/R2/R4/R6，取最高 SEVERE
        Student severeStudent = db.createStudent("2026003", "高危生", schoolClass.getId());
        db.scoreDao().save(new Score(severeStudent.getId(), cc1.getId(), 40.0, now));
        db.scoreDao().save(new Score(severeStudent.getId(), cc2.getId(), 45.0, now));
        db.scoreDao().save(new Score(severeStudent.getId(), cc3.getId(), 50.0, now));
        db.scoreDao().save(new Score(severeStudent.getId(), cc4.getId(), 61.0, now));

        WarningResult severeResult = warningService.evaluateStudent(severeStudent.getId());
        assertEquals(WarningLevel.SEVERE, severeResult.level());
        assertEquals(Integer.valueOf(3), severeResult.failedCount());
        assertTrue(severeResult.hitRules().stream().anyMatch(h -> h.startsWith("R1")));
        assertTrue(severeResult.hitRules().stream().anyMatch(h -> h.startsWith("R2")));
        assertTrue(severeResult.hitRules().stream().anyMatch(h -> h.startsWith("R4")));
        assertTrue(severeResult.hitRules().stream().anyMatch(h -> h.startsWith("R6")));
    }
}
