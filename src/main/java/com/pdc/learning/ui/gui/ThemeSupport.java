package com.pdc.learning.ui.gui;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.UIManager;
import javax.swing.border.Border;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Insets;

/**
 * 统一 Swing + FlatLaf 主题、色彩规范、字号与三级系统异常弹窗辅助工具。
 */
public final class ThemeSupport {

    public static final Color PRIMARY = new Color(37, 99, 235);
    public static final Color PRIMARY_HOVER = new Color(29, 78, 216);
    public static final Color DANGER = new Color(220, 38, 38);
    public static final Color WARNING = new Color(217, 119, 6);
    public static final Color SUCCESS = new Color(22, 163, 74);

    public static final Color BG_APP = new Color(243, 246, 251);
    public static final Color BG_CARD = Color.WHITE;
    public static final Color BG_SIDEBAR = new Color(248, 250, 252);
    public static final Color BG_SUBTLE = new Color(241, 245, 249);
    public static final Color BG_ERROR_BANNER = new Color(254, 242, 242);
    public static final Color BORDER_SUBTLE = new Color(226, 232, 240);
    public static final Color BORDER_ERROR = new Color(248, 113, 113);

    public static final Color TEXT_PRIMARY = new Color(15, 23, 42);
    public static final Color TEXT_SECONDARY = new Color(71, 85, 105);
    public static final Color TEXT_MUTED = new Color(100, 116, 139);

    public static final Color SEVERE_BG = new Color(254, 226, 226);
    public static final Color SEVERE_FG = new Color(153, 27, 27);
    public static final Color MODERATE_BG = new Color(255, 237, 213);
    public static final Color MODERATE_FG = new Color(154, 52, 18);
    public static final Color MILD_BG = new Color(254, 249, 195);
    public static final Color MILD_FG = new Color(133, 77, 14);
    public static final Color NORMAL_BG = new Color(220, 252, 231);
    public static final Color NORMAL_FG = new Color(22, 101, 52);
    public static final Color INSUFFICIENT_BG = new Color(241, 245, 249);
    public static final Color INSUFFICIENT_FG = new Color(100, 116, 139);

    public static final Font FONT_TITLE = new Font("Microsoft YaHei UI", Font.BOLD, 20);
    public static final Font FONT_SECTION = new Font("Microsoft YaHei UI", Font.BOLD, 15);
    public static final Font FONT_BODY = new Font("Microsoft YaHei UI", Font.PLAIN, 13);
    public static final Font FONT_BODY_BOLD = new Font("Microsoft YaHei UI", Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font("Microsoft YaHei UI", Font.PLAIN, 12);

    private ThemeSupport() {
    }

    /**
     * 初始化 FlatLaf 浅色主题与统一控件圆角、表格线条和字体默认值。
     */
    public static void setup() {
        try {
            FlatLightLaf.setup();
        } catch (Exception ignored) {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignoredFallback) {
                // 使用默认 LookAndFeel
            }
        }
        UIManager.put("defaultFont", FONT_BODY);
        UIManager.put("Button.arc", 8);
        UIManager.put("Component.arc", 8);
        UIManager.put("TextComponent.arc", 8);
        UIManager.put("Component.focusWidth", 1);
        UIManager.put("ScrollBar.showButtons", false);
        UIManager.put("Table.showHorizontalLines", true);
        UIManager.put("Table.showVerticalLines", false);
        UIManager.put("Table.gridColor", BORDER_SUBTLE);
        UIManager.put("Table.rowHeight", 32);
    }

    public static Border createCardBorder(int padding) {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_SUBTLE, 1),
                BorderFactory.createEmptyBorder(padding, padding, padding, padding));
    }

    public static JPanel createCardPanel(int padding) {
        JPanel panel = new JPanel();
        panel.setBackground(BG_CARD);
        panel.setBorder(createCardBorder(padding));
        return panel;
    }

    public static void stylePrimaryButton(JButton button) {
        button.setFont(FONT_BODY_BOLD);
        button.setBackground(PRIMARY);
        button.setForeground(Color.WHITE);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setMargin(new Insets(7, 16, 7, 16));
        button.putClientProperty(FlatClientProperties.STYLE,
                "background:#2563EB;foreground:#FFFFFF;hoverBackground:#1D4ED8;pressedBackground:#1E40AF;borderWidth:0");
    }

    public static void styleSecondaryButton(JButton button) {
        button.setFont(FONT_BODY);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setMargin(new Insets(6, 14, 6, 14));
    }

    public static void styleDangerButton(JButton button) {
        button.setFont(FONT_BODY_BOLD);
        button.setForeground(Color.WHITE);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setMargin(new Insets(6, 14, 6, 14));
        button.putClientProperty(FlatClientProperties.STYLE,
                "background:#DC2626;foreground:#FFFFFF;hoverBackground:#B91C1C;pressedBackground:#991B1B;borderWidth:0");
    }

    public static void styleLinkButton(JButton button) {
        button.setFont(FONT_SMALL);
        button.setForeground(PRIMARY);
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setMargin(new Insets(2, 4, 2, 4));
    }

    public static void styleTable(JTable table) {
        table.setFont(FONT_BODY);
        table.setRowHeight(32);
        table.setFillsViewportHeight(true);
        table.setShowHorizontalLines(true);
        table.setShowVerticalLines(false);
        table.setGridColor(BORDER_SUBTLE);
        table.setSelectionBackground(new Color(219, 234, 254));
        table.setSelectionForeground(TEXT_PRIMARY);
        if (table.getTableHeader() != null) {
            table.getTableHeader().setFont(FONT_BODY_BOLD);
            table.getTableHeader().setBackground(BG_SUBTLE);
            table.getTableHeader().setForeground(TEXT_PRIMARY);
            table.getTableHeader().setReorderingAllowed(false);
        }
    }

    public static void applyErrorBannerStyle(JComponent component) {
        component.setOpaque(true);
        component.setBackground(BG_ERROR_BANNER);
        component.setForeground(DANGER);
        component.setFont(FONT_SMALL);
        component.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_ERROR, 1),
                BorderFactory.createEmptyBorder(7, 10, 7, 10)));
    }

    /**
     * 三级系统/存储异常统一呈现：向终端用户展示友好提示，细节写入 {@code System.err}。
     */
    public static void showSystemError(Component parent, String title, Throwable error) {
        String message = error != null && error.getMessage() != null && !error.getMessage().isBlank()
                ? error.getMessage()
                : "系统处理请求时发生异常，请稍后重试。";
        if (error != null) {
            System.err.println("[" + title + "] " + message);
            error.printStackTrace(System.err);
        }
        JOptionPane.showMessageDialog(
                parent,
                message,
                title,
                JOptionPane.ERROR_MESSAGE);
    }
}
