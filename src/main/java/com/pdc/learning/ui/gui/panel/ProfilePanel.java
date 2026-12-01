package com.pdc.learning.ui.gui.panel;

import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.exception.DataAccessException;
import com.pdc.learning.model.Department;
import com.pdc.learning.model.Employee;
import com.pdc.learning.model.enums.EmployeeStatus;
import com.pdc.learning.model.enums.Gender;
import com.pdc.learning.model.enums.Role;
import com.pdc.learning.service.AuthService;
import com.pdc.learning.service.DepartmentService;
import com.pdc.learning.service.EmployeeService;
import com.pdc.learning.ui.gui.ThemeSupport;
import com.pdc.learning.ui.gui.component.ValidationSupport;
import com.pdc.learning.ui.gui.event.DataChangeListener;
import com.pdc.learning.ui.gui.event.DataChangeNotifier;
import com.pdc.learning.ui.gui.event.DataChangeTopic;
import com.pdc.learning.util.Dates;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * UC-16 我的资料（只读面板）：展示当前登录员工的个人档案与部门归属，绝不展示密码哈希与盐值。
 */
public class ProfilePanel extends JPanel {

    private static final String[] FIELD_KEYS = {
            "用户名", "姓名", "性别", "手机号", "邮箱", "所属部门", "系统角色", "账号状态", "入职日期"
    };

    private final AuthService authService;
    private final EmployeeService employeeService;
    private final DepartmentService departmentService;
    private final JLabel bannerLabel = new JLabel();
    private final Map<String, JLabel> valueLabels = new LinkedHashMap<>();

    public ProfilePanel(AuthService authService,
                        EmployeeService employeeService,
                        DepartmentService departmentService,
                        DataChangeNotifier notifier) {
        this.authService = Objects.requireNonNull(authService, "authService");
        this.employeeService = Objects.requireNonNull(employeeService, "employeeService");
        this.departmentService = Objects.requireNonNull(departmentService, "departmentService");
        Objects.requireNonNull(notifier, "notifier");

        initUi();

        DataChangeListener refreshListener = topic -> reload();
        notifier.subscribe(DataChangeTopic.EMPLOYEE, refreshListener);
        notifier.subscribe(DataChangeTopic.DEPARTMENT, refreshListener);
        reload();
    }

    private void initUi() {
        setLayout(new BorderLayout(0, 12));
        setOpaque(false);

        JPanel header = new JPanel(new BorderLayout(8, 8));
        header.setOpaque(false);

        JPanel titleBox = new JPanel(new BorderLayout(0, 4));
        titleBox.setOpaque(false);
        JLabel title = new JLabel("我的资料（只读）");
        title.setFont(ThemeSupport.FONT_TITLE);
        title.setForeground(ThemeSupport.TEXT_PRIMARY);
        JLabel subtitle = new JLabel("UC-16 查看本人资料：如需调整姓名、部门或联系方式请联系管理员；密码可通过顶部【修改密码】自行更新。");
        subtitle.setFont(ThemeSupport.FONT_SMALL);
        subtitle.setForeground(ThemeSupport.TEXT_MUTED);
        titleBox.add(title, BorderLayout.NORTH);
        titleBox.add(subtitle, BorderLayout.SOUTH);

        JPanel actionBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        actionBox.setOpaque(false);
        JButton refreshButton = new JButton("刷新资料");
        ThemeSupport.styleSecondaryButton(refreshButton);
        refreshButton.addActionListener(e -> reload());
        actionBox.add(refreshButton);

        bannerLabel.setVisible(false);
        header.add(titleBox, BorderLayout.CENTER);
        header.add(actionBox, BorderLayout.EAST);
        header.add(bannerLabel, BorderLayout.SOUTH);

        JPanel card = ThemeSupport.createCardPanel(22);
        card.setLayout(new GridBagLayout());

        for (int i = 0; i < FIELD_KEYS.length; i++) {
            String key = FIELD_KEYS[i];
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.gridx = 0;
            gbc.gridy = i;
            gbc.anchor = GridBagConstraints.WEST;
            gbc.insets = new Insets(7, 4, 7, 24);
            JLabel keyLabel = new JLabel(key + "：");
            keyLabel.setFont(ThemeSupport.FONT_BODY_BOLD);
            keyLabel.setForeground(ThemeSupport.TEXT_SECONDARY);
            card.add(keyLabel, gbc);

            gbc = new GridBagConstraints();
            gbc.gridx = 1;
            gbc.gridy = i;
            gbc.weightx = 1.0;
            gbc.fill = GridBagConstraints.HORIZONTAL;
            gbc.anchor = GridBagConstraints.WEST;
            gbc.insets = new Insets(7, 4, 7, 4);
            JLabel valLabel = new JLabel("-");
            valLabel.setFont(ThemeSupport.FONT_BODY);
            valLabel.setForeground(ThemeSupport.TEXT_PRIMARY);
            valLabel.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, ThemeSupport.BORDER_SUBTLE));
            valueLabels.put(key, valLabel);
            card.add(valLabel, gbc);
        }

        add(header, BorderLayout.NORTH);
        add(card, BorderLayout.CENTER);
    }

    public final void reload() {
        ValidationSupport.clearBanner(bannerLabel);
        try {
            Employee current = authService.currentUser()
                    .orElseThrow(() -> new BusinessException("请先登录"));
            Employee profile = employeeService.findById(current.getId());

            valueLabels.get("用户名").setText(textOrDash(profile.getUsername()));
            valueLabels.get("姓名").setText(textOrDash(profile.getName()));
            valueLabels.get("性别").setText(formatGender(profile.getGender()));
            valueLabels.get("手机号").setText(textOrDash(profile.getPhone()));
            valueLabels.get("邮箱").setText(textOrDash(profile.getEmail()));
            valueLabels.get("所属部门").setText(resolveDepartmentName(profile.getDepartmentId()));
            valueLabels.get("系统角色").setText(formatRole(profile.getRole()));
            valueLabels.get("账号状态").setText(formatStatus(profile.getStatus()));
            valueLabels.get("入职日期").setText(Dates.formatDate(profile.getHireDate()));
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "读取资料失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "加载资料异常", ex);
        }
    }

    private String resolveDepartmentName(long departmentId) {
        return departmentService.list().stream()
                .filter(department -> department.getId() == departmentId)
                .map(Department::getName)
                .findFirst()
                .orElse("-");
    }

    private static String textOrDash(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }

    private static String formatGender(Gender gender) {
        if (gender == null) {
            return "-";
        }
        return switch (gender) {
            case MALE -> "男 (MALE)";
            case FEMALE -> "女 (FEMALE)";
            case OTHER -> "其他 (OTHER)";
            case UNKNOWN -> "未知 (UNKNOWN)";
        };
    }

    private static String formatRole(Role role) {
        if (role == null) {
            return "-";
        }
        return role == Role.ADMIN ? "管理员 (ADMIN)" : "教师 (TEACHER)";
    }

    private static String formatStatus(EmployeeStatus status) {
        if (status == null) {
            return "-";
        }
        return status == EmployeeStatus.ACTIVE ? "启用 (ACTIVE)" : "禁用 (DISABLED)";
    }
}
