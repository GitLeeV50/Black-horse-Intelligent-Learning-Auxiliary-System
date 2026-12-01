package com.pdc.learning.persistence.derby;

import com.pdc.learning.model.ClassCourse;
import com.pdc.learning.model.Course;
import com.pdc.learning.model.Department;
import com.pdc.learning.model.Employee;
import com.pdc.learning.model.SchoolClass;
import com.pdc.learning.model.Score;
import com.pdc.learning.model.Student;
import com.pdc.learning.persistence.DataInitializer;
import com.pdc.learning.persistence.DataLoader;
import com.pdc.learning.persistence.LoadDiagnostics;
import com.pdc.learning.persistence.csv.ClassCourseCsvCodec;
import com.pdc.learning.persistence.csv.CourseCsvCodec;
import com.pdc.learning.persistence.csv.CsvRepository;
import com.pdc.learning.persistence.csv.DepartmentCsvCodec;
import com.pdc.learning.persistence.csv.EmployeeCsvCodec;
import com.pdc.learning.persistence.csv.SchoolClassCsvCodec;
import com.pdc.learning.persistence.csv.ScoreCsvCodec;
import com.pdc.learning.persistence.csv.StudentCsvCodec;
import com.pdc.learning.util.PasswordHasher;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Derby 嵌入式数据库幂等建表与三级种子初始化器：
 * <ol>
 *   <li>优先导入已有 {@code data/*.csv} 种子（保留原始主键并同步自增列起点）；</li>
 *   <li>若目录或文件缺失，自动回退至内置演示种子；</li>
 *   <li>兜底保证至少存在一个可用管理员（{@code admin / Admin@123}）。</li>
 * </ol>
 */
public class DerbySeedImporter {

    private static final List<String> CSV_FILES = List.of(
            "departments.csv",
            "employees.csv",
            "courses.csv",
            "classes.csv",
            "class_courses.csv",
            "students.csv",
            "scores.csv");

    private final DerbyDatabaseManager dbManager;
    private final DerbySchemaInitializer schemaInitializer;
    private final JdbcDepartmentDao departmentDao;
    private final JdbcEmployeeDao employeeDao;
    private final JdbcCourseDao courseDao;
    private final JdbcSchoolClassDao classDao;
    private final JdbcClassCourseDao classCourseDao;
    private final JdbcStudentDao studentDao;
    private final JdbcScoreDao scoreDao;
    private final PasswordHasher passwordHasher;

    public DerbySeedImporter(DerbyDatabaseManager dbManager,
                             DerbySchemaInitializer schemaInitializer,
                             JdbcDepartmentDao departmentDao,
                             JdbcEmployeeDao employeeDao,
                             JdbcCourseDao courseDao,
                             JdbcSchoolClassDao classDao,
                             JdbcClassCourseDao classCourseDao,
                             JdbcStudentDao studentDao,
                             JdbcScoreDao scoreDao,
                             PasswordHasher passwordHasher) {
        this.dbManager = Objects.requireNonNull(dbManager, "dbManager");
        this.schemaInitializer = Objects.requireNonNull(schemaInitializer, "schemaInitializer");
        this.departmentDao = Objects.requireNonNull(departmentDao, "departmentDao");
        this.employeeDao = Objects.requireNonNull(employeeDao, "employeeDao");
        this.courseDao = Objects.requireNonNull(courseDao, "courseDao");
        this.classDao = Objects.requireNonNull(classDao, "classDao");
        this.classCourseDao = Objects.requireNonNull(classCourseDao, "classCourseDao");
        this.studentDao = Objects.requireNonNull(studentDao, "studentDao");
        this.scoreDao = Objects.requireNonNull(scoreDao, "scoreDao");
        this.passwordHasher = Objects.requireNonNull(passwordHasher, "passwordHasher");
    }

    /**
     * 初始化表结构并在空库时导入演示数据，整个导入过程运行在单一数据库事务内。
     *
     * @param csvDataDir 可选的 CSV 种子目录；传 {@code null} 或文件不全时自动使用内置种子
     */
    public void initializeAndSeed(Path csvDataDir) {
        schemaInitializer.initialize();
        dbManager.executeInTransaction(() -> {
            DataInitializer fallbackInitializer = new DataInitializer(
                    departmentDao, employeeDao, courseDao, classDao,
                    classCourseDao, studentDao, scoreDao, passwordHasher, null);
            if (departmentDao.count() == 0 && employeeDao.count() == 0) {
                if (!tryImportFromCsv(csvDataDir)) {
                    fallbackInitializer.seedDemoData();
                }
            }
            fallbackInitializer.ensureAdmin();
            return null;
        });
    }

    private boolean tryImportFromCsv(Path csvDataDir) {
        if (csvDataDir == null || !hasAllCsvFiles(csvDataDir)) {
            return false;
        }
        CsvRepository<Department> deptCsv = new CsvRepository<>(
                csvDataDir.resolve("departments.csv"), new DepartmentCsvCodec());
        CsvRepository<Employee> empCsv = new CsvRepository<>(
                csvDataDir.resolve("employees.csv"), new EmployeeCsvCodec());
        CsvRepository<Course> courseCsv = new CsvRepository<>(
                csvDataDir.resolve("courses.csv"), new CourseCsvCodec());
        CsvRepository<SchoolClass> classCsv = new CsvRepository<>(
                csvDataDir.resolve("classes.csv"), new SchoolClassCsvCodec());
        CsvRepository<ClassCourse> ccCsv = new CsvRepository<>(
                csvDataDir.resolve("class_courses.csv"), new ClassCourseCsvCodec());
        CsvRepository<Student> studentCsv = new CsvRepository<>(
                csvDataDir.resolve("students.csv"), new StudentCsvCodec());
        CsvRepository<Score> scoreCsv = new CsvRepository<>(
                csvDataDir.resolve("scores.csv"), new ScoreCsvCodec());

        LoadDiagnostics diagnostics = new LoadDiagnostics();
        new DataLoader(deptCsv, empCsv, courseCsv, classCsv, ccCsv, studentCsv, scoreCsv, diagnostics)
                .loadAll();

        if (deptCsv.findAll().isEmpty() || empCsv.findAll().isEmpty()) {
            return false;
        }

        deptCsv.findAll().forEach(departmentDao::insertWithExplicitId);
        empCsv.findAll().forEach(employeeDao::insertWithExplicitId);
        courseCsv.findAll().forEach(courseDao::insertWithExplicitId);
        classCsv.findAll().forEach(classDao::insertWithExplicitId);
        ccCsv.findAll().forEach(classCourseDao::insertWithExplicitId);
        studentCsv.findAll().forEach(studentDao::insertWithExplicitId);
        scoreCsv.findAll().forEach(scoreDao::insertWithExplicitId);
        schemaInitializer.restartIdentitySequences();
        return true;
    }

    private boolean hasAllCsvFiles(Path dir) {
        if (!Files.isDirectory(dir)) {
            return false;
        }
        for (String name : CSV_FILES) {
            if (!Files.isRegularFile(dir.resolve(name))) {
                return false;
            }
        }
        return true;
    }
}
