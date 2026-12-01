package com.pdc.learning.ui.gui.factory;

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
import com.pdc.learning.ui.gui.event.DataChangeNotifier;
import com.pdc.learning.ui.gui.panel.ClassPanel;
import com.pdc.learning.ui.gui.panel.CoursePanel;
import com.pdc.learning.ui.gui.panel.DepartmentPanel;
import com.pdc.learning.ui.gui.panel.EmployeePanel;
import com.pdc.learning.ui.gui.panel.ProfilePanel;
import com.pdc.learning.ui.gui.panel.ScorePanel;
import com.pdc.learning.ui.gui.panel.StatisticsPanel;
import com.pdc.learning.ui.gui.panel.StudentPanel;
import com.pdc.learning.ui.gui.panel.TeachingPanel;
import com.pdc.learning.ui.gui.panel.WarningPanel;

import java.util.List;
import java.util.Objects;

/**
 * 管理员工作台工厂：按管理员 {@link Session} 装配全量教务管理导航、数据与学业分析视图。
 */
public class AdminWorkspaceFactory implements WorkspaceFactory {

    private final AuthService authService;
    private final DepartmentService departmentService;
    private final EmployeeService employeeService;
    private final CourseService courseService;
    private final ClassService classService;
    private final TeachingService teachingService;
    private final StudentService studentService;
    private final ScoreService scoreService;
    private final StatisticsService statisticsService;
    private final WarningService warningService;

    public AdminWorkspaceFactory(AuthService authService,
                                 DepartmentService departmentService,
                                 EmployeeService employeeService,
                                 CourseService courseService,
                                 ClassService classService,
                                 TeachingService teachingService,
                                 StudentService studentService,
                                 ScoreService scoreService,
                                 StatisticsService statisticsService,
                                 WarningService warningService) {
        this.authService = Objects.requireNonNull(authService, "authService");
        this.departmentService = Objects.requireNonNull(departmentService, "departmentService");
        this.employeeService = Objects.requireNonNull(employeeService, "employeeService");
        this.courseService = Objects.requireNonNull(courseService, "courseService");
        this.classService = Objects.requireNonNull(classService, "classService");
        this.teachingService = Objects.requireNonNull(teachingService, "teachingService");
        this.studentService = Objects.requireNonNull(studentService, "studentService");
        this.scoreService = Objects.requireNonNull(scoreService, "scoreService");
        this.statisticsService = Objects.requireNonNull(statisticsService, "statisticsService");
        this.warningService = Objects.requireNonNull(warningService, "warningService");
    }

    @Override
    public WorkspaceSpec createWorkspace(Session session, DataChangeNotifier notifier) {
        session.requireAdmin();

        DepartmentPanel departmentPanel = new DepartmentPanel(departmentService, notifier);
        EmployeePanel employeePanel = new EmployeePanel(employeeService, departmentService, notifier);
        CoursePanel coursePanel = new CoursePanel(courseService, notifier, false);
        ClassPanel classPanel = new ClassPanel(
                classService, studentService, employeeService, notifier, false);
        TeachingPanel teachingPanel = new TeachingPanel(
                teachingService, classService, courseService, employeeService, notifier, false);
        StudentPanel studentPanel = new StudentPanel(
                studentService, classService, notifier, false);
        ScorePanel scorePanel = new ScorePanel(
                scoreService, classService, teachingService, studentService, courseService, employeeService, notifier);
        StatisticsPanel statisticsPanel = new StatisticsPanel(
                statisticsService, classService, scoreService, notifier);
        WarningPanel warningPanel = new WarningPanel(
                warningService, classService, notifier);
        ProfilePanel profilePanel = new ProfilePanel(
                authService, employeeService, departmentService, notifier);

        List<NavItem> navItems = List.of(
                new NavItem("departments", "组织与人员", "部门管理", departmentPanel),
                new NavItem("employees", "组织与人员", "员工管理", employeePanel),
                new NavItem("courses", "教务与教学", "课程目录", coursePanel),
                new NavItem("classes", "教务与教学", "班级管理", classPanel),
                new NavItem("teachings", "教务与教学", "教学任务", teachingPanel),
                new NavItem("students", "学籍与学业", "学生学籍", studentPanel),
                new NavItem("scores", "学籍与学业", "成绩管理", scorePanel),
                new NavItem("statistics", "学籍与学业", "统计分析", statisticsPanel),
                new NavItem("warnings", "学籍与学业", "学习预警", warningPanel),
                new NavItem(PROFILE_KEY, "个人中心", "我的资料", profilePanel));

        return new WorkspaceSpec(
                "黑马智能学习辅助系统 — 管理员工作台",
                "管理员",
                WorkspaceFactory.formatUserSummary(session),
                navItems,
                "departments",
                PROFILE_KEY);
    }
}
