package com.pdc.learning.ui.gui.panel;

import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.exception.DataAccessException;
import com.pdc.learning.model.ClassCourse;
import com.pdc.learning.model.Course;
import com.pdc.learning.model.Employee;
import com.pdc.learning.model.SchoolClass;
import com.pdc.learning.service.ClassService;
import com.pdc.learning.service.CourseService;
import com.pdc.learning.service.EmployeeService;
import com.pdc.learning.service.TeachingService;
import com.pdc.learning.ui.gui.ThemeSupport;
import com.pdc.learning.ui.gui.component.FilterableTablePanel;
import com.pdc.learning.ui.gui.component.ValidationSupport;
import com.pdc.learning.ui.gui.dialog.AssignTeacherDialog;
import com.pdc.learning.ui.gui.event.DataChangeListener;
import com.pdc.learning.ui.gui.event.DataChangeNotifier;
import com.pdc.learning.ui.gui.event.DataChangeTopic;
import com.pdc.learning.util.Dates;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * UC-08 / UC-14 教学任务管理面板：维护班级-课程-任课教师绑定关系；教师模式只读展示本人任务。
 */
public class TeachingPanel extends JPanel {

    private final TeachingService teachingService;
    private final ClassService classService;
    private final CourseService courseService;
    private final EmployeeService employeeService;
    private final DataChangeNotifier notifier;
    private final boolean readOnly;

    private final JLabel bannerLabel = new JLabel();
    private final FilterableTablePanel tablePanel = new FilterableTablePanel(
            "按班级、课程或任课教师搜索...",
            "班级", "课程编号", "课程名称", "任课教师", "创建时间");
    private final JComboBox<ClassFilterItem> classFilterCombo = new JComboBox<>();

    private List<SchoolClass> currentClasses = List.of();
    private List<ClassCourse> currentAssignments = List.of();
    private Map<Long, String> classNamesById = Map.of();
    private Map<Long, Course> coursesById = Map.of();
    private boolean updatingFilters = false;

    public TeachingPanel(TeachingService teachingService,
                         ClassService classService,
                         CourseService courseService,
                         EmployeeService employeeService,
                         DataChangeNotifier notifier,
                         boolean readOnly) {
        this.teachingService = Objects.requireNonNull(teachingService, "teachingService");
        this.classService = Objects.requireNonNull(classService, "classService");
        this.courseService = Objects.requireNonNull(courseService, "courseService");
        this.employeeService = Objects.requireNonNull(employeeService, "employeeService");
        this.notifier = Objects.requireNonNull(notifier, "notifier");
        this.readOnly = readOnly;
        initUi();

        DataChangeListener listener = topic -> reload();
        notifier.subscribe(DataChangeTopic.CLASS_COURSE, listener);
        notifier.subscribe(DataChangeTopic.SCHOOL_CLASS, listener);
        notifier.subscribe(DataChangeTopic.COURSE, listener);
        notifier.subscribe(DataChangeTopic.EMPLOYEE, listener);
        reload();
    }

