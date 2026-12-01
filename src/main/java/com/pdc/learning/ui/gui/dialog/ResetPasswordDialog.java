package com.pdc.learning.ui.gui.dialog;

import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.exception.DataAccessException;
import com.pdc.learning.model.Employee;
import com.pdc.learning.service.EmployeeService;
import com.pdc.learning.ui.gui.ThemeSupport;
import com.pdc.learning.ui.gui.component.ValidationSupport;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.KeyStroke;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.KeyEvent;
import java.util.Objects;

/**
 * UC-05a 管理员重置员工登录密码模态对话框。
 */
public class ResetPasswordDialog extends JDialog {

    private static final int MIN_PASSWORD_LENGTH = 6;

    private final EmployeeService employeeService;
    private final Employee target;
    private final Runnable onSaved;

    private final JLabel bannerLabel = new JLabel();
    private final JPasswordField newPasswordField = new JPasswordField(22);
    private final JPasswordField confirmPasswordField = new JPasswordField(22);
    private final JLabel newErrorLabel = createInlineErrorLabel();
    private final JLabel confirmErrorLabel = createInlineErrorLabel();

    public ResetPasswordDialog(Frame owner,
                               EmployeeService employeeService,
                               Employee target,
                               Runnable onSaved) {
        super(owner, "重置员工密码", true);
        this.employeeService = Objects.requireNonNull(employeeService, "employeeService");
        this.target = Objects.requireNonNull(target, "target");
        this.onSaved = Objects.requireNonNull(onSaved, "onSaved");
        initUi();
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
        JLabel title = new JLabel("重置账号密码：" + target.getName() + "（" + target.getUsername() + "）");
        title.setFont(ThemeSupport.FONT_SECTION);
        title.setForeground(ThemeSupport.TEXT_PRIMARY);
        header.add(title, BorderLayout.NORTH);
        header.add(bannerLabel, BorderLayout.CENTER);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        addFormRow(form, 0, "新密码*：", newPasswordField, newErrorLabel);
        addFormRow(form, 1, "确认新密码*：", confirmPasswordField, confirmErrorLabel);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton cancelBtn = new JButton("取消");
        ThemeSupport.styleSecondaryButton(cancelBtn);
        cancelBtn.addActionListener(e -> dispose());

        JButton saveBtn = new JButton("确认重置");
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

    private void addFormRow(JPanel form, int rowIndex, String labelText, JComponent input, JLabel errorLabel) {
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

        gbc = new GridBagConstraints();
        gbc.gridx = 1;
        gbc.gridy = rowIndex * 2 + 1;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(0, 2, 6, 0);
        form.add(errorLabel, gbc);
    }

    private void handleSubmit() {
        ValidationSupport.clearBanner(bannerLabel);
        ValidationSupport.ValidationSession validation = ValidationSupport.newSession();
        String newPassword = validation.requirePasswordMinLength(
                newPasswordField, newErrorLabel, MIN_PASSWORD_LENGTH,
                "请输入新密码", "新密码长度至少为 6 位");
        validation.requirePasswordMatch(
                confirmPasswordField, newPassword, confirmErrorLabel, "两次输入的新密码不一致");
        if (!validation.isValid()) {
            validation.focusFirstInvalid();
            pack();
            return;
        }
        try {
            employeeService.resetPassword(target.getId(), newPassword);
            JOptionPane.showMessageDialog(
                    this,
                    "密码已重置。",
                    "操作成功",
                    JOptionPane.INFORMATION_MESSAGE);
            onSaved.run();
            dispose();
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
            pack();
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "数据库保存失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "重置密码失败", ex);
        }
    }

    private static JLabel createInlineErrorLabel() {
        JLabel label = new JLabel(" ");
        label.setFont(ThemeSupport.FONT_SMALL);
        label.setForeground(ThemeSupport.DANGER);
        label.setVisible(false);
        return label;
    }
}
