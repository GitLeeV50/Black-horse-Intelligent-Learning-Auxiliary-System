package com.pdc.learning.ui.gui.dialog;

import com.formdev.flatlaf.FlatClientProperties;
import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.exception.DataAccessException;
import com.pdc.learning.model.Department;
import com.pdc.learning.model.Employee;
import com.pdc.learning.model.enums.Gender;
import com.pdc.learning.model.enums.Role;
import com.pdc.learning.service.EmployeeService;
import com.pdc.learning.ui.gui.ThemeSupport;
import com.pdc.learning.ui.gui.component.ValidationSupport;
import com.pdc.learning.util.Dates;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.KeyEvent;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * UC-05 新增与编辑员工模态对话框（编辑时不修改密码与入职日期）。
 */
public class EmployeeDialog extends JDialog {

    private static final int MIN_PASSWORD_LENGTH = 6;

    private final EmployeeService employeeService;
    private final List<Department> departments;
    private final Employee existing;
    private final Runnable onSaved;

    private final JLabel bannerLabel = new JLabel();
    private final JTextField usernameField = new JTextField(22);
    private final JPasswordField passwordField = new JPasswordField(22);
    private final JTextField nameField = new JTextField(22);
    private final JComboBox<Gender> genderCombo = new JComboBox<>(Gender.values());
    private final JTextField phoneField = new JTextField(22);
    private final JTextField emailField = new JTextField(22);
    private final JComboBox<DepartmentItem> departmentCombo = new JComboBox<>();
    private final JComboBox<Role> roleCombo = new JComboBox<>(new Role[]{Role.ADMIN, Role.TEACHER});
    private final JTextField hireDateField = new JTextField(22);

    private final JLabel usernameErrorLabel = createInlineErrorLabel();
    private final JLabel passwordErrorLabel = createInlineErrorLabel();
    private final JLabel nameErrorLabel = createInlineErrorLabel();
    private final JLabel departmentErrorLabel = createInlineErrorLabel();
    private final JLabel hireDateErrorLabel = createInlineErrorLabel();

