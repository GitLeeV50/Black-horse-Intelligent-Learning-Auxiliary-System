package com.pdc.learning.ui.gui;

import com.formdev.flatlaf.FlatClientProperties;
import com.pdc.learning.service.AuthService;
import com.pdc.learning.ui.gui.dialog.ChangePasswordDialog;
import com.pdc.learning.ui.gui.event.DataChangeNotifier;
import com.pdc.learning.ui.gui.factory.NavItem;
import com.pdc.learning.ui.gui.factory.WorkspaceSpec;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 主工作台窗口：由顶部高频工具栏、左侧角色分组导航栏、右侧 {@link CardLayout} 内容区与底部状态栏组成。
 */
public class MainFrame extends JFrame {

    private final WorkspaceSpec spec;
    private final AuthService authService;
    private final DataChangeNotifier notifier;
    private final Runnable onLogout;
    private final Runnable onExitRequested;

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel contentPanel = new JPanel(cardLayout);
    private final Map<String, JToggleButton> navButtons = new LinkedHashMap<>();
    private final Map<String, NavItem> navItemsByKey = new LinkedHashMap<>();
    private final JLabel statusLabel = new JLabel("就绪");

    public MainFrame(WorkspaceSpec spec,
                     AuthService authService,
                     DataChangeNotifier notifier,
                     Runnable onLogout,
                     Runnable onExitRequested) {
        super(Objects.requireNonNull(spec, "spec").windowTitle());
        this.spec = spec;
        this.authService = Objects.requireNonNull(authService, "authService");
        this.notifier = Objects.requireNonNull(notifier, "notifier");
        this.onLogout = Objects.requireNonNull(onLogout, "onLogout");
        this.onExitRequested = Objects.requireNonNull(onExitRequested, "onExitRequested");
        initUi();
        setMinimumSize(new Dimension(1080, 700));
        setSize(1240, 780);
        setLocationRelativeTo(null);
    }

