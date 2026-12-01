package com.pdc.learning.ui.gui.panel;

import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.exception.DataAccessException;
import com.pdc.learning.model.Employee;
import com.pdc.learning.model.SchoolClass;
import com.pdc.learning.model.enums.ClassStatus;
import com.pdc.learning.service.ClassService;
import com.pdc.learning.service.EmployeeService;
import com.pdc.learning.service.StudentService;
import com.pdc.learning.ui.gui.ThemeSupport;
import com.pdc.learning.ui.gui.component.FilterableTablePanel;
import com.pdc.learning.ui.gui.component.ValidationSupport;
import com.pdc.learning.ui.gui.dialog.ClassDialog;
import com.pdc.learning.ui.gui.event.DataChangeListener;
import com.pdc.learning.ui.gui.event.DataChangeNotifier;
import com.pdc.learning.ui.gui.event.DataChangeTopic;
import com.pdc.learning.util.Dates;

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
 * UC-07 / UC-07a / UC-14 班级管理面板：管理员完整 CRUD 与状态推进；教师只读查看本人任课班级。
 */
public class ClassPanel extends JPanel {

    private final ClassService classService;
    private final StudentService studentService;
    private final EmployeeService employeeService;
    private final DataChangeNotifier notifier;
    private final boolean readOnly;

    private final JLabel bannerLabel = new JLabel();
    private final FilterableTablePanel tablePanel = new FilterableTablePanel(
            "按班级编号、名称或班主任搜索...",
            "班级编号", "班级名称", "班主任", "开班日期", "结业日期", "人数/容量", "状态");
    private final JComboBox<StatusFilterItem> statusFilterCombo = new JComboBox<>();
    private List<SchoolClass> currentClasses = List.of();

