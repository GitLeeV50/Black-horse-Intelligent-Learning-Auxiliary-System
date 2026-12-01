package com.pdc.learning.ui.gui.panel;

import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.exception.DataAccessException;
import com.pdc.learning.model.SchoolClass;
import com.pdc.learning.model.Student;
import com.pdc.learning.model.enums.Gender;
import com.pdc.learning.model.enums.StudentStatus;
import com.pdc.learning.service.ClassService;
import com.pdc.learning.service.StudentService;
import com.pdc.learning.ui.gui.ThemeSupport;
import com.pdc.learning.ui.gui.component.FilterableTablePanel;
import com.pdc.learning.ui.gui.component.ValidationSupport;
import com.pdc.learning.ui.gui.dialog.StudentDialog;
import com.pdc.learning.ui.gui.dialog.TransferStudentDialog;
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
 * UC-09 / UC-09a / UC-15 学生学籍面板：管理员支持增删改、转班与状态变更；教师仅查看本人任课班级学生。
 */
public class StudentPanel extends JPanel {

    private final StudentService studentService;
    private final ClassService classService;
    private final DataChangeNotifier notifier;
    private final boolean readOnly;

    private final JLabel bannerLabel = new JLabel();
    private final FilterableTablePanel tablePanel = new FilterableTablePanel(
            "按学号、姓名或手机号搜索...",
            "学号", "姓名", "性别", "所属班级", "手机号", "入学日期", "学籍状态");
    private final JComboBox<ClassFilterItem> classFilterCombo = new JComboBox<>();
    private final JComboBox<StatusFilterItem> statusFilterCombo = new JComboBox<>();

    private List<SchoolClass> currentClasses = List.of();
    private List<Student> currentStudents = List.of();
    private Map<Long, String> classNamesById = Map.of();
    private Map<Long, Integer> classStudentCounts = Map.of();
    private boolean updatingFilters = false;

    public StudentPanel(StudentService studentService,
                        ClassService classService,
                        DataChangeNotifier notifier,
                        boolean readOnly) {
        this.studentService = Objects.requireNonNull(studentService, "studentService");
        this.classService = Objects.requireNonNull(classService, "classService");
        this.notifier = Objects.requireNonNull(notifier, "notifier");
        this.readOnly = readOnly;
        initUi();

        DataChangeListener listener = topic -> reload();
        notifier.subscribe(DataChangeTopic.STUDENT, listener);
        notifier.subscribe(DataChangeTopic.SCHOOL_CLASS, listener);
        notifier.subscribe(DataChangeTopic.CLASS_COURSE, listener);
        reload();
    }

