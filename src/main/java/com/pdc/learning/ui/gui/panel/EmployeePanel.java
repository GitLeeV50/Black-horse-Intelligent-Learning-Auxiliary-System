package com.pdc.learning.ui.gui.panel;

import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.exception.DataAccessException;
import com.pdc.learning.model.Department;
import com.pdc.learning.model.Employee;
import com.pdc.learning.model.enums.EmployeeStatus;
import com.pdc.learning.model.enums.Gender;
import com.pdc.learning.model.enums.Role;
import com.pdc.learning.service.DepartmentService;
import com.pdc.learning.service.EmployeeService;
import com.pdc.learning.ui.gui.ThemeSupport;
import com.pdc.learning.ui.gui.component.FilterableTablePanel;
import com.pdc.learning.ui.gui.component.ValidationSupport;
import com.pdc.learning.ui.gui.dialog.EmployeeDialog;
import com.pdc.learning.ui.gui.dialog.ResetPasswordDialog;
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
 * UC-05 / UC-05a 员工与账号管理面板：支持多条件筛选、CRUD、启停切换与重置密码（不显示密码哈希与盐）。
 */
public class EmployeePanel extends JPanel {

    private final EmployeeService employeeService;
    private final DepartmentService departmentService;
    private final DataChangeNotifier notifier;

    private final JLabel bannerLabel = new JLabel();
    private final FilterableTablePanel tablePanel = new FilterableTablePanel(
            "按用户名、姓名或联系方式搜索...",
            "用户名", "姓名", "性别", "所属部门", "角色", "状态", "手机号", "邮箱", "入职日期");

    private final JComboBox<DepartmentFilterItem> deptFilterCombo = new JComboBox<>();
    private final JComboBox<RoleFilterItem> roleFilterCombo = new JComboBox<>();
    private final JComboBox<StatusFilterItem> statusFilterCombo = new JComboBox<>();

    private List<Department> currentDepartments = List.of();
    private List<Employee> currentEmployees = List.of();
    private boolean updatingFilters = false;

    public EmployeePanel(EmployeeService employeeService,
                         DepartmentService departmentService,
                         DataChangeNotifier notifier) {
        this.employeeService = Objects.requireNonNull(employeeService, "employeeService");
        this.departmentService = Objects.requireNonNull(departmentService, "departmentService");
        this.notifier = Objects.requireNonNull(notifier, "notifier");
        initUi();

        DataChangeListener listener = topic -> reload();
        notifier.subscribe(DataChangeTopic.EMPLOYEE, listener);
        notifier.subscribe(DataChangeTopic.DEPARTMENT, listener);
        reload();
    }

    private void initUi() {
        setLayout(new BorderLayout(0, 12));
        setOpaque(false);

        JPanel header = new JPanel(new BorderLayout(8, 8));
        header.setOpaque(false);

        JPanel titleBox = new JPanel(new BorderLayout(0, 4));
        titleBox.setOpaque(false);
        JLabel title = new JLabel("员工与账号管理");
        title.setFont(ThemeSupport.FONT_TITLE);
        title.setForeground(ThemeSupport.TEXT_PRIMARY);
        JLabel subtitle = new JLabel("UC-05 / UC-05a：管理系统管理员与教师档案、启停状态及密码重置（受末位管理员与任课引用规则保护）。");
        subtitle.setFont(ThemeSupport.FONT_SMALL);
        subtitle.setForeground(ThemeSupport.TEXT_MUTED);
        titleBox.add(title, BorderLayout.NORTH);
        titleBox.add(subtitle, BorderLayout.SOUTH);

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        toolbar.setOpaque(false);

        JButton addBtn = new JButton("新增员工");
        ThemeSupport.stylePrimaryButton(addBtn);
        addBtn.addActionListener(e -> openEmployeeDialog(null));

        JButton editBtn = new JButton("编辑");
        ThemeSupport.styleSecondaryButton(editBtn);
        editBtn.addActionListener(e -> editSelected());

        JButton toggleStatusBtn = new JButton("启用/禁用");
        ThemeSupport.styleSecondaryButton(toggleStatusBtn);
        toggleStatusBtn.addActionListener(e -> toggleStatusSelected());

        JButton resetPwdBtn = new JButton("重置密码");
        ThemeSupport.styleSecondaryButton(resetPwdBtn);
        resetPwdBtn.addActionListener(e -> resetPasswordSelected());

        JButton deleteBtn = new JButton("删除");
        ThemeSupport.styleDangerButton(deleteBtn);
        deleteBtn.addActionListener(e -> deleteSelected());

        JButton refreshBtn = new JButton("刷新");
        ThemeSupport.styleSecondaryButton(refreshBtn);
        refreshBtn.addActionListener(e -> reload());

        toolbar.add(addBtn);
        toolbar.add(editBtn);
        toolbar.add(toggleStatusBtn);
        toolbar.add(resetPwdBtn);
        toolbar.add(deleteBtn);
        toolbar.add(refreshBtn);

        bannerLabel.setVisible(false);
        header.add(titleBox, BorderLayout.CENTER);
        header.add(toolbar, BorderLayout.EAST);
        header.add(bannerLabel, BorderLayout.SOUTH);

        initFilterControls();
        tablePanel.setColumnWidths(90, 90, 65, 130, 85, 85, 110, 160, 100);
        tablePanel.addDoubleClickListener(row -> {
            if (row >= 0 && row < currentEmployees.size()) {
                openEmployeeDialog(currentEmployees.get(row));
            }
        });

        JPanel card = ThemeSupport.createCardPanel(16);
        card.setLayout(new BorderLayout());
        card.add(tablePanel, BorderLayout.CENTER);

        add(header, BorderLayout.NORTH);
        add(card, BorderLayout.CENTER);
    }

