package com.pdc.learning.ui.gui.factory;

import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.model.Employee;
import com.pdc.learning.service.Session;
import com.pdc.learning.ui.gui.ThemeSupport;
import com.pdc.learning.ui.gui.event.DataChangeNotifier;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;

/**
 * 工厂方法模式核心接口：依据登录 {@link Session} 角色动态创建管理员或教师专属工作台。
 */
public interface WorkspaceFactory {

    String PROFILE_KEY = "profile";

    WorkspaceSpec createWorkspace(Session session, DataChangeNotifier notifier);

    static String formatUserSummary(Session session) {
        Employee user = session.currentUser()
                .orElseThrow(() -> new BusinessException("请先登录"));
        return user.getName() + "（" + user.getUsername() + "）";
    }

    /**
     * 生成结构化模块占位面板，供后续里程碑按模块逐一替换为完整 CRUD / 分析面板。
     */
    static JPanel createPlaceholderPanel(String ucTag, String title, String description, String milestoneHint) {
        JPanel container = new JPanel(new BorderLayout());
        container.setOpaque(false);

        JPanel card = ThemeSupport.createCardPanel(24);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));

        JLabel badge = new JLabel(ucTag);
        badge.setFont(ThemeSupport.FONT_SMALL);
        badge.setForeground(ThemeSupport.PRIMARY);
        badge.setOpaque(true);
        badge.setBackground(new java.awt.Color(239, 246, 255));
        badge.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        badge.setAlignmentX(JPanel.LEFT_ALIGNMENT);

        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(ThemeSupport.FONT_TITLE);
        titleLabel.setForeground(ThemeSupport.TEXT_PRIMARY);
        titleLabel.setAlignmentX(JPanel.LEFT_ALIGNMENT);

        JLabel descLabel = new JLabel("<html><div style='width:540px'>" + description + "</div></html>");
        descLabel.setFont(ThemeSupport.FONT_BODY);
        descLabel.setForeground(ThemeSupport.TEXT_SECONDARY);
        descLabel.setAlignmentX(JPanel.LEFT_ALIGNMENT);

        JLabel milestoneLabel = new JLabel("开发排期：" + milestoneHint);
        milestoneLabel.setFont(ThemeSupport.FONT_SMALL);
        milestoneLabel.setForeground(ThemeSupport.TEXT_MUTED);
        milestoneLabel.setAlignmentX(JPanel.LEFT_ALIGNMENT);

        card.add(badge);
        card.add(Box.createVerticalStrut(10));
        card.add(titleLabel);
        card.add(Box.createVerticalStrut(8));
        card.add(descLabel);
        card.add(Box.createVerticalStrut(14));
        card.add(milestoneLabel);

        container.add(card, BorderLayout.NORTH);
        return container;
    }
}