    private void initUi() {
        setLayout(new BorderLayout(0, 12));
        setOpaque(false);

        JPanel header = new JPanel(new BorderLayout(8, 8));
        header.setOpaque(false);

        JPanel titleBox = new JPanel(new BorderLayout(0, 4));
        titleBox.setOpaque(false);
        JLabel title = new JLabel(readOnly ? "我的学生名单（只读）" : "学生学籍与转班管理");
        title.setFont(ThemeSupport.FONT_TITLE);
        title.setForeground(ThemeSupport.TEXT_PRIMARY);
        JLabel subtitle = new JLabel(readOnly
                ? "UC-15 我的学生：自动聚焦本人任课班级的学生名单，支持按班级与学籍状态检索。"
                : "UC-09 / UC-09a：支持学籍 CRUD、状态调整、目标班级名额校验转班及级联事务删除。");
        subtitle.setFont(ThemeSupport.FONT_SMALL);
        subtitle.setForeground(ThemeSupport.TEXT_MUTED);
        titleBox.add(title, BorderLayout.NORTH);
        titleBox.add(subtitle, BorderLayout.SOUTH);

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        toolbar.setOpaque(false);
        if (!readOnly) {
            JButton addBtn = new JButton("新增学生");
            ThemeSupport.stylePrimaryButton(addBtn);
            addBtn.addActionListener(e -> openStudentDialog(null));

            JButton editBtn = new JButton("编辑");
            ThemeSupport.styleSecondaryButton(editBtn);
            editBtn.addActionListener(e -> editSelected());

            JButton transferBtn = new JButton("学生转班");
            ThemeSupport.styleSecondaryButton(transferBtn);
            transferBtn.addActionListener(e -> transferSelected());

            JButton statusBtn = new JButton("变更状态");
            ThemeSupport.styleSecondaryButton(statusBtn);
            statusBtn.addActionListener(e -> changeStatusSelected());

            JButton deleteBtn = new JButton("删除");
            ThemeSupport.styleDangerButton(deleteBtn);
            deleteBtn.addActionListener(e -> deleteSelected());

            toolbar.add(addBtn);
            toolbar.add(editBtn);
            toolbar.add(transferBtn);
            toolbar.add(statusBtn);
            toolbar.add(deleteBtn);
        }

        JButton refreshBtn = new JButton("刷新");
        ThemeSupport.styleSecondaryButton(refreshBtn);
        refreshBtn.addActionListener(e -> reload());
        toolbar.add(refreshBtn);

        bannerLabel.setVisible(false);
        header.add(titleBox, BorderLayout.CENTER);
        header.add(toolbar, BorderLayout.EAST);
        header.add(bannerLabel, BorderLayout.SOUTH);

        initFilterControls();
        tablePanel.setColumnWidths(100, 90, 65, 160, 115, 100, 110);
        if (!readOnly) {
            tablePanel.addDoubleClickListener(row -> {
                if (row >= 0 && row < currentStudents.size()) {
                    openStudentDialog(currentStudents.get(row));
                }
            });
        }

        JPanel card = ThemeSupport.createCardPanel(16);
        card.setLayout(new BorderLayout());
        card.add(tablePanel, BorderLayout.CENTER);

        add(header, BorderLayout.NORTH);
        add(card, BorderLayout.CENTER);
    }

    private void initFilterControls() {
        statusFilterCombo.addItem(new StatusFilterItem(null, "全部状态"));
        statusFilterCombo.addItem(new StatusFilterItem(StudentStatus.ACTIVE, "在读 (ACTIVE)"));
        statusFilterCombo.addItem(new StatusFilterItem(StudentStatus.SUSPENDED, "休学 (SUSPENDED)"));
        statusFilterCombo.addItem(new StatusFilterItem(StudentStatus.GRADUATED, "已毕业 (GRADUATED)"));

        classFilterCombo.addActionListener(e -> applyFilters());
        statusFilterCombo.addActionListener(e -> applyFilters());

        tablePanel.addFilterControl(classFilterCombo);
        tablePanel.addFilterControl(statusFilterCombo);
        tablePanel.setCustomRowPredicate(this::matchesFilters);
    }

    private boolean matchesFilters(int modelRow) {
        if (modelRow < 0 || modelRow >= currentStudents.size()) {
            return false;
        }
        Student student = currentStudents.get(modelRow);
        ClassFilterItem classItem = (ClassFilterItem) classFilterCombo.getSelectedItem();
        if (classItem != null && classItem.classId() != null && student.getClassId() != classItem.classId()) {
            return false;
        }
        StatusFilterItem statusItem = (StatusFilterItem) statusFilterCombo.getSelectedItem();
        return statusItem == null || statusItem.status() == null || student.getStatus() == statusItem.status();
    }

    private void applyFilters() {
        if (!updatingFilters) {
            tablePanel.refreshFilter();
        }
    }