    private void initFilterControls() {
        roleFilterCombo.addItem(new RoleFilterItem(null, "全部角色"));
        roleFilterCombo.addItem(new RoleFilterItem(Role.ADMIN, "管理员"));
        roleFilterCombo.addItem(new RoleFilterItem(Role.TEACHER, "教师"));

        statusFilterCombo.addItem(new StatusFilterItem(null, "全部状态"));
        statusFilterCombo.addItem(new StatusFilterItem(EmployeeStatus.ACTIVE, "启用"));
        statusFilterCombo.addItem(new StatusFilterItem(EmployeeStatus.DISABLED, "禁用"));

        deptFilterCombo.addActionListener(e -> applyFilters());
        roleFilterCombo.addActionListener(e -> applyFilters());
        statusFilterCombo.addActionListener(e -> applyFilters());

        tablePanel.addFilterControl(deptFilterCombo);
        tablePanel.addFilterControl(roleFilterCombo);
        tablePanel.addFilterControl(statusFilterCombo);

        tablePanel.setCustomRowPredicate(this::matchesFilters);
    }

    private boolean matchesFilters(int modelRow) {
        if (modelRow < 0 || modelRow >= currentEmployees.size()) {
            return false;
        }
        Employee emp = currentEmployees.get(modelRow);
        DepartmentFilterItem deptItem = (DepartmentFilterItem) deptFilterCombo.getSelectedItem();
        if (deptItem != null && deptItem.id() != null && emp.getDepartmentId() != deptItem.id()) {
            return false;
        }
        RoleFilterItem roleItem = (RoleFilterItem) roleFilterCombo.getSelectedItem();
        if (roleItem != null && roleItem.role() != null && emp.getRole() != roleItem.role()) {
            return false;
        }
        StatusFilterItem statusItem = (StatusFilterItem) statusFilterCombo.getSelectedItem();
        return statusItem == null || statusItem.status() == null || emp.getStatus() == statusItem.status();
    }

    private void applyFilters() {
        if (!updatingFilters) {
            tablePanel.refreshFilter();
        }
    }

    public final void reload() {
        ValidationSupport.clearBanner(bannerLabel);
        try {
            List<Department> departments = departmentService.list();
            this.currentDepartments = departments;
            Map<Long, String> deptNames = new HashMap<>();
            for (Department dept : departments) {
                deptNames.put(dept.getId(), dept.getName());
            }
            refreshDepartmentFilter(departments);

            List<Employee> employees = employeeService.search(null, null, null, null);
            this.currentEmployees = employees;
            List<Object[]> rows = new ArrayList<>(employees.size());
            for (Employee emp : employees) {
                rows.add(new Object[]{
                        emp.getUsername(),
                        emp.getName(),
                        formatGender(emp.getGender()),
                        deptNames.getOrDefault(emp.getDepartmentId(), "-"),
                        formatRole(emp.getRole()),
                        formatStatus(emp.getStatus()),
                        textOrDash(emp.getPhone()),
                        textOrDash(emp.getEmail()),
                        Dates.formatDate(emp.getHireDate())
                });
            }
            tablePanel.setRows(rows);
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "读取员工列表失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "加载员工列表异常", ex);
        }
    }

