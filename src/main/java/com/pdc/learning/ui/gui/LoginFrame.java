package com.pdc.learning.ui.gui;

import com.formdev.flatlaf.FlatClientProperties;
import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.exception.DataAccessException;
import com.pdc.learning.model.Employee;
import com.pdc.learning.service.AuthService;
import com.pdc.learning.ui.gui.component.ValidationSupport;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * UC-01 登录窗口：默认折叠演示账号面板，支持回车登录、内联校验及点击展开/收起演示凭证。
 */
public class LoginFrame extends JFrame {

    private final AuthService authService;
    private final Consumer<Employee> onLoginSuccess;
    private final Runnable onExitRequested;

    private final JTextField usernameField = new JTextField(22);
    private final JPasswordField passwordField = new JPasswordField(22);
    private final JLabel usernameErrorLabel = createInlineError();
    private final JLabel passwordErrorLabel = createInlineError();
    private final JLabel bannerLabel = new JLabel();
    private final JPanel demoCardPanel = new JPanel();
    private final JButton toggleDemoButton = new JButton("查看演示账号 ▸");

    public LoginFrame(AuthService authService,
                      Consumer<Employee> onLoginSuccess,
                      Runnable onExitRequested) {
        super("登录 — 黑马智能学习辅助系统");
        this.authService = Objects.requireNonNull(authService, "authService");
        this.onLoginSuccess = Objects.requireNonNull(onLoginSuccess, "onLoginSuccess");
        this.onExitRequested = Objects.requireNonNull(onExitRequested, "onExitRequested");
        initUi();
        pack();
        setResizable(false);
        setLocationRelativeTo(null);
    }

