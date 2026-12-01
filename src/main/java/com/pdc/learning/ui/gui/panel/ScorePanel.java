package com.pdc.learning.ui.gui.panel;

import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.exception.DataAccessException;
import com.pdc.learning.model.ClassCourse;
import com.pdc.learning.model.Course;
import com.pdc.learning.model.Employee;
import com.pdc.learning.model.SchoolClass;
import com.pdc.learning.model.Score;
import com.pdc.learning.model.Student;
import com.pdc.learning.service.ClassService;
import com.pdc.learning.service.CourseService;
import com.pdc.learning.service.EmployeeService;
import com.pdc.learning.service.ScoreService;
import com.pdc.learning.service.StudentService;
import com.pdc.learning.service.TeachingService;
import com.pdc.learning.ui.gui.ThemeSupport;
import com.pdc.learning.ui.gui.component.CsvExportHelper;
import com.pdc.learning.ui.gui.component.FilterableTablePanel;
import com.pdc.learning.ui.gui.component.ValidationSupport;
import com.pdc.learning.ui.gui.dialog.BatchScoreDialog;
import com.pdc.learning.ui.gui.dialog.ScoreDialog;
import com.pdc.learning.ui.gui.event.DataChangeListener;
import com.pdc.learning.ui.gui.event.DataChangeNotifier;
import com.pdc.learning.ui.gui.event.DataChangeTopic;
import com.pdc.learning.util.Dates;

import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * UC-10 / UC-10a 成绩管理面板：班级与教学任务级联筛选、单条/批量录分、改删及 UTF-8 CSV 导出。
 */
public class ScorePanel extends JPanel {

    private final ScoreService scoreService;
    private final ClassService classService;
    private final TeachingService teachingService;
    private final StudentService studentService;
    private final CourseService courseService;
    private final EmployeeService employeeService;
    private final DataChangeNotifier notifier;

    private final JLabel bannerLabel = new JLabel();
    private final FilterableTablePanel tablePanel = new FilterableTablePanel(
            "按学号或学生姓名搜索...",
            "学号", "姓名", "班级", "课程", "任课教师", "成绩", "是否及格", "更新时间");
    private final JComboBox<ClassOption> classCombo = new JComboBox<>();
    private final JComboBox<TaskOption> taskCombo = new JComboBox<>();

    private Map<Long, Course> coursesById = Map.of();
    private Map<Long, String> teacherNamesById = Map.of();
    private Map<Long, Student> studentsById = Map.of();
    private List<Score> currentScores = List.of();
    private boolean updatingSelectors = false;

    public ScorePanel(ScoreService scoreService,
                      ClassService classService,
                      TeachingService teachingService,
                      StudentService studentService,
                      CourseService courseService,
                      EmployeeService employeeService,
                      DataChangeNotifier notifier) {
        this.scoreService = Objects.requireNonNull(scoreService, "scoreService");
        this.classService = Objects.requireNonNull(classService, "classService");
        this.teachingService = Objects.requireNonNull(teachingService, "teachingService");
        this.studentService = Objects.requireNonNull(studentService, "studentService");
        this.courseService = Objects.requireNonNull(courseService, "courseService");
        this.employeeService = Objects.requireNonNull(employeeService, "employeeService");
        this.notifier = Objects.requireNonNull(notifier, "notifier");

        initUi();

        DataChangeListener listener = topic -> reloadAll();
        notifier.subscribe(DataChangeTopic.SCORE, listener);
        notifier.subscribe(DataChangeTopic.STUDENT, listener);
        notifier.subscribe(DataChangeTopic.SCHOOL_CLASS, listener);
        notifier.subscribe(DataChangeTopic.CLASS_COURSE, listener);
        notifier.subscribe(DataChangeTopic.COURSE, listener);
        notifier.subscribe(DataChangeTopic.EMPLOYEE, listener);
        reloadAll();
    }

