package com.pdc.learning.app;

import com.pdc.learning.exception.DataAccessException;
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
import com.pdc.learning.persistence.derby.JdbcExceptionTranslator;
import com.pdc.learning.persistence.derby.JdbcSchoolClassDao;
import com.pdc.learning.persistence.derby.JdbcScoreDao;
import com.pdc.learning.persistence.derby.JdbcStudentDao;
import com.pdc.learning.service.AuthService;
import com.pdc.learning.service.ClassService;
import com.pdc.learning.service.CourseService;
import com.pdc.learning.service.DepartmentService;
import com.pdc.learning.service.EmployeeService;
import com.pdc.learning.service.ScoreService;
import com.pdc.learning.service.Session;
import com.pdc.learning.service.StatisticsService;
import com.pdc.learning.service.StudentService;
import com.pdc.learning.service.TeachingService;
import com.pdc.learning.service.WarningService;
import com.pdc.learning.ui.AdminMenuFactory;
import com.pdc.learning.ui.ConsoleIO;
import com.pdc.learning.ui.LoginUI;
import com.pdc.learning.ui.TablePrinter;
import com.pdc.learning.ui.TeacherMenuFactory;
import com.pdc.learning.ui.gui.LoginFrame;
import com.pdc.learning.ui.gui.MainFrame;
import com.pdc.learning.ui.gui.ThemeSupport;
import com.pdc.learning.ui.gui.event.DataChangeNotifier;
import com.pdc.learning.ui.gui.factory.AdminWorkspaceFactory;
import com.pdc.learning.ui.gui.factory.TeacherWorkspaceFactory;
import com.pdc.learning.ui.gui.factory.WorkspaceFactory;
import com.pdc.learning.ui.gui.factory.WorkspaceSpec;
import com.pdc.learning.ui.view.AccountUI;
import com.pdc.learning.ui.view.ClassUI;
import com.pdc.learning.ui.view.CourseUI;
import com.pdc.learning.ui.view.DepartmentUI;
import com.pdc.learning.ui.view.EmployeeUI;
import com.pdc.learning.ui.view.ScoreUI;
import com.pdc.learning.ui.view.StatisticsUI;
import com.pdc.learning.ui.view.StudentUI;
import com.pdc.learning.ui.view.TeachingUI;
import com.pdc.learning.ui.view.WarningUI;
import com.pdc.learning.util.PasswordHasher;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 组合根：固定 Derby 主目录、装配 DAO 仓储与业务服务，并支持 GUI / {@code --cui} 启动与幂等关闭。
 */
public class ApplicationBootstrap {

    private static final String DERBY_DB_NAME = "db/learning_db";

    private final PasswordHasher passwordHasher = new PasswordHasher();
    private final AtomicBoolean shutdownDone = new AtomicBoolean(false);
    private final AtomicBoolean shutdownHookRegistered = new AtomicBoolean(false);

    private DerbyDatabaseManager dbManager;

    /**
     * 解析应用基准目录：从可执行 JAR 启动时取 JAR 所在目录（不可写则回退 user.dir），IDE 运行时取 user.dir。
     */
    public static Path resolveAppHome() {
        Path fallback = Path.of(System.getProperty("user.dir")).toAbsolutePath().normalize();
        try {
            URL location = Main.class.getProtectionDomain().getCodeSource().getLocation();
            if (location == null) {
                return fallback;
            }
            Path codePath = Path.of(location.toURI()).toAbsolutePath().normalize();
            if (Files.isRegularFile(codePath) && codePath.getFileName().toString().endsWith(".jar")) {
                Path parent = codePath.getParent();
                if (parent != null && Files.isWritable(parent)) {
                    return parent;
                }
            }
        } catch (URISyntaxException | SecurityException ignored) {
            // 回退至当前工作目录
        }
        return fallback;
    }

    public void start() {
        startGui();
    }

