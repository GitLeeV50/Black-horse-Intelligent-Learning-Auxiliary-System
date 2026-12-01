package com.pdc.learning.persistence.derby;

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
import java.util.List;

import static org.junit.Assert.assertEquals;

/**
 * {@link JdbcScoreDao} 单元测试（Normal）。
 */
public class JdbcScoreDaoTest {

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
     * Normal：更新已有成绩记录后，更新分值与时间戳且不产生重复行。
     */
    @Test
    public void updatesExistingScoreWithoutDuplicatingRow() {
        Department dept = db.createDepartment("计算机学院");
        Employee teacher = db.createEmployee("t01", "Teach@123", dept.getId(), Role.TEACHER);
        Course course = db.createCourse("C101", "Java 程序设计");
        SchoolClass schoolClass = db.createClass("CLS-01", "计科一班", teacher.getId(), 30, ClassStatus.ACTIVE);
        ClassCourse classCourse = db.createClassCourse(schoolClass.getId(), course.getId(), teacher.getId());
        Student student = db.createStudent("2026001", "陈晨", schoolClass.getId());

        LocalDateTime t1 = LocalDateTime.of(2026, 10, 1, 9, 0);
        Score saved = db.scoreDao().save(new Score(student.getId(), classCourse.getId(), 72.5, t1));

        LocalDateTime t2 = LocalDateTime.of(2026, 10, 15, 14, 30);
        saved.updateScore(89.0, t2);
        db.scoreDao().save(saved);

        List<Score> byStudent = db.scoreDao().findByStudentId(student.getId());
        assertEquals(1, byStudent.size());
        assertEquals(89.0, byStudent.get(0).getScore(), 0.001);
        assertEquals(t2, byStudent.get(0).getUpdatedAt());
    }
}
