package com.pdc.learning.ui.gui.dialog;

import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.exception.DataAccessException;
import com.pdc.learning.service.AuthService;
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
 * UC-03 修改本人密码模态对话框，支持内联长度/一致性校验与二级业务异常横幅提示。
 */
public class ChangePasswordDialog extends JDialog {

    private static final int MIN_PASSWORD_LENGTH = 6;

    private final AuthService authService;
    private final JLabel bannerLabel = new JLabel();
    private final JPasswordField oldPasswordField = new JPasswordField(22);
    private final JPasswordField newPasswordField = new JPasswordField(22);
    private final JPasswordField confirmPasswordField = new JPasswordField(22);
    private final JLabel oldErrorLabel = createInlineErrorLabel();
    private final JLabel newErrorLabel = createInlineErrorLabel();
    private final JLabel confirmErrorLabel = createInlineErrorLabel();

    public ChangePasswordDialog(Frame owner, AuthService authService) {
        super(owner, "修改本人密码", true);
        this.authService = Objects.requireNonNull(authService, "authService");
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

        JPanel headerPanel = new JPanel(new BorderLayout(0, 8));
        headerPanel.setOpaque(false);
        JLabel titleLabel = new JLabel("修改登录密码（至少 6 位字符）");
        titleLabel.setFont(ThemeSupport.FONT_SECTION);
        titleLabel.setForeground(ThemeSupport.TEXT_PRIMARY);
        headerPanel.add(titleLabel, BorderLayout.NORTH);
        headerPanel.add(bannerLabel, BorderLayout.CENTER);

        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setOpaque(false);
        addFormRow(formPanel, 0, "原密码：", oldPasswordField, oldErrorLabel);
        addFormRow(formPanel, 1, "新密码：", newPasswordField, newErrorLabel);
        addFormRow(formPanel, 2, "确认新密码：", confirmPasswordField, confirmErrorLabel);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton cancelButton = new JButton("取消");
        ThemeSupport.styleSecondaryButton(cancelButton);
        cancelButton.addActionListener(e -> dispose());

        JButton saveButton = new JButton("保存修改");
        ThemeSupport.stylePrimaryButton(saveButton);
        saveButton.addActionListener(e -> handleSubmit());
        getRootPane().setDefaultButton(saveButton);

        actions.add(cancelButton);
        actions.add(saveButton);

        root.add(headerPanel, BorderLayout.NORTH);
        root.add(formPanel, BorderLayout.CENTER);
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

        String oldPassword = validation.requirePasswordNonEmpty(
                oldPasswordField, oldErrorLabel, "请输入原密码");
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
            authService.changePassword(oldPassword, newPassword);
            JOptionPane.showMessageDialog(
                    this,
                    "密码已修改，请在下次登录时使用新密码。",
                    "修改成功",
                    JOptionPane.INFORMATION_MESSAGE);
            dispose();
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
            pack();
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "数据库访问失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "修改密码失败", ex);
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