    private void refreshDepartmentFilter(List<Department> departments) {
        updatingFilters = true;
        try {
            DepartmentFilterItem prev = (DepartmentFilterItem) deptFilterCombo.getSelectedItem();
            Long selectedId = prev == null ? null : prev.id();
            DefaultComboBoxModel<DepartmentFilterItem> model = new DefaultComboBoxModel<>();
            model.addElement(new DepartmentFilterItem(null, "全部部门"));
            int selectedIndex = 0;
            for (int i = 0; i < departments.size(); i++) {
                Department dept = departments.get(i);
                model.addElement(new DepartmentFilterItem(dept.getId(), dept.getName()));
                if (selectedId != null && selectedId.equals(dept.getId())) {
                    selectedIndex = i + 1;
                }
            }
            deptFilterCombo.setModel(model);
            deptFilterCombo.setSelectedIndex(selectedIndex);
        } finally {
            updatingFilters = false;
        }
    }

    private Employee getSelectedEmployee() {
        int modelRow = tablePanel.getSelectedModelRow();
        if (modelRow < 0 || modelRow >= currentEmployees.size()) {
            JOptionPane.showMessageDialog(this, "请先在表格中选择一名员工。", "提示", JOptionPane.INFORMATION_MESSAGE);
            return null;
        }
        return currentEmployees.get(modelRow);
    }

    private void openEmployeeDialog(Employee existing) {
        Frame owner = (Frame) SwingUtilities.getWindowAncestor(this);
        new EmployeeDialog(owner, employeeService, currentDepartments, existing,
                () -> notifier.publish(DataChangeTopic.EMPLOYEE)).setVisible(true);
    }

    private void editSelected() {
        Employee selected = getSelectedEmployee();
        if (selected != null) {
            openEmployeeDialog(selected);
        }
    }

    private void toggleStatusSelected() {
        Employee selected = getSelectedEmployee();
        if (selected == null) {
            return;
        }
        EmployeeStatus nextStatus = selected.isActive() ? EmployeeStatus.DISABLED : EmployeeStatus.ACTIVE;
        String actionText = nextStatus == EmployeeStatus.DISABLED ? "禁用" : "启用";
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "确定要" + actionText + "账号【" + selected.getName() + "（" + selected.getUsername() + "）】吗？",
                "确认变更状态",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        ValidationSupport.clearBanner(bannerLabel);
        try {
            employeeService.changeStatus(selected.getId(), nextStatus);
            notifier.publish(DataChangeTopic.EMPLOYEE);
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "更新状态失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "变更状态异常", ex);
        }
    }

    private void resetPasswordSelected() {
        Employee selected = getSelectedEmployee();
        if (selected == null) {
            return;
        }
        Frame owner = (Frame) SwingUtilities.getWindowAncestor(this);
        new ResetPasswordDialog(owner, employeeService, selected,
                () -> notifier.publish(DataChangeTopic.EMPLOYEE)).setVisible(true);
    }

    private void deleteSelected() {
        Employee selected = getSelectedEmployee();
        if (selected == null) {
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "确定要删除员工【" + selected.getName() + "（" + selected.getUsername() + "）】吗？",
                "确认删除员工",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        ValidationSupport.clearBanner(bannerLabel);
        try {
            employeeService.delete(selected.getId());
            notifier.publish(DataChangeTopic.EMPLOYEE);
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "删除员工失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "删除员工异常", ex);
        }
    }

    private static String textOrDash(String text) {
        return text == null || text.isBlank() ? "-" : text;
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

    private static String formatRole(Role role) {
        if (role == null) {
            return "-";
        }
        return role == Role.ADMIN ? "管理员" : "教师";
    }

    private static String formatStatus(EmployeeStatus status) {
        if (status == null) {
            return "-";
        }
        return status == EmployeeStatus.ACTIVE ? "启用" : "禁用";
    }

    private record DepartmentFilterItem(Long id, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    private record RoleFilterItem(Role role, String label) {
        @Override
        public String toString() {
            return label;
        }
    }

    private record StatusFilterItem(EmployeeStatus status, String label) {
        @Override
        public String toString() {
            return label;
        }
    }
}