    public final void reload() {
        ValidationSupport.clearBanner(bannerLabel);
        try {
            List<SchoolClass> classes = classService.list();
            this.currentClasses = classes;
            refreshClassFilter(classes);

            Map<Long, String> classNames = new HashMap<>();
            for (SchoolClass sc : classes) {
                classNames.put(sc.getId(), sc.getCode() + " " + sc.getName());
            }
            this.classNamesById = classNames;

            List<Student> students = studentService.list();
            this.currentStudents = students;

            Map<Long, Integer> counts = new HashMap<>();
            for (Student st : students) {
                counts.merge(st.getClassId(), 1, Integer::sum);
            }
            this.classStudentCounts = counts;

            List<Object[]> rows = new ArrayList<>(students.size());
            for (Student st : students) {
                rows.add(new Object[]{
                        st.getStudentNo(),
                        st.getName(),
                        formatGender(st.getGender()),
                        classNames.getOrDefault(st.getClassId(), "-"),
                        st.getPhone() == null || st.getPhone().isBlank() ? "-" : st.getPhone(),
                        Dates.formatDate(st.getEnrollmentDate()),
                        formatStatus(st.getStatus())
                });
            }
            tablePanel.setRows(rows);
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "读取学生列表失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "加载学生列表异常", ex);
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

    private Student getSelectedStudent() {
        int modelRow = tablePanel.getSelectedModelRow();
        if (modelRow < 0 || modelRow >= currentStudents.size()) {
            JOptionPane.showMessageDialog(this, "请先在表格中选择一名学生。", "提示", JOptionPane.INFORMATION_MESSAGE);
            return null;
        }
        return currentStudents.get(modelRow);
    }

    private void openStudentDialog(Student existing) {
        Frame owner = (Frame) SwingUtilities.getWindowAncestor(this);
        new StudentDialog(owner, studentService, currentClasses, classStudentCounts, existing,
                () -> notifier.publish(DataChangeTopic.STUDENT)).setVisible(true);
    }

    private void editSelected() {
        Student selected = getSelectedStudent();
        if (selected != null) {
            openStudentDialog(selected);
        }
    }

    private void transferSelected() {
        Student selected = getSelectedStudent();
        if (selected == null) {
            return;
        }
        List<SchoolClass> candidates = new ArrayList<>();
        for (SchoolClass sc : currentClasses) {
            if (sc.canAcceptStudent() && sc.getId() != selected.getClassId()) {
                candidates.add(sc);
            }
        }
        Frame owner = (Frame) SwingUtilities.getWindowAncestor(this);
        String currentClassName = classNamesById.getOrDefault(selected.getClassId(), "-");
        new TransferStudentDialog(
                owner, studentService, selected, currentClassName, candidates, classStudentCounts,
                () -> notifier.publish(DataChangeTopic.STUDENT)).setVisible(true);
    }

    private void changeStatusSelected() {
        Student selected = getSelectedStudent();
        if (selected == null) {
            return;
        }
        StudentStatus[] options = StudentStatus.values();
        StudentStatus chosen = (StudentStatus) JOptionPane.showInputDialog(
                this,
                "请选择学生【" + selected.getStudentNo() + " " + selected.getName() + "】的新学籍状态：",
                "变更学籍状态",
                JOptionPane.QUESTION_MESSAGE,
                null,
                options,
                selected.getStatus());
        if (chosen == null || chosen == selected.getStatus()) {
            return;
        }
        ValidationSupport.clearBanner(bannerLabel);
        try {
            studentService.changeStatus(selected.getId(), chosen);
            notifier.publish(DataChangeTopic.STUDENT);
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "更新学籍状态失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "变更学籍状态异常", ex);
        }
    }

    private void deleteSelected() {
        Student selected = getSelectedStudent();
        if (selected == null) {
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "确定要删除学生【" + selected.getStudentNo() + " " + selected.getName() + "】吗？\n"
                        + "注意：该生名下的历史成绩将随事务一并级联删除。",
                "确认删除学生",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        ValidationSupport.clearBanner(bannerLabel);
        try {
            studentService.delete(selected.getId());
            notifier.publish(DataChangeTopic.STUDENT);
            notifier.publish(DataChangeTopic.SCORE);
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "删除学生失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "删除学生异常", ex);
        }
    }

    private static String formatGender(Gender gender) {
        if (gender == null) {
            return "-";
        }
        return switch (gender) {
            case MALE -> "男";
            case FEMALE -> "女";
            case OTHER -> "其他";
            case UNKNOWN -> "未知";
        };
    }

    private static String formatStatus(StudentStatus status) {
        if (status == null) {
            return "-";
        }
        return switch (status) {
            case ACTIVE -> "在读 (ACTIVE)";
            case SUSPENDED -> "休学 (SUSPENDED)";
            case GRADUATED -> "已毕业 (GRADUATED)";
        };
    }

    private record ClassFilterItem(Long classId, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    private record StatusFilterItem(StudentStatus status, String label) {
        @Override
        public String toString() {
            return label;
        }
    }
}