    private void initUi() {
        setLayout(new BorderLayout(0, 12));
        setOpaque(false);

        JPanel header = new JPanel(new BorderLayout(8, 8));
        header.setOpaque(false);

        JPanel titleBox = new JPanel(new BorderLayout(0, 4));
        titleBox.setOpaque(false);
        JLabel title = new JLabel("成绩管理与批量录分");
        title.setFont(ThemeSupport.FONT_TITLE);
        title.setForeground(ThemeSupport.TEXT_PRIMARY);
        JLabel subtitle = new JLabel("UC-10 / UC-10a：按班级与教学任务查看成绩，支持单条录入修改、BatchScoreDialog 表格批量录分与 CSV 导出（教师仅操作本人任课任务）。");
        subtitle.setFont(ThemeSupport.FONT_SMALL);
        subtitle.setForeground(ThemeSupport.TEXT_MUTED);
        titleBox.add(title, BorderLayout.NORTH);
        titleBox.add(subtitle, BorderLayout.SOUTH);

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        toolbar.setOpaque(false);

        JButton addBtn = new JButton("单条录分");
        ThemeSupport.styleSecondaryButton(addBtn);
        addBtn.addActionListener(e -> openSingleDialog(null));

        JButton batchBtn = new JButton("批量录入成绩");
        ThemeSupport.stylePrimaryButton(batchBtn);
        batchBtn.addActionListener(e -> openBatchDialog());

        JButton editBtn = new JButton("修改分数");
        ThemeSupport.styleSecondaryButton(editBtn);
        editBtn.addActionListener(e -> editSelected());

        JButton deleteBtn = new JButton("删除成绩");
        ThemeSupport.styleDangerButton(deleteBtn);
        deleteBtn.addActionListener(e -> deleteSelected());

        JButton exportBtn = new JButton("导出 CSV");
        ThemeSupport.styleSecondaryButton(exportBtn);
        exportBtn.addActionListener(e -> exportCsv());

        JButton refreshBtn = new JButton("刷新");
        ThemeSupport.styleSecondaryButton(refreshBtn);
        refreshBtn.addActionListener(e -> reloadAll());

        toolbar.add(addBtn);
        toolbar.add(batchBtn);
        toolbar.add(editBtn);
        toolbar.add(deleteBtn);
        toolbar.add(exportBtn);
        toolbar.add(refreshBtn);

        bannerLabel.setVisible(false);
        header.add(titleBox, BorderLayout.CENTER);
        header.add(toolbar, BorderLayout.EAST);
        header.add(bannerLabel, BorderLayout.SOUTH);

        classCombo.addActionListener(e -> {
            if (!updatingSelectors) {
                reloadTasksForSelectedClass(null);
            }
        });
        taskCombo.addActionListener(e -> {
            if (!updatingSelectors) {
                reloadScores();
            }
        });

        tablePanel.addFilterControl(new JLabel("班级："));
        tablePanel.addFilterControl(classCombo);
        tablePanel.addFilterControl(new JLabel("教学任务："));
        tablePanel.addFilterControl(taskCombo);
        tablePanel.setColumnWidths(95, 85, 130, 140, 95, 70, 75, 155);
        tablePanel.addDoubleClickListener(row -> {
            if (row >= 0 && row < currentScores.size()) {
                openSingleDialog(currentScores.get(row));
            }
        });

        JPanel card = ThemeSupport.createCardPanel(16);
        card.setLayout(new BorderLayout());
        card.add(tablePanel, BorderLayout.CENTER);

        add(header, BorderLayout.NORTH);
        add(card, BorderLayout.CENTER);
    }

    public final void reloadAll() {
        ValidationSupport.clearBanner(bannerLabel);
        try {
            ClassOption prevClass = (ClassOption) classCombo.getSelectedItem();
            Long prevClassId = prevClass == null ? null : prevClass.schoolClass().getId();
            TaskOption prevTask = (TaskOption) taskCombo.getSelectedItem();
            Long prevTaskId = prevTask == null ? null : prevTask.task().getId();

            Map<Long, Course> courseMap = new HashMap<>();
            for (Course c : courseService.list()) {
                courseMap.put(c.getId(), c);
            }
            this.coursesById = courseMap;

            Map<Long, String> teacherMap = new HashMap<>();
            for (Employee emp : employeeService.search(null, null, null, null)) {
                teacherMap.put(emp.getId(), emp.getName());
            }
            this.teacherNamesById = teacherMap;

            Map<Long, Student> studentMap = new HashMap<>();
            for (Student st : studentService.list()) {
                studentMap.put(st.getId(), st);
            }
            this.studentsById = studentMap;

            List<SchoolClass> classes = classService.list();
            updatingSelectors = true;
            try {
                DefaultComboBoxModel<ClassOption> classModel = new DefaultComboBoxModel<>();
                int selectedClassIdx = 0;
                for (int i = 0; i < classes.size(); i++) {
                    SchoolClass sc = classes.get(i);
                    classModel.addElement(new ClassOption(sc));
                    if (prevClassId != null && prevClassId.equals(sc.getId())) {
                        selectedClassIdx = i;
                    }
                }
                classCombo.setModel(classModel);
                if (!classes.isEmpty()) {
                    classCombo.setSelectedIndex(selectedClassIdx);
                }
            } finally {
                updatingSelectors = false;
            }

            reloadTasksForSelectedClass(prevTaskId);
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "读取成绩基础数据失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "加载成绩视图异常", ex);
        }
    }

