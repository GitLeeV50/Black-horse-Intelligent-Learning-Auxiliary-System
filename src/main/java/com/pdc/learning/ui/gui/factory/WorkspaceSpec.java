package com.pdc.learning.ui.gui.factory;

import java.util.List;

/**
 * 抽象产品：按登录用户角色装配完成的工作台规格说明书。
 */
public record WorkspaceSpec(
        String windowTitle,
        String roleBadge,
        String userSummary,
        List<NavItem> navItems,
        String defaultNavKey,
        String profileNavKey) {

    public WorkspaceSpec {
        if (windowTitle == null || windowTitle.isBlank()) {
            throw new IllegalArgumentException("窗口标题不能为空");
        }
        navItems = List.copyOf(navItems);
        if (navItems.isEmpty()) {
            throw new IllegalArgumentException("导航项列表不能为空");
        }
    }
}