    /**
     * 启动默认 Swing + FlatLaf 图形工作台（运行在 Apache Derby Embedded 模式）。
     */
    public void startGui() {
        ThemeSupport.setup();
        installGuiExceptionHandler();

        final Services services;
        try {
            services = initializeDerbyAndServices();
        } catch (DataAccessException ex) {
            if (JdbcExceptionTranslator.isDatabaseLocked(ex)) {
                JOptionPane.showMessageDialog(
                        null,
                        "启动失败：系统已在运行中，数据库被占用，请勿重复启动。",
                        "启动失败",
                        JOptionPane.ERROR_MESSAGE);
            } else {
                ThemeSupport.showSystemError(null, "数据库初始化失败", ex);
            }
            shutdown();
            System.exit(1);
            return;
        }

        WorkspaceFactory adminFactory = new AdminWorkspaceFactory(
                services.authService(),
                services.departmentService(),
                services.employeeService(),
                services.courseService(),
                services.classService(),
                services.teachingService(),
                services.studentService(),
                services.scoreService(),
                services.statisticsService(),
                services.warningService());
        WorkspaceFactory teacherFactory = new TeacherWorkspaceFactory(
                services.authService(),
                services.departmentService(),
                services.employeeService(),
                services.courseService(),
                services.classService(),
                services.teachingService(),
                services.studentService(),
                services.scoreService(),
                services.statisticsService(),
                services.warningService());
        DataChangeNotifier notifier = DataChangeNotifier.forSwingEdt();

        SwingUtilities.invokeLater(() -> showLoginWindow(services, adminFactory, teacherFactory, notifier));
    }

    private void showLoginWindow(Services services,
                                 WorkspaceFactory adminFactory,
                                 WorkspaceFactory teacherFactory,
                                 DataChangeNotifier notifier) {
        LoginFrame loginFrame = new LoginFrame(
                services.authService(),
                user -> {
                    notifier.clearAll();
                    WorkspaceFactory factory = user.getRole() == Role.ADMIN ? adminFactory : teacherFactory;
                    WorkspaceSpec spec = factory.createWorkspace(services.session(), notifier);
                    MainFrame mainFrame = new MainFrame(
                            spec,
                            services.authService(),
                            notifier,
                            () -> showLoginWindow(services, adminFactory, teacherFactory, notifier),
                            this::exitGuiApplication);
                    mainFrame.setVisible(true);
                },
                this::exitGuiApplication);
        loginFrame.setVisible(true);
    }

    private void exitGuiApplication() {
        shutdown();
        System.exit(0);
    }