    private void reloadTasksForSelectedClass(Long preferredTaskId) {
        ClassOption selectedClass = (ClassOption) classCombo.getSelectedItem();
        updatingSelectors = true;
        try {
            DefaultComboBoxModel<TaskOption> taskModel = new DefaultComboBoxModel<>();
            int selectedTaskIdx = 0;
            if (selectedClass != null) {
                List<ClassCourse> tasks = teachingService.listByClass(selectedClass.schoolClass().getId());
                for (int i = 0; i < tasks.size(); i++) {
                    ClassCourse cc = tasks.get(i);
                    Course course = coursesById.get(cc.getCourseId());
                    String courseLabel = course == null ? "课程#" + cc.getCourseId() : course.getCode() + " " + course.getName();
                    String teacherLabel = cc.getTeacherId() == null
                            ? "待分配"
                            : teacherNamesById.getOrDefault(cc.getTeacherId(), "-");
                    taskModel.addElement(new TaskOption(cc, courseLabel + "（" + teacherLabel + "）"));
                    if (preferredTaskId != null && preferredTaskId.equals(cc.getId())) {
                        selectedTaskIdx = i;
                    }
                }
            }
            taskCombo.setModel(taskModel);
            if (taskModel.getSize() > 0) {
                taskCombo.setSelectedIndex(selectedTaskIdx);
            }
        } finally {
            updatingSelectors = false;
        }
        reloadScores();
    }

    private void reloadScores() {
        ValidationSupport.clearBanner(bannerLabel);
        ClassOption classOption = (ClassOption) classCombo.getSelectedItem();
        TaskOption taskOption = (TaskOption) taskCombo.getSelectedItem();
        if (classOption == null || taskOption == null) {
            this.currentScores = List.of();
            tablePanel.setRows(List.of());
            return;
        }
        try {
            SchoolClass sc = classOption.schoolClass();
            ClassCourse cc = taskOption.task();
            Course course = coursesById.get(cc.getCourseId());
            String className = sc.getCode() + " " + sc.getName();
            String courseName = course == null ? "-" : course.getCode() + " " + course.getName();
            String teacherName = cc.getTeacherId() == null
                    ? "待分配"
                    : teacherNamesById.getOrDefault(cc.getTeacherId(), "-");

            List<Score> scores = scoreService.listByClassCourse(cc.getId());
            this.currentScores = scores;

            List<Object[]> rows = new ArrayList<>(scores.size());
            for (Score score : scores) {
                Student st = studentsById.get(score.getStudentId());
                String studentNo = st != null ? st.getStudentNo() : String.valueOf(score.getStudentId());
                String studentName = st != null ? st.getName() : "-";
                rows.add(new Object[]{
                        studentNo,
                        studentName,
                        className,
                        courseName,
                        teacherName,
                        formatScore(score.getScore()),
                        score.isPassed() ? "及格" : "不及格",
                        Dates.formatDateTime(score.getUpdatedAt())
                });
            }
            tablePanel.setRows(rows);
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "读取成绩列表失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "加载成绩列表异常", ex);
        }
    }