    public EmployeeDialog(Frame owner,
                          EmployeeService employeeService,
                          List<Department> departments,
                          Employee existing,
                          Runnable onSaved) {
        super(owner, existing == null ? "新增员工" : "编辑员工", true);
        this.employeeService = Objects.requireNonNull(employeeService, "employeeService");
        this.departments = Objects.requireNonNull(departments, "departments");
        this.existing = existing;
        this.onSaved = Objects.requireNonNull(onSaved, "onSaved");
        initUi();
        populateFields();
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    private void initUi() {
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        getRootPane().registerKeyboardAction(
                e -> dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(ThemeSupport.BG_CARD);
        root.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));

        bannerLabel.setVisible(false);

        JPanel header = new JPanel(new BorderLayout(0, 8));
        header.setOpaque(false);
        JLabel title = new JLabel(existing == null ? "填写新员工档案与初始账号" : "修改员工资料、部门与角色");
        title.setFont(ThemeSupport.FONT_SECTION);
        title.setForeground(ThemeSupport.TEXT_PRIMARY);
        header.add(title, BorderLayout.NORTH);
        header.add(bannerLabel, BorderLayout.CENTER);

        usernameField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "3-20位字母/数字/下划线");
        passwordField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "至少 6 位字符");
        passwordField.putClientProperty(FlatClientProperties.STYLE, "showRevealButton:true");
        nameField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "请输入员工姓名");
        phoneField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "选填，如 13800000001");
        emailField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "选填，如 teacher@example.com");
        hireDateField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "格式 yyyy-MM-dd");

        genderCombo.setRenderer((list, value, index, isSelected, cellHasFocus) ->
                renderComboLabel(list, formatGender(value), isSelected));
        roleCombo.setRenderer((list, value, index, isSelected, cellHasFocus) ->
                renderComboLabel(list, formatRole(value), isSelected));

        DefaultComboBoxModel<DepartmentItem> deptModel = new DefaultComboBoxModel<>();
        for (Department dept : departments) {
            deptModel.addElement(new DepartmentItem(dept.getId(), dept.getName()));
        }
        departmentCombo.setModel(deptModel);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        int row = 0;
        addRow(form, row++, "用户名*：", usernameField, usernameErrorLabel);
        if (existing == null) {
            addRow(form, row++, "初始密码*：", passwordField, passwordErrorLabel);
        }
        addRow(form, row++, "姓名*：", nameField, nameErrorLabel);
        addRow(form, row++, "性别：", genderCombo, null);
        addRow(form, row++, "手机号：", phoneField, null);
        addRow(form, row++, "邮箱：", emailField, null);
        addRow(form, row++, "所属部门*：", departmentCombo, departmentErrorLabel);
        addRow(form, row++, "系统角色*：", roleCombo, null);
        if (existing == null) {
            addRow(form, row, "入职日期*：", hireDateField, hireDateErrorLabel);
        }

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton cancelBtn = new JButton("取消");
        ThemeSupport.styleSecondaryButton(cancelBtn);
        cancelBtn.addActionListener(e -> dispose());

        JButton saveBtn = new JButton("保存");
        ThemeSupport.stylePrimaryButton(saveBtn);
        saveBtn.addActionListener(e -> handleSubmit());
        getRootPane().setDefaultButton(saveBtn);

        actions.add(cancelBtn);
        actions.add(saveBtn);

        root.add(header, BorderLayout.NORTH);
        root.add(form, BorderLayout.CENTER);
        root.add(actions, BorderLayout.SOUTH);
        setContentPane(root);
    }

    private void populateFields() {
        if (existing == null) {
            genderCombo.setSelectedItem(Gender.UNKNOWN);
            roleCombo.setSelectedItem(Role.TEACHER);
            hireDateField.setText(Dates.formatDate(LocalDate.now()));
            return;
        }
        usernameField.setText(existing.getUsername());
        nameField.setText(existing.getName());
        genderCombo.setSelectedItem(existing.getGender() != null ? existing.getGender() : Gender.UNKNOWN);
        phoneField.setText(existing.getPhone() == null ? "" : existing.getPhone());
        emailField.setText(existing.getEmail() == null ? "" : existing.getEmail());
        roleCombo.setSelectedItem(existing.getRole() != null ? existing.getRole() : Role.TEACHER);
        for (int i = 0; i < departmentCombo.getItemCount(); i++) {
            DepartmentItem item = departmentCombo.getItemAt(i);
            if (item.id() == existing.getDepartmentId()) {
                departmentCombo.setSelectedIndex(i);
                break;
            }
        }
    }

    private void addRow(JPanel form, int rowIndex, String labelText, JComponent input, JLabel errorLabel) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = rowIndex * 2;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(4, 0, 2, 12);
        JLabel label = new JLabel(labelText);
        label.setFont(ThemeSupport.FONT_BODY);
        label.setForeground(ThemeSupport.TEXT_PRIMARY);
        form.add(label, gbc);

        gbc = new GridBagConstraints();
        gbc.gridx = 1;
        gbc.gridy = rowIndex * 2;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.insets = new Insets(4, 0, 2, 0);
        form.add(input, gbc);

        if (errorLabel != null) {
            gbc = new GridBagConstraints();
            gbc.gridx = 1;
            gbc.gridy = rowIndex * 2 + 1;
            gbc.anchor = GridBagConstraints.WEST;
            gbc.insets = new Insets(0, 2, 4, 0);
            form.add(errorLabel, gbc);
        }
    }

    private void handleSubmit() {
        ValidationSupport.clearBanner(bannerLabel);
        ValidationSupport.ValidationSession validation = ValidationSupport.newSession();

        String username = validation.requireNonBlank(usernameField, usernameErrorLabel, "请输入用户名");
        String rawPassword = existing == null
                ? validation.requirePasswordMinLength(
                        passwordField, passwordErrorLabel, MIN_PASSWORD_LENGTH,
                        "请输入初始密码", "初始密码至少为 6 位字符")
                : null;
        String name = validation.requireNonBlank(nameField, nameErrorLabel, "请输入员工姓名");
        DepartmentItem deptItem = validation.requireSelected(
                departmentCombo, departmentErrorLabel, "请先创建并选择所属部门");

        LocalDate hireDate = null;
        if (existing == null) {
            String dateText = validation.requireNonBlank(
                    hireDateField, hireDateErrorLabel, "请输入入职日期（yyyy-MM-dd）");
            if (dateText != null) {
                try {
                    hireDate = Dates.parseDate(dateText);
                    validation.clear(hireDateField, hireDateErrorLabel);
                } catch (BusinessException ex) {
                    validation.fail(hireDateField, hireDateErrorLabel, ex.getMessage());
                }
            }
        }

        if (!validation.isValid()) {
            validation.focusFirstInvalid();
            pack();
            return;
        }

        Gender gender = (Gender) genderCombo.getSelectedItem();
        Role role = (Role) roleCombo.getSelectedItem();
        String phone = phoneField.getText();
        String email = emailField.getText();

        try {
            if (existing == null) {
                employeeService.create(
                        username, rawPassword, name, gender, phone, email,
                        deptItem.id(), role, hireDate);
            } else {
                employeeService.update(
                        existing.getId(), username, name, gender, phone, email,
                        deptItem.id(), role);
            }
            onSaved.run();
            dispose();
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
            pack();
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "数据库保存失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "保存员工失败", ex);
        }
    }

    private static Component renderComboLabel(javax.swing.JList<?> list, String text, boolean isSelected) {
        JLabel label = new JLabel(text);
        label.setOpaque(true);
        label.setFont(ThemeSupport.FONT_BODY);
        label.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        if (isSelected) {
            label.setBackground(list.getSelectionBackground());
            label.setForeground(list.getSelectionForeground());
        } else {
            label.setBackground(list.getBackground());
            label.setForeground(list.getForeground());
        }
        return label;
    }

    private static String formatGender(Gender gender) {
        if (gender == null) {
            return "";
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
            return "";
        }
        return role == Role.ADMIN ? "管理员 (ADMIN)" : "教师 (TEACHER)";
    }

    private static JLabel createInlineErrorLabel() {
        JLabel label = new JLabel(" ");
        label.setFont(ThemeSupport.FONT_SMALL);
        label.setForeground(ThemeSupport.DANGER);
        label.setVisible(false);
        return label;
    }

    private record DepartmentItem(long id, String name) {
        @Override
        public String toString() {
            return name;
        }
    }
}
