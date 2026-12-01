package com.pdc.learning.support;

import com.pdc.learning.model.ClassCourse;
import com.pdc.learning.model.Course;
import com.pdc.learning.model.Department;
import com.pdc.learning.model.Employee;
import com.pdc.learning.model.SchoolClass;
import com.pdc.learning.model.Student;
import com.pdc.learning.model.enums.ClassStatus;
import com.pdc.learning.model.enums.Gender;
import com.pdc.learning.model.enums.Role;
import com.pdc.learning.persistence.TransactionRunner;
import com.pdc.learning.persistence.derby.DerbyDatabaseManager;
import com.pdc.learning.persistence.derby.DerbySchemaInitializer;
import com.pdc.learning.persistence.derby.DerbySeedImporter;
import com.pdc.learning.persistence.derby.DerbyTransactionRunner;
import com.pdc.learning.persistence.derby.JdbcClassCourseDao;
import com.pdc.learning.persistence.derby.JdbcCourseDao;
import com.pdc.learning.persistence.derby.JdbcDepartmentDao;
import com.pdc.learning.persistence.derby.JdbcEmployeeDao;
import com.pdc.learning.persistence.derby.JdbcSchoolClassDao;
import com.pdc.learning.persistence.derby.JdbcScoreDao;
import com.pdc.learning.persistence.derby.JdbcStudentDao;
import com.pdc.learning.util.PasswordHasher;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * JUnit 4 内存 Derby 测试夹具：每个测试使用独立 {@code jdbc:derby:memory:pdc_test_<seq>_<uuid>} 实例，
 * 不读取也不污染工作区 {@code data/} 或运行期 {@code db/}。
 */
public final class DerbyTestSupport implements AutoCloseable {

    private static final AtomicInteger SEQUENCE = new AtomicInteger(1);

    private final DerbyDatabaseManager dbManager;
    private final TransactionRunner transactionRunner;
    private final DerbySchemaInitializer schemaInitializer;
    private final JdbcDepartmentDao departmentDao;
    private final JdbcEmployeeDao employeeDao;
    private final JdbcCourseDao courseDao;
    private final JdbcSchoolClassDao classDao;
    private final JdbcClassCourseDao classCourseDao;
    private final JdbcStudentDao studentDao;
    private final JdbcScoreDao scoreDao;
    private final PasswordHasher passwordHasher;
    private final DerbySeedImporter seedImporter;

    private DerbyTestSupport(String dbName) {
        this.dbManager = DerbyDatabaseManager.forInMemory(dbName);
        this.transactionRunner = new DerbyTransactionRunner(dbManager);
        this.schemaInitializer = new DerbySchemaInitializer(dbManager);
        this.departmentDao = new JdbcDepartmentDao(dbManager);
        this.employeeDao = new JdbcEmployeeDao(dbManager);
        this.courseDao = new JdbcCourseDao(dbManager);
        this.classDao = new JdbcSchoolClassDao(dbManager);
        this.classCourseDao = new JdbcClassCourseDao(dbManager);
        this.studentDao = new JdbcStudentDao(dbManager);
        this.scoreDao = new JdbcScoreDao(dbManager);
        this.passwordHasher = new PasswordHasher();
        this.seedImporter = new DerbySeedImporter(
                dbManager, schemaInitializer,
                departmentDao, employeeDao, courseDao, classDao,
                classCourseDao, studentDao, scoreDao, passwordHasher);
    }

    public static DerbyTestSupport createInitialized() {
        String dbName = "pdc_test_" + SEQUENCE.getAndIncrement() + "_"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        DerbyTestSupport support = new DerbyTestSupport(dbName);
        support.schemaInitializer.initialize();
        return support;
    }

    public DerbyDatabaseManager dbManager() {
        return dbManager;
    }

    public TransactionRunner transactionRunner() {
        return transactionRunner;
    }

    public DerbySchemaInitializer schemaInitializer() {
        return schemaInitializer;
    }

    public JdbcDepartmentDao departmentDao() {
        return departmentDao;
    }

    public JdbcEmployeeDao employeeDao() {
        return employeeDao;
    }

    public JdbcCourseDao courseDao() {
        return courseDao;
    }

    public JdbcSchoolClassDao classDao() {
        return classDao;
    }

    public JdbcClassCourseDao classCourseDao() {
        return classCourseDao;
    }

    public JdbcStudentDao studentDao() {
        return studentDao;
    }

    public JdbcScoreDao scoreDao() {
        return scoreDao;
    }

    public PasswordHasher passwordHasher() {
        return passwordHasher;
    }

    public DerbySeedImporter seedImporter() {
        return seedImporter;
    }

    public Department createDepartment(String name) {
        return departmentDao.save(new Department(name, name + "说明"));
    }

    public Employee createEmployee(String username, String rawPassword, long deptId, Role role) {
        Employee employee = new Employee(username, username, Gender.UNKNOWN, null, null,
                deptId, role, LocalDate.of(2025, 1, 1));
        String salt = passwordHasher.generateSalt();
        employee.updatePassword(salt, passwordHasher.hash(rawPassword, salt));
        return employeeDao.save(employee);
    }

    public Course createCourse(String code, String name) {
        return courseDao.save(new Course(code, name, null));
    }

    public SchoolClass createClass(String code, String name, Long headTeacherId, int capacity, ClassStatus status) {
        return classDao.save(new SchoolClass(
                code, name, headTeacherId,
                LocalDate.of(2026, 9, 1), LocalDate.of(2027, 1, 15),
                capacity, status));
    }

    public ClassCourse createClassCourse(long classId, long courseId, Long teacherId) {
        return classCourseDao.save(new ClassCourse(
                classId, courseId, teacherId, LocalDateTime.of(2026, 9, 1, 8, 0)));
    }

    public Student createStudent(String studentNo, String name, long classId) {
        return studentDao.save(new Student(
                studentNo, name, Gender.FEMALE, "13900000001",
                classId, LocalDate.of(2026, 9, 1)));
    }

    @Override
    public void close() {
        dbManager.shutdown();
    }
}