    private static void installGuiExceptionHandler() {
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) ->
                SwingUtilities.invokeLater(() ->
                        ThemeSupport.showSystemError(null, "系统异常", throwable)));
    }

    public void startCui() {
        Services services = initializeDerbyAndServices();
        ConsoleIO io = new ConsoleIO();
        TablePrinter tablePrinter = new TablePrinter();

        DepartmentUI departmentUI = new DepartmentUI(services.departmentService(), io, tablePrinter);
        EmployeeUI employeeUI = new EmployeeUI(services.employeeService(),
                services.departmentService(), io, tablePrinter);
        CourseUI courseUI = new CourseUI(services.courseService(), io, tablePrinter, services.session());
        ClassUI classUI = new ClassUI(services.classService(), services.studentService(),
                services.teachingService(), services.courseService(),
                services.employeeService(), io, tablePrinter, services.session());
        TeachingUI teachingUI = new TeachingUI(services.teachingService(), services.classService(),
                services.courseService(), services.employeeService(),
                services.scoreService(), io, tablePrinter, services.session());
        StudentUI studentUI = new StudentUI(services.studentService(), services.classService(),
                io, tablePrinter, services.session());
        ScoreUI scoreUI = new ScoreUI(services.scoreService(), services.classService(),
                services.teachingService(), services.studentService(),
                services.courseService(), services.employeeService(), io, tablePrinter);
        StatisticsUI statisticsUI = new StatisticsUI(services.statisticsService(),
                services.classService(), services.studentService(), io, tablePrinter);
        WarningUI warningUI = new WarningUI(services.warningService(), services.classService(),
                services.studentService(), io, tablePrinter);
        AccountUI accountUI = new AccountUI(services.authService(), services.employeeService(),
                services.departmentService(), io, tablePrinter);

        AdminMenuFactory adminMenuFactory = new AdminMenuFactory(departmentUI, employeeUI,
                courseUI, classUI, teachingUI, studentUI, scoreUI,
                statisticsUI, warningUI, accountUI, io);
        TeacherMenuFactory teacherMenuFactory = new TeacherMenuFactory(classUI, studentUI,
                courseUI, scoreUI, statisticsUI, warningUI, accountUI, io);
        LoginUI loginUI = new LoginUI(services.authService(), io,
                adminMenuFactory, teacherMenuFactory);

        try {
            loginUI.run();
        } catch (ConsoleIO.QuitRequestedException e) {
            io.println();
            io.println("正在退出系统……");
        } finally {
            shutdown();
        }
    }

    private Services initializeDerbyAndServices() {
        Path appHome = resolveAppHome();
        System.setProperty("derby.system.home", appHome.toString());
        registerShutdownHookOnce();

        dbManager = DerbyDatabaseManager.forDirectory(DERBY_DB_NAME);
        DerbySchemaInitializer schemaInitializer = new DerbySchemaInitializer(dbManager);
        TransactionRunner transactionRunner = new DerbyTransactionRunner(dbManager);

        JdbcDepartmentDao departmentDao = new JdbcDepartmentDao(dbManager);
        JdbcEmployeeDao employeeDao = new JdbcEmployeeDao(dbManager);
        JdbcCourseDao courseDao = new JdbcCourseDao(dbManager);
        JdbcSchoolClassDao classDao = new JdbcSchoolClassDao(dbManager);
        JdbcClassCourseDao classCourseDao = new JdbcClassCourseDao(dbManager);
        JdbcStudentDao studentDao = new JdbcStudentDao(dbManager);
        JdbcScoreDao scoreDao = new JdbcScoreDao(dbManager);

        Path csvSeedDir = resolveCsvSeedDir(appHome);
        DerbySeedImporter seedImporter = new DerbySeedImporter(
                dbManager, schemaInitializer,
                departmentDao, employeeDao, courseDao, classDao,
                classCourseDao, studentDao, scoreDao, passwordHasher);
        seedImporter.initializeAndSeed(csvSeedDir);

        Session session = new Session();
        AuthService authService = new AuthService(employeeDao, passwordHasher, session);
        DepartmentService departmentService = new DepartmentService(departmentDao, employeeDao, session);
        EmployeeService employeeService = new EmployeeService(employeeDao, departmentDao,
                classDao, classCourseDao, passwordHasher, session);
        CourseService courseService = new CourseService(courseDao, classCourseDao, scoreDao, session);
        ClassService classService = new ClassService(classDao, employeeDao,
                studentDao, classCourseDao, scoreDao, session);
        TeachingService teachingService = new TeachingService(classCourseDao, classDao,
                courseDao, employeeDao, scoreDao, session);
        StudentService studentService = new StudentService(studentDao, classDao,
                classCourseDao, scoreDao, transactionRunner, session);
        ScoreService scoreService = new ScoreService(scoreDao, studentDao,
                classCourseDao, classDao, session);
        StatisticsService statisticsService = new StatisticsService(studentDao, classDao,
                classCourseDao, scoreDao, courseDao, employeeDao, session);
        WarningService warningService = new WarningService(statisticsService, session,
                studentDao, classDao, classCourseDao);

        return new Services(session, authService, departmentService, employeeService,
                courseService, classService, teachingService, studentService,
                scoreService, statisticsService, warningService);
    }

    private Path resolveCsvSeedDir(Path appHome) {
        Path appData = appHome.resolve("data");
        if (Files.isDirectory(appData)) {
            return appData;
        }
        Path cwdData = Path.of("data");
        if (Files.isDirectory(cwdData)) {
            return cwdData;
        }
        return null;
    }

    private void registerShutdownHookOnce() {
        if (shutdownHookRegistered.compareAndSet(false, true)) {
            try {
                Runtime.getRuntime().addShutdownHook(new Thread(this::shutdown, "derby-shutdown"));
            } catch (IllegalStateException ignored) {
                // JVM 已处于关闭过程中
            }
        }
    }

    /**
     * 幂等关闭 Apache Derby 嵌入式数据库。
     */
    public void shutdown() {
        if (!shutdownDone.compareAndSet(false, true)) {
            return;
        }
        if (dbManager != null) {
            try {
                dbManager.shutdown();
            } catch (DataAccessException e) {
                System.err.println("警告：关闭数据库失败：" + e.getMessage());
            }
        }
    }

    private record Services(
            Session session,
            AuthService authService,
            DepartmentService departmentService,
            EmployeeService employeeService,
            CourseService courseService,
            ClassService classService,
            TeachingService teachingService,
            StudentService studentService,
            ScoreService scoreService,
            StatisticsService statisticsService,
            WarningService warningService) {
    }
}