    private void openSingleDialog(Score existing) {
        ClassOption classOption = (ClassOption) classCombo.getSelectedItem();
        TaskOption taskOption = (TaskOption) taskCombo.getSelectedItem();
        if (classOption == null || taskOption == null) {
            JOptionPane.showMessageDialog(this, "请先选择班级和教学任务。", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        SchoolClass sc = classOption.schoolClass();
        ClassCourse cc = taskOption.task();
        Course course = coursesById.get(cc.getCourseId());
        String className = sc.getCode() + " " + sc.getName();
        String courseName = course == null ? "-" : course.getCode() + " " + course.getName();
        List<Student> classStudents = studentService.listByClass(sc.getId());

        String existingStudentLabel = null;
        if (existing != null) {
            Student st = studentsById.get(existing.getStudentId());
            existingStudentLabel = st == null
                    ? String.valueOf(existing.getStudentId())
                    : st.getStudentNo() + "  " + st.getName();
        }
        Frame owner = (Frame) SwingUtilities.getWindowAncestor(this);
        new ScoreDialog(owner, scoreService, cc, className, courseName, classStudents,
                existing, existingStudentLabel,
                () -> notifier.publish(DataChangeTopic.SCORE)).setVisible(true);
    }

    private void openBatchDialog() {
        ClassOption classOption = (ClassOption) classCombo.getSelectedItem();
        TaskOption taskOption = (TaskOption) taskCombo.getSelectedItem();
        if (classOption == null || taskOption == null) {
            JOptionPane.showMessageDialog(this, "请先选择班级和教学任务。", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        SchoolClass sc = classOption.schoolClass();
        ClassCourse cc = taskOption.task();
        Course course = coursesById.get(cc.getCourseId());
        String className = sc.getCode() + " " + sc.getName();
        String courseName = course == null ? "-" : course.getCode() + " " + course.getName();
        List<Student> classStudents = studentService.listByClass(sc.getId());
        if (classStudents.isEmpty()) {
            JOptionPane.showMessageDialog(this, "该班级当前没有学生记录。", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        Frame owner = (Frame) SwingUtilities.getWindowAncestor(this);
        new BatchScoreDialog(owner, scoreService, cc, className, courseName, classStudents,
                () -> notifier.publish(DataChangeTopic.SCORE)).setVisible(true);
    }

    private Score getSelectedScore() {
        int modelRow = tablePanel.getSelectedModelRow();
        if (modelRow < 0 || modelRow >= currentScores.size()) {
            JOptionPane.showMessageDialog(this, "请先在表格中选择一条成绩记录。", "提示", JOptionPane.INFORMATION_MESSAGE);
            return null;
        }
        return currentScores.get(modelRow);
    }

    private void editSelected() {
        Score selected = getSelectedScore();
        if (selected != null) {
            openSingleDialog(selected);
        }
    }

    private void deleteSelected() {
        Score selected = getSelectedScore();
        if (selected == null) {
            return;
        }
        Student st = studentsById.get(selected.getStudentId());
        String studentLabel = st == null ? String.valueOf(selected.getStudentId()) : st.getStudentNo() + " " + st.getName();
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "确定要删除【" + studentLabel + "】的这条成绩记录（" + formatScore(selected.getScore()) + " 分）吗？",
                "确认删除成绩",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        ValidationSupport.clearBanner(bannerLabel);
        try {
            scoreService.delete(selected.getId());
            notifier.publish(DataChangeTopic.SCORE);
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "删除成绩失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "删除成绩异常", ex);
        }
    }

    private void exportCsv() {
        if (tablePanel.getTable().getRowCount() == 0) {
            JOptionPane.showMessageDialog(this, "当前没有可导出的成绩数据。", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        ClassOption classOption = (ClassOption) classCombo.getSelectedItem();
        String filePrefix = classOption == null ? "scores" : "scores_" + classOption.schoolClass().getCode();
        CsvExportHelper.exportTable(this, filePrefix + ".csv", tablePanel.getTable());
    }

    private static String formatScore(double score) {
        if (score == Math.rint(score)) {
            return String.valueOf((long) score);
        }
        return String.format("%.1f", score);
    }

    private record ClassOption(SchoolClass schoolClass) {
        @Override
        public String toString() {
            return schoolClass.getCode() + " " + schoolClass.getName();
        }
    }

    private record TaskOption(ClassCourse task, String label) {
        @Override
        public String toString() {
            return label;
        }
    }
}
