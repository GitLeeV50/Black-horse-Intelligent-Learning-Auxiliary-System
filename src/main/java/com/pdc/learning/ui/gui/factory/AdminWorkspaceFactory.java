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
import com.pdc.learning.ui.gui.panel.CoursePanel;
import com.pdc.learning.ui.gui.panel.DepartmentPanel;
import com.pdc.learning.ui.gui.panel.EmployeePanel;
import com.pdc.learning.ui.gui.panel.ProfilePanel;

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
        ProfilePanel profilePanel = new ProfilePanel(
                authService, employeeService, departmentService, notifier);

        List<NavItem> navItems = List.of(
                new NavItem("departments", "组织与人员", "部门管理", departmentPanel),
                new NavItem("employees", "组织与人员", "员工管理", employeePanel),
                new NavItem("courses", "教务与教学", "课程目录", coursePanel),
                new NavItem("classes", "教务与教学", "班级管理",
                        WorkspaceFactory.createPlaceholderPanel(
                                "UC-07 / UC-07a", "班级管理与筛选",
                                "维护班级容量、开结班日期与班主任指派，支持按状态筛选与 PLANNED → ACTIVE → FINISHED 流转。",
                                "M3 教务主表面板")),
                new NavItem("teachings", "教务与教学", "教学任务",
                        WorkspaceFactory.createPlaceholderPanel(
                                "UC-08", "教学任务与任课教师",
                                "维护班级开课绑定关系（CLASS_COURSES），支持为教学任务指派或改派任课教师。",
                                "M3 教务主表面板")),
                new NavItem("students", "学籍与学业", "学生学籍",
                        WorkspaceFactory.createPlaceholderPanel(
                                "UC-09 / UC-09a", "学生档案与转班",
                                "支持学籍 CRUD、按班级/状态筛选、级联成绩删除以及展示目标班级剩余名额的安全转班弹窗。",
                                "M3 教务主表面板")),
                new NavItem("scores", "学籍与学业", "成绩管理",
                        WorkspaceFactory.createPlaceholderPanel(
                                "UC-10 / UC-10a", "成绩单录与批量录分",
                                "按班级与教学任务筛选成绩，支持单条录入修改、BatchScoreDialog 表格批量录分及 UTF-8 CSV 导出。",
                                "M4 成绩与可视化阶段")),
                new NavItem("statistics", "学籍与学业", "统计分析",
                        WorkspaceFactory.createPlaceholderPanel(
                                "UC-11 / UC-12", "班级与学生统计仪表盘",
                                "自动响应 SCORE/STUDENT 变更事件，展示及格率/优秀率指标卡、Java2D 分数分布柱状图、排名与 CSV 导出。",
                                "M4 成绩与可视化阶段")),
                new NavItem("warnings", "学籍与学业", "学习预警",
                        WorkspaceFactory.createPlaceholderPanel(
                                "UC-13", "R1–R6 学业预警中心",
                                "渲染班级风险横幅与学生 R1–R6 预警等级染色行，提供【仅看预警学生】过滤开关与底部全量规则详情区。",
                                "M4 成绩与可视化阶段")),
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
