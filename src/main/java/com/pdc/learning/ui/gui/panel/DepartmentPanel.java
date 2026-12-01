package com.pdc.learning.ui.gui.panel;

import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.exception.DataAccessException;
import com.pdc.learning.model.Department;
import com.pdc.learning.service.DepartmentService;
import com.pdc.learning.ui.gui.ThemeSupport;
import com.pdc.learning.ui.gui.component.FilterableTablePanel;
import com.pdc.learning.ui.gui.component.ValidationSupport;
import com.pdc.learning.ui.gui.dialog.DepartmentDialog;
import com.pdc.learning.ui.gui.event.DataChangeListener;
import com.pdc.learning.ui.gui.event.DataChangeNotifier;
import com.pdc.learning.ui.gui.event.DataChangeTopic;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * UC-04 / UC-04a 部门管理面板：支持部门 CRUD、员工人数统计与实时搜索排序。
 */
public class DepartmentPanel extends JPanel {

    private final DepartmentService departmentService;
    private final DataChangeNotifier notifier;

    private final JLabel bannerLabel = new JLabel();
    private final FilterableTablePanel tablePanel = new FilterableTablePanel(
            "按部门名称或描述搜索...", "ID", "部门名称", "员工人数", "部门描述");
    private List<Department> currentItems = List.of();

    public DepartmentPanel(DepartmentService departmentService, DataChangeNotifier notifier) {
        this.departmentService = Objects.requireNonNull(departmentService, "departmentService");
        this.notifier = Objects.requireNonNull(notifier, "notifier");
        initUi();

        DataChangeListener listener = topic -> reload();
        notifier.subscribe(DataChangeTopic.DEPARTMENT, listener);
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
        JLabel title = new JLabel("部门管理");
        title.setFont(ThemeSupport.FONT_TITLE);
        title.setForeground(ThemeSupport.TEXT_PRIMARY);
        JLabel subtitle = new JLabel("UC-04 / UC-04a：维护学校院系或教学部门；部门下仍有员工时将阻止删除。");
        subtitle.setFont(ThemeSupport.FONT_SMALL);
        subtitle.setForeground(ThemeSupport.TEXT_MUTED);
        titleBox.add(title, BorderLayout.NORTH);
        titleBox.add(subtitle, BorderLayout.SOUTH);

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        toolbar.setOpaque(false);
        JButton addBtn = new JButton("新增部门");
        ThemeSupport.stylePrimaryButton(addBtn);
        addBtn.addActionListener(e -> openDialog(null));

        JButton editBtn = new JButton("编辑");
        ThemeSupport.styleSecondaryButton(editBtn);
        editBtn.addActionListener(e -> editSelected());

        JButton deleteBtn = new JButton("删除");
        ThemeSupport.styleDangerButton(deleteBtn);
        deleteBtn.addActionListener(e -> deleteSelected());

        JButton refreshBtn = new JButton("刷新");
        ThemeSupport.styleSecondaryButton(refreshBtn);
        refreshBtn.addActionListener(e -> reload());

        toolbar.add(addBtn);
        toolbar.add(editBtn);
        toolbar.add(deleteBtn);
        toolbar.add(refreshBtn);

        bannerLabel.setVisible(false);
        header.add(titleBox, BorderLayout.CENTER);
        header.add(toolbar, BorderLayout.EAST);
        header.add(bannerLabel, BorderLayout.SOUTH);

        tablePanel.setColumnWidths(60, 200, 100, 460);
        tablePanel.hideColumn(0);
        tablePanel.addDoubleClickListener(row -> {
            if (row >= 0 && row < currentItems.size()) {
                openDialog(currentItems.get(row));
            }
        });

        JPanel card = ThemeSupport.createCardPanel(16);
        card.setLayout(new BorderLayout());
        card.add(tablePanel, BorderLayout.CENTER);

        add(header, BorderLayout.NORTH);
        add(card, BorderLayout.CENTER);
    }

    public final void reload() {
        ValidationSupport.clearBanner(bannerLabel);
        try {
            List<Department> departments = departmentService.list();
            this.currentItems = departments;
            List<Object[]> rows = new ArrayList<>(departments.size());
            for (Department dept : departments) {
                long count = departmentService.employeeCount(dept.getId());
                rows.add(new Object[]{
                        dept.getId(),
                        dept.getName(),
                        count,
                        dept.getDescription() == null ? "" : dept.getDescription()
                });
            }
            tablePanel.setRows(rows);
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "读取部门列表失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "加载部门列表异常", ex);
        }
    }

    private Department getSelectedDepartment() {
        int modelRow = tablePanel.getSelectedModelRow();
        if (modelRow < 0 || modelRow >= currentItems.size()) {
            JOptionPane.showMessageDialog(this, "请先在表格中选择一个部门。", "提示", JOptionPane.INFORMATION_MESSAGE);
            return null;
        }
        return currentItems.get(modelRow);
    }

    private void openDialog(Department existing) {
        Frame owner = (Frame) SwingUtilities.getWindowAncestor(this);
        new DepartmentDialog(owner, departmentService, existing,
                () -> notifier.publish(DataChangeTopic.DEPARTMENT)).setVisible(true);
    }

    private void editSelected() {
        Department selected = getSelectedDepartment();
        if (selected != null) {
            openDialog(selected);
        }
    }

    private void deleteSelected() {
        Department selected = getSelectedDepartment();
        if (selected == null) {
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "确定要删除部门【" + selected.getName() + "】吗？",
                "确认删除部门",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        ValidationSupport.clearBanner(bannerLabel);
        try {
            departmentService.delete(selected.getId());
            notifier.publish(DataChangeTopic.DEPARTMENT);
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "删除部门失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "删除部门异常", ex);
        }
    }
}