    public ClassPanel(ClassService classService,
                      StudentService studentService,
                      EmployeeService employeeService,
                      DataChangeNotifier notifier,
                      boolean readOnly) {
        this.classService = Objects.requireNonNull(classService, "classService");
        this.studentService = Objects.requireNonNull(studentService, "studentService");
        this.employeeService = Objects.requireNonNull(employeeService, "employeeService");
        this.notifier = Objects.requireNonNull(notifier, "notifier");
        this.readOnly = readOnly;
        initUi();

        DataChangeListener listener = topic -> reload();
        notifier.subscribe(DataChangeTopic.SCHOOL_CLASS, listener);
        notifier.subscribe(DataChangeTopic.STUDENT, listener);
        notifier.subscribe(DataChangeTopic.EMPLOYEE, listener);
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
        JLabel title = new JLabel(readOnly ? "我的任课班级（只读）" : "班级管理与筛选");
        title.setFont(ThemeSupport.FONT_TITLE);
        title.setForeground(ThemeSupport.TEXT_PRIMARY);
        JLabel subtitle = new JLabel(readOnly
                ? "UC-14 我的教学：系统自动过滤仅展示本人担任教学任务的班级与在读人数。"
                : "UC-07 / UC-07a：管理班级容量、开结班周期与班主任指派，支持 PLANNED → ACTIVE → FINISHED 状态推进。");
        subtitle.setFont(ThemeSupport.FONT_SMALL);
        subtitle.setForeground(ThemeSupport.TEXT_MUTED);
        titleBox.add(title, BorderLayout.NORTH);
        titleBox.add(subtitle, BorderLayout.SOUTH);

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        toolbar.setOpaque(false);
        if (!readOnly) {
            JButton addBtn = new JButton("新增班级");
            ThemeSupport.stylePrimaryButton(addBtn);
            addBtn.addActionListener(e -> openDialog(null));

            JButton editBtn = new JButton("编辑");
            ThemeSupport.styleSecondaryButton(editBtn);
            editBtn.addActionListener(e -> editSelected());

            JButton advanceBtn = new JButton("推进状态");
            ThemeSupport.styleSecondaryButton(advanceBtn);
            advanceBtn.addActionListener(e -> advanceStatusSelected());

            JButton deleteBtn = new JButton("删除");
            ThemeSupport.styleDangerButton(deleteBtn);
            deleteBtn.addActionListener(e -> deleteSelected());

            toolbar.add(addBtn);
            toolbar.add(editBtn);
            toolbar.add(advanceBtn);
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

        statusFilterCombo.addItem(new StatusFilterItem(null, "全部状态"));
        statusFilterCombo.addItem(new StatusFilterItem(ClassStatus.PLANNED, "筹备中 (PLANNED)"));
        statusFilterCombo.addItem(new StatusFilterItem(ClassStatus.ACTIVE, "开班中 (ACTIVE)"));
        statusFilterCombo.addItem(new StatusFilterItem(ClassStatus.FINISHED, "已结业 (FINISHED)"));
        statusFilterCombo.addActionListener(e -> tablePanel.refreshFilter());

        tablePanel.addFilterControl(statusFilterCombo);
        tablePanel.setCustomRowPredicate(this::matchesFilter);
        tablePanel.setColumnWidths(110, 140, 100, 100, 100, 90, 120);

        if (!readOnly) {
            tablePanel.addDoubleClickListener(row -> {
                if (row >= 0 && row < currentClasses.size()) {
                    openDialog(currentClasses.get(row));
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
        if (modelRow < 0 || modelRow >= currentClasses.size()) {
            return false;
        }
        StatusFilterItem item = (StatusFilterItem) statusFilterCombo.getSelectedItem();
        if (item == null || item.status() == null) {
            return true;
        }
        return currentClasses.get(modelRow).getStatus() == item.status();
    }

    public final void reload() {
        ValidationSupport.clearBanner(bannerLabel);
        try {
            Map<Long, String> teacherNames = new HashMap<>();
            for (Employee emp : employeeService.search(null, null, null, null)) {
                teacherNames.put(emp.getId(), emp.getName());
            }

            List<SchoolClass> classes = classService.list();
            this.currentClasses = classes;
            List<Object[]> rows = new ArrayList<>(classes.size());
            for (SchoolClass schoolClass : classes) {
                int studentCount = studentService.listByClass(schoolClass.getId()).size();
                String headName = schoolClass.getHeadTeacherId() == null
                        ? "-"
                        : teacherNames.getOrDefault(schoolClass.getHeadTeacherId(), "-");
                rows.add(new Object[]{
                        schoolClass.getCode(),
                        schoolClass.getName(),
                        headName,
                        Dates.formatDate(schoolClass.getStartDate()),
                        Dates.formatDate(schoolClass.getEndDate()),
                        studentCount + " / " + schoolClass.getCapacity(),
                        formatStatus(schoolClass.getStatus())
                });
            }
            tablePanel.setRows(rows);
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "读取班级列表失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "加载班级列表异常", ex);
        }
    }

    private SchoolClass getSelectedClass() {
        int modelRow = tablePanel.getSelectedModelRow();
        if (modelRow < 0 || modelRow >= currentClasses.size()) {
            JOptionPane.showMessageDialog(this, "请先在表格中选择一个班级。", "提示", JOptionPane.INFORMATION_MESSAGE);
            return null;
        }
        return currentClasses.get(modelRow);
    }

    private void openDialog(SchoolClass existing) {
        Frame owner = (Frame) SwingUtilities.getWindowAncestor(this);
        List<Employee> teachers = employeeService.listTeachers();
        new ClassDialog(owner, classService, teachers, existing,
                () -> notifier.publish(DataChangeTopic.SCHOOL_CLASS)).setVisible(true);
    }

    private void editSelected() {
        SchoolClass selected = getSelectedClass();
        if (selected != null) {
            openDialog(selected);
        }
    }

    private void advanceStatusSelected() {
        SchoolClass selected = getSelectedClass();
        if (selected == null) {
            return;
        }
        ClassStatus next;
        if (selected.getStatus() == ClassStatus.PLANNED) {
            next = ClassStatus.ACTIVE;
        } else if (selected.getStatus() == ClassStatus.ACTIVE) {
            next = ClassStatus.FINISHED;
        } else {
            JOptionPane.showMessageDialog(
                    this,
                    "班级【" + selected.getName() + "】已处于 FINISHED 状态，无法继续推进。",
                    "提示",
                    JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "确定将班级【" + selected.getCode() + " " + selected.getName()
                        + "】状态由 " + selected.getStatus() + " 推进至 " + next + " 吗？",
                "确认推进班级状态",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        ValidationSupport.clearBanner(bannerLabel);
        try {
            classService.changeStatus(selected.getId(), next);
            notifier.publish(DataChangeTopic.SCHOOL_CLASS);
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "更新班级状态失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "推进状态异常", ex);
        }
    }

    private void deleteSelected() {
        SchoolClass selected = getSelectedClass();
        if (selected == null) {
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "确定要删除班级【" + selected.getCode() + " " + selected.getName() + "】吗？",
                "确认删除班级",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        ValidationSupport.clearBanner(bannerLabel);
        try {
            classService.delete(selected.getId());
            notifier.publish(DataChangeTopic.SCHOOL_CLASS);
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "删除班级失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "删除班级异常", ex);
        }
    }

    private static String formatStatus(ClassStatus status) {
        if (status == null) {
            return "-";
        }
        return switch (status) {
            case PLANNED -> "筹备中 (PLANNED)";
            case ACTIVE -> "开班中 (ACTIVE)";
            case FINISHED -> "已结业 (FINISHED)";
        };
    }

    private record StatusFilterItem(ClassStatus status, String label) {
        @Override
        public String toString() {
            return label;
        }
    }
}
