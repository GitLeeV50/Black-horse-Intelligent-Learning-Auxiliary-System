package com.pdc.learning.ui.gui.component;

import com.pdc.learning.ui.gui.ThemeSupport;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.Color;

/**
 * 统计仪表盘关键指标卡组件，展示指标标题、突出数值与辅助说明。
 */
public class StatCardPanel extends JPanel {

    private final JLabel titleLabel;
    private final JLabel valueLabel;
    private final JLabel subtitleLabel;

    public StatCardPanel(String title) {
        setBackground(ThemeSupport.BG_CARD);
        setBorder(ThemeSupport.createCardBorder(12));
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

        this.titleLabel = new JLabel(title);
        titleLabel.setFont(ThemeSupport.FONT_SMALL);
        titleLabel.setForeground(ThemeSupport.TEXT_MUTED);
        titleLabel.setAlignmentX(LEFT_ALIGNMENT);

        this.valueLabel = new JLabel("-");
        valueLabel.setFont(ThemeSupport.FONT_TITLE);
        valueLabel.setForeground(ThemeSupport.PRIMARY);
        valueLabel.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));
        valueLabel.setAlignmentX(LEFT_ALIGNMENT);

        this.subtitleLabel = new JLabel(" ");
        subtitleLabel.setFont(ThemeSupport.FONT_SMALL);
        subtitleLabel.setForeground(ThemeSupport.TEXT_SECONDARY);
        subtitleLabel.setAlignmentX(LEFT_ALIGNMENT);

        add(titleLabel);
        add(valueLabel);
        add(Box.createVerticalGlue());
        add(subtitleLabel);
    }

    public void setValue(String value, String subtitle, Color accent) {
        valueLabel.setText(value == null || value.isBlank() ? "-" : value);
        valueLabel.setForeground(accent == null ? ThemeSupport.PRIMARY : accent);
        subtitleLabel.setText(subtitle == null || subtitle.isBlank() ? " " : subtitle);
    }
}
