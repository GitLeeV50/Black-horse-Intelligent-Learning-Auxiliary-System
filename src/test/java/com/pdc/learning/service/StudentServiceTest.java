package com.pdc.learning.service;

import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.exception.DataAccessException;
import com.pdc.learning.model.ClassCourse;
import com.pdc.learning.model.Course;
import com.pdc.learning.model.Department;
import com.pdc.learning.model.Employee;
import com.pdc.learning.model.SchoolClass;
import com.pdc.learning.model.Score;
import com.pdc.learning.model.Student;
import com.pdc.learning.model.enums.ClassStatus;
import com.pdc.learning.model.enums.Role;
import com.pdc.learning.persistence.StudentRepository;
import com.pdc.learning.support.DerbyTestSupport;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * {@link StudentService} 单元测试（Boundary / Normal）。
 */
public class StudentServiceTest {

    private DerbyTestSupport db;
    private Session session;
    private StudentService studentService;

    @Before
    public void setUp() {
        db = DerbyTestSupport.createInitialized();
        session = new Session();
        Department dept = db.createDepartment("教务部");
        Employee admin = db.createEmployee("admin", "Admin@123", dept.getId(), Role.ADMIN);
        session.login(admin);

        studentService = new StudentService(
                db.studentDao(), db.classDao(), db.classCourseDao(),
                db.scoreDao(), db.transactionRunner(), session);
    }

    @After
    public void tearDown() {
        db.close();
    }

    /**
     * Boundary：目标班级人数达到上限时拒绝转班；腾出或扩容名额后转班成功且保留历史成绩。
     */
    @Test
    public void rejectsTransferWhenTargetClassAtFullCapacity() {
        Course course = db.createCourse("C101", "Java");
        SchoolClass classA = db.createClass("CLS-A", "A班", null, 10, ClassStatus.ACTIVE);
        SchoolClass classB = db.createClass("CLS-B", "B班", null, 1, ClassStatus.ACTIVE);
        ClassCourse ccA = db.createClassCourse(classA.getId(), course.getId(), null);

        Student alice = db.createStudent("2026001", "Alice", classA.getId());
        Student bob = db.createStudent("2026002", "Bob", classB.getId());
        db.scoreDao().save(new Score(alice.getId(), ccA.getId(), 91.0, LocalDateTime.of(2026, 10, 1, 10, 0)));

        try {
            studentService.transfer(alice.getId(), classB.getId());
            fail("目标班级已满时应拒绝转班");
        } catch (BusinessException ex) {
            assertTrue(ex.getMessage().contains("已满"));
        }

        // Bob 转往 A 班使 B 班空出名额，随后 Alice 转入 B 班
        studentService.transfer(bob.getId(), classA.getId());
        studentService.transfer(alice.getId(), classB.getId());

        Student transferred = db.studentDao().findById(alice.getId()).orElseThrow();
        assertEquals(classB.getId(), transferred.getClassId());
        assertEquals(1, db.scoreDao().findByStudentId(alice.getId()).size());
    }

    /**
     * Normal / Boundary：
     * 1) 正常删除非结业班学生时，连同其成绩在事务内一并清除；
     * 2) 事务中删除学生失败时，已执行的成绩删除操作回滚恢复，证明删除具有原子性。
     */
    @Test
    public void deletesStudentAndScoresAtomically() {
        Course course = db.createCourse("C101", "Java");
        SchoolClass schoolClass = db.createClass("CLS-A", "A班", null, 20, ClassStatus.ACTIVE);
        ClassCourse cc = db.createClassCourse(schoolClass.getId(), course.getId(), null);

        Student s1 = db.createStudent("2026001", "正常删除生", schoolClass.getId());
        Student s2 = db.createStudent("2026002", "回滚验证生", schoolClass.getId());
        db.scoreDao().save(new Score(s1.getId(), cc.getId(), 88.0, LocalDateTime.of(2026, 10, 1, 9, 0)));
        db.scoreDao().save(new Score(s2.getId(), cc.getId(), 76.0, LocalDateTime.of(2026, 10, 1, 9, 0)));

        // 1) 正常级联删除
        studentService.delete(s1.getId());
        assertFalse(db.studentDao().findById(s1.getId()).isPresent());
        assertEquals(0, db.scoreDao().findByStudentId(s1.getId()).size());

        // 2) 注入失败模拟删除学生行抛错，验证前置 deleteByStudentId 回滚
        StudentRepository failingStudentRepo = new FailingDeleteStudentRepository(db.studentDao());
        StudentService atomicFailureService = new StudentService(
                failingStudentRepo, db.classDao(), db.classCourseDao(),
                db.scoreDao(), db.transactionRunner(), session);

        try {
            atomicFailureService.delete(s2.getId());
            fail("应当抛出模拟数据库异常");
        } catch (DataAccessException expected) {
            assertTrue(expected.getMessage().contains("simulated"));
        }

        assertTrue("学生记录应仍在", db.studentDao().findById(s2.getId()).isPresent());
        assertEquals("事务回滚后成绩必须完整恢复", 1, db.scoreDao().findByStudentId(s2.getId()).size());
    }

    private static final class FailingDeleteStudentRepository implements StudentRepository {

        private final StudentRepository delegate;

        private FailingDeleteStudentRepository(StudentRepository delegate) {
            this.delegate = delegate;
        }

        @Override
        public List<Student> findAll() {
            return delegate.findAll();
        }

        @Override
        public Optional<Student> findById(long id) {
            return delegate.findById(id);
        }

        @Override
        public Student save(Student entity) {
            return delegate.save(entity);
        }

        @Override
        public void delete(long id) {
            throw new DataAccessException("simulated student delete failure");
        }

        @Override
        public void saveAll() {
            delegate.saveAll();
        }

        @Override
        public List<Student> findAll(Predicate<Student> filter) {
            return delegate.findAll(filter);
        }

        @Override
        public Optional<Student> findFirst(Predicate<Student> filter) {
            return delegate.findFirst(filter);
        }
    }
}
