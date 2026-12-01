package com.pdc.learning.ui.gui.component;

import com.pdc.learning.dto.WarningLevel;
import com.pdc.learning.ui.gui.ThemeSupport;

import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.Color;
import java.awt.Component;
import java.util.Objects;
import java.util.function.IntFunction;

/**
 * R1–R6 学习预警五级语义色彩单元格渲染器。
 */
public class WarningLevelCellRenderer extends DefaultTableCellRenderer {

    private final IntFunction<WarningLevel> levelProvider;

    public WarningLevelCellRenderer(IntFunction<WarningLevel> levelProvider) {
        this.levelProvider = Objects.requireNonNull(levelProvider, "levelProvider");
    }

    @Override
    public Component getTableCellRendererComponent(JTable table,
                                                   Object value,
                                                   boolean isSelected,
                                                   boolean hasFocus,
                                                   int row,
                                                   int column) {
        Component comp = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
        int modelRow = table.convertRowIndexToModel(row);
        WarningLevel level = levelProvider.apply(modelRow);

        if (!isSelected) {
            comp.setBackground(backgroundFor(level));
            comp.setForeground(foregroundFor(level));
        }
        return comp;
    }

    public static Color backgroundFor(WarningLevel level) {
        if (level == null) {
            return ThemeSupport.BG_CARD;
        }
        return switch (level) {
            case SEVERE -> ThemeSupport.SEVERE_BG;
            case MODERATE -> ThemeSupport.MODERATE_BG;
            case MILD -> ThemeSupport.MILD_BG;
            case NORMAL -> ThemeSupport.NORMAL_BG;
            case INSUFFICIENT_DATA -> ThemeSupport.INSUFFICIENT_BG;
        };
    }

    public static Color foregroundFor(WarningLevel level) {
        if (level == null) {
            return ThemeSupport.TEXT_PRIMARY;
        }
        return switch (level) {
            case SEVERE -> ThemeSupport.SEVERE_FG;
            case MODERATE -> ThemeSupport.MODERATE_FG;
            case MILD -> ThemeSupport.MILD_FG;
            case NORMAL -> ThemeSupport.NORMAL_FG;
            case INSUFFICIENT_DATA -> ThemeSupport.INSUFFICIENT_FG;
        };
    }

    public static String formatLevel(WarningLevel level) {
        if (level == null) {
            return "-";
        }
        return switch (level) {
            case SEVERE -> "重度预警 (SEVERE)";
            case MODERATE -> "中度预警 (MODERATE)";
            case MILD -> "轻度预警 (MILD)";
            case NORMAL -> "正常 (NORMAL)";
            case INSUFFICIENT_DATA -> "数据不足 (INSUFFICIENT)";
        };
    }
}