    private void initUi() {
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                handleExit();
            }
        });

        JPanel background = new JPanel(new BorderLayout());
        background.setBackground(ThemeSupport.BG_APP);
        background.setBorder(BorderFactory.createEmptyBorder(26, 28, 26, 28));

        JPanel card = ThemeSupport.createCardPanel(24);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        JLabel titleLabel = new JLabel("黑马智能学习辅助系统");
        titleLabel.setFont(ThemeSupport.FONT_TITLE);
        titleLabel.setForeground(ThemeSupport.TEXT_PRIMARY);
        titleLabel.setAlignmentX(LEFT_ALIGNMENT);

        JLabel subtitleLabel = new JLabel("Black-horse Intelligent Learning Assistant (Derby + FlatLaf)");
        subtitleLabel.setFont(ThemeSupport.FONT_SMALL);
        subtitleLabel.setForeground(ThemeSupport.TEXT_MUTED);
        subtitleLabel.setAlignmentX(LEFT_ALIGNMENT);

        bannerLabel.setVisible(false);
        bannerLabel.setAlignmentX(LEFT_ALIGNMENT);

        usernameField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "请输入用户名，如 admin / t01");
        passwordField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "请输入密码");
        passwordField.putClientProperty(FlatClientProperties.STYLE, "showRevealButton:true");

        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setOpaque(false);
        formPanel.setAlignmentX(LEFT_ALIGNMENT);
        addFormRow(formPanel, 0, "用户名：", usernameField, usernameErrorLabel);
        addFormRow(formPanel, 1, "密　码：", passwordField, passwordErrorLabel);

        JPanel actionRow = new JPanel(new BorderLayout());
        actionRow.setOpaque(false);
        actionRow.setAlignmentX(LEFT_ALIGNMENT);

        ThemeSupport.styleLinkButton(toggleDemoButton);
        toggleDemoButton.addActionListener(e -> toggleDemoPanel());

        JPanel buttonGroup = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttonGroup.setOpaque(false);
        JButton exitButton = new JButton("退出系统");
        ThemeSupport.styleSecondaryButton(exitButton);
        exitButton.addActionListener(e -> handleExit());

        JButton loginButton = new JButton("登录系统");
        ThemeSupport.stylePrimaryButton(loginButton);
        loginButton.addActionListener(e -> handleLogin());
        getRootPane().setDefaultButton(loginButton);

        buttonGroup.add(exitButton);
        buttonGroup.add(loginButton);

        actionRow.add(toggleDemoButton, BorderLayout.WEST);
        actionRow.add(buttonGroup, BorderLayout.EAST);

        initDemoCard();

        card.add(titleLabel);
        card.add(Box.createVerticalStrut(4));
        card.add(subtitleLabel);
        card.add(Box.createVerticalStrut(14));
        card.add(bannerLabel);
        card.add(Box.createVerticalStrut(8));
        card.add(formPanel);
        card.add(Box.createVerticalStrut(8));
        card.add(actionRow);
        card.add(Box.createVerticalStrut(10));
        card.add(demoCardPanel);

        background.add(card, BorderLayout.CENTER);
        setContentPane(background);
    }

    private void initDemoCard() {
        demoCardPanel.setLayout(new BoxLayout(demoCardPanel, BoxLayout.Y_AXIS));
        demoCardPanel.setBackground(ThemeSupport.BG_SUBTLE);
        demoCardPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ThemeSupport.BORDER_SUBTLE, 1),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)));
        demoCardPanel.setAlignmentX(LEFT_ALIGNMENT);
        demoCardPanel.setVisible(false);

        JLabel demoTitle = new JLabel("内置演示账号（点击右侧可快速填入）：");
        demoTitle.setFont(ThemeSupport.FONT_BODY_BOLD);
        demoTitle.setForeground(ThemeSupport.TEXT_PRIMARY);
        demoTitle.setAlignmentX(LEFT_ALIGNMENT);

        JPanel adminRow = createDemoRow("管理员：admin / Admin@123", "填入 admin", "admin", "Admin@123");
        JPanel teacherRow = createDemoRow("教　师：t01 ~ t04 / Teach@123", "填入 t01", "t01", "Teach@123");

        demoCardPanel.add(demoTitle);
        demoCardPanel.add(Box.createVerticalStrut(6));
        demoCardPanel.add(adminRow);
        demoCardPanel.add(Box.createVerticalStrut(4));
        demoCardPanel.add(teacherRow);
    }

    private JPanel createDemoRow(String summary, String buttonText, String username, String password) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        row.setAlignmentX(LEFT_ALIGNMENT);
        JLabel label = new JLabel(summary);
        label.setFont(ThemeSupport.FONT_SMALL);
        label.setForeground(ThemeSupport.TEXT_SECONDARY);
        JButton fillButton = new JButton(buttonText);
        ThemeSupport.styleLinkButton(fillButton);
        fillButton.addActionListener(e -> {
            usernameField.setText(username);
            passwordField.setText(password);
            ValidationSupport.clearFieldError(usernameField, usernameErrorLabel);
            ValidationSupport.clearFieldError(passwordField, passwordErrorLabel);
            ValidationSupport.clearBanner(bannerLabel);
            passwordField.requestFocusInWindow();
        });
        row.add(label, BorderLayout.CENTER);
        row.add(fillButton, BorderLayout.EAST);
        return row;
    }

    private void addFormRow(JPanel form, int rowIndex, String labelText, JComponent input, JLabel errorLabel) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = rowIndex * 2;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(4, 0, 2, 10);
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

    private void toggleDemoPanel() {
        boolean nextVisible = !demoCardPanel.isVisible();
        demoCardPanel.setVisible(nextVisible);
        toggleDemoButton.setText(nextVisible ? "收起演示账号 ▾" : "查看演示账号 ▸");
        pack();
        setLocationRelativeTo(null);
    }

    private void handleLogin() {
        ValidationSupport.clearBanner(bannerLabel);
        ValidationSupport.ValidationSession validation = ValidationSupport.newSession();
        String username = validation.requireNonBlank(usernameField, usernameErrorLabel, "请输入用户名");
        String password = validation.requirePasswordNonEmpty(passwordField, passwordErrorLabel, "请输入密码");
        if (!validation.isValid()) {
            validation.focusFirstInvalid();
            pack();
            return;
        }
        try {
            Employee user = authService.login(username, password);
            dispose();
            onLoginSuccess.accept(user);
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
            passwordField.setText("");
            passwordField.requestFocusInWindow();
            pack();
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "数据库访问失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "登录失败", ex);
        }
    }

    private void handleExit() {
        dispose();
        onExitRequested.run();
    }

    private static JLabel createInlineError() {
        JLabel label = new JLabel(" ");
        label.setFont(ThemeSupport.FONT_SMALL);
        label.setForeground(ThemeSupport.DANGER);
        label.setVisible(false);
        return label;
    }
}