    private void initUi() {
        setLayout(new BorderLayout(0, 12));
        setOpaque(false);

        JPanel header = new JPanel(new BorderLayout(8, 8));
        header.setOpaque(false);

        JPanel titleBox = new JPanel(new BorderLayout(0, 4));
        titleBox.setOpaque(false);
        JLabel title = new JLabel(readOnly ? "我的教学任务（只读）" : "教学任务与任课教师");
        title.setFont(ThemeSupport.FONT_TITLE);
        title.setForeground(ThemeSupport.TEXT_PRIMARY);
        JLabel subtitle = new JLabel(readOnly
                ? "UC-14 我的教学：展示本人当前承担的各班级授课课程与开设时间。"
                : "UC-08：为班级绑定开设课程（CLASS_COURSES）并指派或改派任课教师；已有成绩的课程不可移除。");
        subtitle.setFont(ThemeSupport.FONT_SMALL);
        subtitle.setForeground(ThemeSupport.TEXT_MUTED);
        titleBox.add(title, BorderLayout.NORTH);
        titleBox.add(subtitle, BorderLayout.SOUTH);

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        toolbar.setOpaque(false);
        if (!readOnly) {
            JButton addCourseBtn = new JButton("添加课程到班级");
            ThemeSupport.stylePrimaryButton(addCourseBtn);
            addCourseBtn.addActionListener(e -> openAddCourseDialog());

            JButton assignBtn = new JButton("指派/改派教师");
            ThemeSupport.styleSecondaryButton(assignBtn);
            assignBtn.addActionListener(e -> assignTeacherSelected());

            JButton removeBtn = new JButton("移除课程");
            ThemeSupport.styleDangerButton(removeBtn);
            removeBtn.addActionListener(e -> removeSelected());

            toolbar.add(addCourseBtn);
            toolbar.add(assignBtn);
            toolbar.add(removeBtn);
        }

        JButton refreshBtn = new JButton("刷新");
        ThemeSupport.styleSecondaryButton(refreshBtn);
        refreshBtn.addActionListener(e -> reload());
        toolbar.add(refreshBtn);

        bannerLabel.setVisible(false);
        header.add(titleBox, BorderLayout.CENTER);
        header.add(toolbar, BorderLayout.EAST);
        header.add(bannerLabel, BorderLayout.SOUTH);

        classFilterCombo.addActionListener(e -> {
            if (!updatingFilters) {
                tablePanel.refreshFilter();
            }
        });
        tablePanel.addFilterControl(classFilterCombo);
        tablePanel.setCustomRowPredicate(this::matchesFilter);
        tablePanel.setColumnWidths(160, 100, 180, 140, 170);

        if (!readOnly) {
            tablePanel.addDoubleClickListener(row -> {
                if (row >= 0 && row < currentAssignments.size()) {
                    openAssignDialog(currentAssignments.get(row));
                }
            });
        }

        JPanel card = ThemeSupport.createCardPanel(16);
        card.setLayout(new BorderLayout());
        card.add(tablePanel, BorderLayout.CENTER);

        add(header, BorderLayout.NORTH);
        add(card, BorderLayout.CENTER);
    }

    private boolean matchesFilter(int modelRow) {
        if (modelRow < 0 || modelRow >= currentAssignments.size()) {
            return false;
        }
        ClassFilterItem item = (ClassFilterItem) classFilterCombo.getSelectedItem();
        if (item == null || item.classId() == null) {
            return true;
        }
        return currentAssignments.get(modelRow).getClassId() == item.classId();
    }

    public final void reload() {
        ValidationSupport.clearBanner(bannerLabel);
        try {
            List<SchoolClass> classes = classService.list();
            this.currentClasses = classes;
            refreshClassFilter(classes);

            Map<Long, String> classMap = new HashMap<>();
            for (SchoolClass sc : classes) {
                classMap.put(sc.getId(), sc.getCode() + " " + sc.getName());
            }
            this.classNamesById = classMap;

            Map<Long, Course> courseMap = new HashMap<>();
            for (Course course : courseService.list()) {
                courseMap.put(course.getId(), course);
            }
            this.coursesById = courseMap;

            Map<Long, String> teacherNames = new HashMap<>();
            for (Employee emp : employeeService.search(null, null, null, null)) {
                teacherNames.put(emp.getId(), emp.getName() + "（" + emp.getUsername() + "）");
            }

            List<ClassCourse> assignments = new ArrayList<>();
            for (SchoolClass sc : classes) {
                assignments.addAll(teachingService.listByClass(sc.getId()));
            }
            this.currentAssignments = assignments;

            List<Object[]> rows = new ArrayList<>(assignments.size());
            for (ClassCourse cc : assignments) {
                Course course = courseMap.get(cc.getCourseId());
                String courseCode = course != null ? course.getCode() : "-";
                String courseName = course != null ? course.getName() : "-";
                String teacherLabel = cc.getTeacherId() == null
                        ? "待分配"
                        : teacherNames.getOrDefault(cc.getTeacherId(), "-");
                rows.add(new Object[]{
                        classMap.getOrDefault(cc.getClassId(), "-"),
                        courseCode,
                        courseName,
                        teacherLabel,
                        Dates.formatDateTime(cc.getCreatedAt())
                });
            }
            tablePanel.setRows(rows);
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "读取教学任务失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "加载教学任务异常", ex);
        }
    }