    private void initUi() {
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                confirmAndExit();
            }
        });

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(ThemeSupport.BG_APP);

        root.add(buildHeader(), BorderLayout.NORTH);
        root.add(buildSidebar(), BorderLayout.WEST);
        root.add(buildContentArea(), BorderLayout.CENTER);
        root.add(buildStatusBar(), BorderLayout.SOUTH);

        setContentPane(root);
        selectNav(spec.defaultNavKey());
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setBackground(ThemeSupport.BG_CARD);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, ThemeSupport.BORDER_SUBTLE),
                BorderFactory.createEmptyBorder(10, 18, 10, 18)));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);

        JLabel title = new JLabel("黑马智能学习辅助系统");
        title.setFont(ThemeSupport.FONT_SECTION);
        title.setForeground(ThemeSupport.TEXT_PRIMARY);

        JLabel roleBadge = new JLabel(spec.roleBadge());
        roleBadge.setFont(ThemeSupport.FONT_SMALL);
        roleBadge.setForeground(ThemeSupport.PRIMARY);
        roleBadge.setOpaque(true);
        roleBadge.setBackground(new Color(239, 246, 255));
        roleBadge.setBorder(BorderFactory.createEmptyBorder(3, 10, 3, 10));

        JLabel userLabel = new JLabel(spec.userSummary());
        userLabel.setFont(ThemeSupport.FONT_BODY);
        userLabel.setForeground(ThemeSupport.TEXT_SECONDARY);

        left.add(title);
        left.add(roleBadge);
        left.add(userLabel);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);

        JButton passwordBtn = new JButton("修改密码");
        ThemeSupport.styleSecondaryButton(passwordBtn);
        passwordBtn.addActionListener(e -> new ChangePasswordDialog(this, authService).setVisible(true));

        JButton profileBtn = new JButton("我的资料");
        ThemeSupport.styleSecondaryButton(profileBtn);
        profileBtn.addActionListener(e -> selectNav(spec.profileNavKey()));

        JButton logoutBtn = new JButton("注销登录");
        ThemeSupport.styleSecondaryButton(logoutBtn);
        logoutBtn.addActionListener(e -> handleLogout());

        JButton exitBtn = new JButton("退出系统");
        ThemeSupport.styleDangerButton(exitBtn);
        exitBtn.addActionListener(e -> confirmAndExit());

        right.add(passwordBtn);
        right.add(profileBtn);
        right.add(logoutBtn);
        right.add(exitBtn);

        header.add(left, BorderLayout.WEST);
        header.add(right, BorderLayout.EAST);
        return header;
    }

    private JPanel buildSidebar() {
        JPanel navList = new JPanel();
        navList.setLayout(new BoxLayout(navList, BoxLayout.Y_AXIS));
        navList.setBackground(ThemeSupport.BG_SIDEBAR);
        navList.setBorder(BorderFactory.createEmptyBorder(12, 10, 12, 10));

        ButtonGroup buttonGroup = new ButtonGroup();
        String lastGroup = null;

        for (NavItem item : spec.navItems()) {
            navItemsByKey.put(item.key(), item);
            contentPanel.add(item.panel(), item.key());

            if (!item.group().equals(lastGroup)) {
                if (lastGroup != null) {
                    navList.add(Box.createVerticalStrut(10));
                }
                JLabel groupLabel = new JLabel(item.group());
                groupLabel.setFont(ThemeSupport.FONT_SMALL);
                groupLabel.setForeground(ThemeSupport.TEXT_MUTED);
                groupLabel.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
                groupLabel.setAlignmentX(LEFT_ALIGNMENT);
                navList.add(groupLabel);
                lastGroup = item.group();
            }

            JToggleButton button = new JToggleButton(item.title());
            button.setFont(ThemeSupport.FONT_BODY);
            button.setHorizontalAlignment(SwingConstants.LEFT);
            button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
            button.setPreferredSize(new Dimension(190, 36));
            button.setFocusPainted(false);
            button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            button.setAlignmentX(LEFT_ALIGNMENT);
            button.putClientProperty(FlatClientProperties.STYLE,
                    "background:#F8FAFC;foreground:#334155;borderWidth:0;arc:8;"
                            + "hoverBackground:#E2E8F0;selectedBackground:#DBEAFE;selectedForeground:#1D4ED8");
            button.addActionListener(e -> selectNav(item.key()));
            buttonGroup.add(button);
            navButtons.put(item.key(), button);
            navList.add(button);
            navList.add(Box.createVerticalStrut(3));
        }
        navList.add(Box.createVerticalGlue());

        JScrollPane scrollPane = new JScrollPane(navList);
        scrollPane.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, ThemeSupport.BORDER_SUBTLE));
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setPreferredSize(new Dimension(218, 0));

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.add(scrollPane, BorderLayout.CENTER);
        return wrapper;
    }

    private JPanel buildContentArea() {
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(ThemeSupport.BG_APP);
        wrapper.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
        contentPanel.setOpaque(false);
        wrapper.add(contentPanel, BorderLayout.CENTER);
        return wrapper;
    }

    private JPanel buildStatusBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(ThemeSupport.BG_CARD);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, ThemeSupport.BORDER_SUBTLE),
                BorderFactory.createEmptyBorder(6, 16, 6, 16)));
        statusLabel.setFont(ThemeSupport.FONT_SMALL);
        statusLabel.setForeground(ThemeSupport.TEXT_MUTED);
        JLabel storageHint = new JLabel("存储模式：Apache Derby Embedded");
        storageHint.setFont(ThemeSupport.FONT_SMALL);
        storageHint.setForeground(ThemeSupport.TEXT_MUTED);
        bar.add(statusLabel, BorderLayout.WEST);
        bar.add(storageHint, BorderLayout.EAST);
        return bar;
    }

    public final void selectNav(String navKey) {
        if (navKey == null || !navItemsByKey.containsKey(navKey)) {
            return;
        }
        cardLayout.show(contentPanel, navKey);
        JToggleButton target = navButtons.get(navKey);
        if (target != null) {
            target.setSelected(true);
        }
        NavItem item = navItemsByKey.get(navKey);
        statusLabel.setText("当前视图：" + item.group() + " / " + item.title());
    }

    private void handleLogout() {
        notifier.clearAll();
        authService.logout();
        dispose();
        onLogout.run();
    }

    private void confirmAndExit() {
        int choice = JOptionPane.showConfirmDialog(
                this,
                "确定要安全退出黑马智能学习辅助系统吗？",
                "确认退出",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE);
        if (choice == JOptionPane.YES_OPTION) {
            notifier.clearAll();
            authService.logout();
            dispose();
            onExitRequested.run();
        }
    }
}
