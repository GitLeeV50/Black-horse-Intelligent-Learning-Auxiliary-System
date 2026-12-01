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
import com.pdc.learning.ui.gui.panel.ProfilePanel;
import com.pdc.learning.ui.gui.panel.StudentPanel;
import com.pdc.learning.ui.gui.panel.TeachingPanel;

import javax.swing.JTabbedPane;

import java.util.List;
import java.util.Objects;

/**
 * 教师工作台工厂：按教师 {@link Session} 角色隔离规则装配教学、学生只读、成绩录入与分析视图。
 */
public class TeacherWorkspaceFactory implements WorkspaceFactory {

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

    public TeacherWorkspaceFactory(AuthService authService,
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
        session.requireTeacher();

        ClassPanel myClassPanel = new ClassPanel(
                classService, studentService, employeeService, notifier, true);
        TeachingPanel myTeachingPanel = new TeachingPanel(
                teachingService, classService, courseService, employeeService, notifier, true);
        JTabbedPane myTeachingTabs = new JTabbedPane();
        myTeachingTabs.setOpaque(false);
        myTeachingTabs.addTab("我的任课班级", myClassPanel);
        myTeachingTabs.addTab("我的教学任务", myTeachingPanel);

        StudentPanel myStudentPanel = new StudentPanel(
                studentService, classService, notifier, true);
        CoursePanel coursePanel = new CoursePanel(courseService, notifier, true);
        ProfilePanel profilePanel = new ProfilePanel(
                authService, employeeService, departmentService, notifier);

        List<NavItem> navItems = List.of(
                new NavItem("my-classes", "我的教学工作台", "我的班级与任务", myTeachingTabs),
                new NavItem("my-students", "我的教学工作台", "我的学生名单", myStudentPanel),
                new NavItem("courses", "我的教学工作台", "课程目录查看", coursePanel),
                new NavItem("scores", "成绩与学业分析", "成绩管理",
                        WorkspaceFactory.createPlaceholderPanel(
                                "UC-10 / UC-10a", "任课成绩与批量录分",
                                "教师仅可录入或修改本人任课 ClassCourse 的学生成绩，支持 BatchScoreDialog 与 CSV 导出。",
                                "M4 成绩与可视化阶段")),
                new NavItem("statistics", "成绩与学业分析", "统计分析",
                        WorkspaceFactory.createPlaceholderPanel(
                                "UC-11 / UC-12", "班级与学生统计分析",
                                "查看本人所授班级的平均分、及格率、Java2D 分数分布柱状图以及学生个人明细。",
                                "M4 成绩与可视化阶段")),
                new NavItem("warnings", "成绩与学业分析", "学习预警",
                        WorkspaceFactory.createPlaceholderPanel(
                                "UC-13", "班级 R1–R6 学习预警",
                                "按风险级别高亮展示高危学情学生与全部命中规则详情，协助及时学业干预。",
                                "M4 成绩与可视化阶段")),
                new NavItem(PROFILE_KEY, "个人中心", "我的资料", profilePanel));

        return new WorkspaceSpec(
                "黑马智能学习辅助系统 — 教师工作台",
                "教师",
                WorkspaceFactory.formatUserSummary(session),
                navItems,
                "my-classes",
                PROFILE_KEY);
    }
}