    private void refreshClassFilter(List<SchoolClass> classes) {
        updatingFilters = true;
        try {
            ClassFilterItem prev = (ClassFilterItem) classFilterCombo.getSelectedItem();
            Long prevId = prev == null ? null : prev.classId();
            DefaultComboBoxModel<ClassFilterItem> model = new DefaultComboBoxModel<>();
            model.addElement(new ClassFilterItem(null, "全部班级"));
            int selectedIndex = 0;
            for (int i = 0; i < classes.size(); i++) {
                SchoolClass sc = classes.get(i);
                model.addElement(new ClassFilterItem(sc.getId(), sc.getCode() + " " + sc.getName()));
                if (prevId != null && prevId.equals(sc.getId())) {
                    selectedIndex = i + 1;
                }
            }
            classFilterCombo.setModel(model);
            classFilterCombo.setSelectedIndex(selectedIndex);
        } finally {
            updatingFilters = false;
        }
    }

    private ClassCourse getSelectedAssignment() {
        int modelRow = tablePanel.getSelectedModelRow();
        if (modelRow < 0 || modelRow >= currentAssignments.size()) {
            JOptionPane.showMessageDialog(this, "请先在表格中选择一条教学任务。", "提示", JOptionPane.INFORMATION_MESSAGE);
            return null;
        }
        return currentAssignments.get(modelRow);
    }

    private void assignTeacherSelected() {
        ClassCourse selected = getSelectedAssignment();
        if (selected != null) {
            openAssignDialog(selected);
        }
    }

    private void openAssignDialog(ClassCourse assignment) {
        Frame owner = (Frame) SwingUtilities.getWindowAncestor(this);
        String className = classNamesById.getOrDefault(assignment.getClassId(), "-");
        Course course = coursesById.get(assignment.getCourseId());
        String courseName = course == null ? "-" : course.getCode() + " " + course.getName();
        List<Employee> teachers = employeeService.listTeachers();
        new AssignTeacherDialog(owner, teachingService, assignment, className, courseName, teachers,
                () -> notifier.publish(DataChangeTopic.CLASS_COURSE)).setVisible(true);
    }

    private void removeSelected() {
        ClassCourse selected = getSelectedAssignment();
        if (selected == null) {
            return;
        }
        Course course = coursesById.get(selected.getCourseId());
        String courseLabel = course == null ? String.valueOf(selected.getCourseId()) : course.getName();
        String classLabel = classNamesById.getOrDefault(selected.getClassId(), "");
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "确定要从班级【" + classLabel + "】移除课程【" + courseLabel + "】吗？",
                "确认移除教学任务",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        ValidationSupport.clearBanner(bannerLabel);
        try {
            teachingService.removeCourse(selected.getId());
            notifier.publish(DataChangeTopic.CLASS_COURSE);
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "移除教学任务失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "移除教学任务异常", ex);
        }
    }

    private void openAddCourseDialog() {
        Frame owner = (Frame) SwingUtilities.getWindowAncestor(this);
        List<SchoolClass> activeCandidates = new ArrayList<>();
        for (SchoolClass sc : currentClasses) {
            if (!sc.isFinished()) {
                activeCandidates.add(sc);
            }
        }
        List<Course> courses = courseService.list();
        ClassFilterItem filtered = (ClassFilterItem) classFilterCombo.getSelectedItem();
        Long preselectedClassId = filtered == null ? null : filtered.classId();

        new AddClassCourseDialog(owner, activeCandidates, courses, preselectedClassId).setVisible(true);
    }

    private class AddClassCourseDialog extends JDialog {

        private final JLabel dialogBanner = new JLabel();
        private final JComboBox<ClassFilterItem> classCombo = new JComboBox<>();
        private final JComboBox<CourseItem> courseCombo = new JComboBox<>();
        private final JLabel classError = new JLabel(" ");
        private final JLabel courseError = new JLabel(" ");

        AddClassCourseDialog(Frame owner,
                             List<SchoolClass> candidates,
                             List<Course> courses,
                             Long preselectedClassId) {
            super(owner, "为班级添加开设课程", true);
            setDefaultCloseOperation(DISPOSE_ON_CLOSE);
            getRootPane().registerKeyboardAction(
                    e -> dispose(),
                    KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                    JComponent.WHEN_IN_FOCUSED_WINDOW);

            JPanel root = new JPanel(new BorderLayout(0, 12));
            root.setBackground(ThemeSupport.BG_CARD);
            root.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));

            dialogBanner.setVisible(false);
            JPanel header = new JPanel(new BorderLayout(0, 8));
            header.setOpaque(false);
            JLabel title = new JLabel("选择目标班级与课程（保存后可再指派任课教师）");
            title.setFont(ThemeSupport.FONT_SECTION);
            header.add(title, BorderLayout.NORTH);
            header.add(dialogBanner, BorderLayout.CENTER);

