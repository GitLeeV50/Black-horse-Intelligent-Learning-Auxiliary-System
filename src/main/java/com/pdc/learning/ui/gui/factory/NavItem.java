package com.pdc.learning.ui.gui.factory;

import javax.swing.JComponent;
import java.util.Objects;

/**
 * 主工作台左侧导航项定义，绑定分组名称、唯一卡片键、显示标题与右侧功能面板。
 */
public record NavItem(String key, String group, String title, JComponent panel) {

    public NavItem {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("导航键不能为空");
        }
        if (group == null || group.isBlank()) {
            throw new IllegalArgumentException("导航分组不能为空");
        }
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("导航标题不能为空");
        }
        Objects.requireNonNull(panel, "panel");
    }
}