            DefaultComboBoxModel<ClassFilterItem> classModel = new DefaultComboBoxModel<>();
            int preIdx = 0;
            for (int i = 0; i < candidates.size(); i++) {
                SchoolClass sc = candidates.get(i);
                classModel.addElement(new ClassFilterItem(sc.getId(), sc.getCode() + " " + sc.getName()));
                if (preselectedClassId != null && preselectedClassId.equals(sc.getId())) {
                    preIdx = i;
                }
            }
            classCombo.setModel(classModel);
            if (!candidates.isEmpty()) {
                classCombo.setSelectedIndex(preIdx);
            }

            DefaultComboBoxModel<CourseItem> courseModel = new DefaultComboBoxModel<>();
            for (Course course : courses) {
                courseModel.addElement(new CourseItem(course.getId(), course.getCode() + " " + course.getName()));
            }
            courseCombo.setModel(courseModel);

            classError.setFont(ThemeSupport.FONT_SMALL);
            classError.setForeground(ThemeSupport.DANGER);
            classError.setVisible(false);
            courseError.setFont(ThemeSupport.FONT_SMALL);
            courseError.setForeground(ThemeSupport.DANGER);
            courseError.setVisible(false);

            JPanel form = new JPanel(new GridBagLayout());
            form.setOpaque(false);
            addDialogRow(form, 0, "开设班级*：", classCombo, classError);
            addDialogRow(form, 1, "选择课程*：", courseCombo, courseError);

            JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            actions.setOpaque(false);
            JButton cancelBtn = new JButton("取消");
            ThemeSupport.styleSecondaryButton(cancelBtn);
            cancelBtn.addActionListener(e -> dispose());

            JButton saveBtn = new JButton("确定添加");
            ThemeSupport.stylePrimaryButton(saveBtn);
            saveBtn.addActionListener(e -> submitAddCourse());
            getRootPane().setDefaultButton(saveBtn);

            actions.add(cancelBtn);
            actions.add(saveBtn);

            root.add(header, BorderLayout.NORTH);
            root.add(form, BorderLayout.CENTER);
            root.add(actions, BorderLayout.SOUTH);
            setContentPane(root);
            pack();
            setResizable(false);
            setLocationRelativeTo(owner);
        }

        private void addDialogRow(JPanel form, int row, String labelText, JComponent input, JLabel errorLabel) {
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.gridx = 0;
            gbc.gridy = row * 2;
            gbc.anchor = GridBagConstraints.WEST;
            gbc.insets = new Insets(4, 0, 2, 12);
            JLabel label = new JLabel(labelText);
            label.setFont(ThemeSupport.FONT_BODY);
            form.add(label, gbc);

            gbc = new GridBagConstraints();
            gbc.gridx = 1;
            gbc.gridy = row * 2;
            gbc.fill = GridBagConstraints.HORIZONTAL;
            gbc.weightx = 1.0;
            gbc.insets = new Insets(4, 0, 2, 0);
            form.add(input, gbc);

            gbc = new GridBagConstraints();
            gbc.gridx = 1;
            gbc.gridy = row * 2 + 1;
            gbc.anchor = GridBagConstraints.WEST;
            gbc.insets = new Insets(0, 2, 4, 0);
            form.add(errorLabel, gbc);
        }

        private void submitAddCourse() {
            ValidationSupport.clearBanner(dialogBanner);
            ValidationSupport.ValidationSession validation = ValidationSupport.newSession();
            ClassFilterItem classItem = validation.requireSelected(classCombo, classError, "暂无非结业班级可选");
            CourseItem courseItem = validation.requireSelected(courseCombo, courseError, "请先创建课程");
            if (!validation.isValid()) {
                validation.focusFirstInvalid();
                pack();
                return;
            }
            try {
                teachingService.addCourse(classItem.classId(), courseItem.id());
                notifier.publish(DataChangeTopic.CLASS_COURSE);
                dispose();
            } catch (BusinessException ex) {
                ValidationSupport.showBanner(dialogBanner, ex.getMessage());
                pack();
            } catch (DataAccessException ex) {
                ThemeSupport.showSystemError(this, "数据库保存失败", ex);
            } catch (RuntimeException ex) {
                ThemeSupport.showSystemError(this, "添加课程失败", ex);
            }
        }
    }

    private record ClassFilterItem(Long classId, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    private record CourseItem(long id, String label) {
        @Override
        public String toString() {
            return label;
        }
    }
}
