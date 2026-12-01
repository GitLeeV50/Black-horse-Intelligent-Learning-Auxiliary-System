package com.pdc.learning.ui.gui.panel;

import com.pdc.learning.dto.ClassWarning;
import com.pdc.learning.dto.ClassWarningLevel;
import com.pdc.learning.dto.WarningLevel;
import com.pdc.learning.dto.WarningResult;
import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.exception.DataAccessException;
import com.pdc.learning.model.SchoolClass;
import com.pdc.learning.service.ClassService;
import com.pdc.learning.service.WarningService;
import com.pdc.learning.ui.gui.ThemeSupport;
import com.pdc.learning.ui.gui.component.CsvExportHelper;
import com.pdc.learning.ui.gui.component.FilterableTablePanel;
import com.pdc.learning.ui.gui.component.ValidationSupport;
import com.pdc.learning.ui.gui.component.WarningLevelCellRenderer;
import com.pdc.learning.ui.gui.event.DataChangeListener;
import com.pdc.learning.ui.gui.event.DataChangeNotifier;
import com.pdc.learning.ui.gui.event.DataChangeTopic;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * UC-13 R1–R6 学习预警中心（落实 UI 评审修订 #4：【仅看预警学生】勾选框 + 底部完整规则详情区）。
 */
public class WarningPanel extends JPanel {

    private final WarningService warningService;
    private final ClassService classService;
    private final DataChangeNotifier notifier;

    private final JLabel bannerLabel = new JLabel();
    private final JPanel classWarningBanner = new JPanel(new BorderLayout(12, 0));
    private final JLabel classBadgeLabel = new JLabel("状态");
    private final JLabel classSummaryLabel = new JLabel("暂无班级预警数据");

    private final JComboBox<ClassOption> classCombo = new JComboBox<>();
    private final JComboBox<LevelFilterItem> levelCombo = new JComboBox<>();
    private final JCheckBox onlyWarningCheck = new JCheckBox("仅看预警学生");

    private final FilterableTablePanel tablePanel = new FilterableTablePanel(
            "按学号、姓名或规则关键字搜索...",
            "学号", "姓名", "预警等级", "平均分", "不及格门数", "命中规则摘要");

    private final JLabel detailSummaryLabel = new JLabel("请选择一名学生查看完整预警规则详情");
    private final JTextArea detailRulesArea = new JTextArea(4, 40);

    private List<WarningResult> currentResults = List.of();
    private boolean updatingSelector = false;

    public WarningPanel(WarningService warningService,
                        ClassService classService,
                        DataChangeNotifier notifier) {
        this.warningService = Objects.requireNonNull(warningService, "warningService");
        this.classService = Objects.requireNonNull(classService, "classService");
        this.notifier = Objects.requireNonNull(notifier, "notifier");

        initUi();

        DataChangeListener listener = topic -> reloadAll();
        notifier.subscribe(DataChangeTopic.SCORE, listener);
        notifier.subscribe(DataChangeTopic.STUDENT, listener);
        notifier.subscribe(DataChangeTopic.SCHOOL_CLASS, listener);
        notifier.subscribe(DataChangeTopic.CLASS_COURSE, listener);
        reloadAll();
    }

    private void initUi() {
        setLayout(new BorderLayout(0, 10));
        setOpaque(false);

        JPanel header = new JPanel(new BorderLayout(8, 8));
        header.setOpaque(false);

        JPanel titleBox = new JPanel(new BorderLayout(0, 4));
        titleBox.setOpaque(false);
        JLabel title = new JLabel("R1–R6 学习预警中心");
        title.setFont(ThemeSupport.FONT_TITLE);
        title.setForeground(ThemeSupport.TEXT_PRIMARY);
        JLabel subtitle = new JLabel("UC-13：评估 R1–R6 学业风险规则（叠加取最高风险等级）；可勾选【仅看预警学生】聚焦高危学生。");
        subtitle.setFont(ThemeSupport.FONT_SMALL);
        subtitle.setForeground(ThemeSupport.TEXT_MUTED);
        titleBox.add(title, BorderLayout.NORTH);
        titleBox.add(subtitle, BorderLayout.SOUTH);

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        toolbar.setOpaque(false);

        JButton exportBtn = new JButton("导出预警 CSV");
        ThemeSupport.styleSecondaryButton(exportBtn);
        exportBtn.addActionListener(e -> exportCsv());

        JButton refreshBtn = new JButton("刷新");
        ThemeSupport.styleSecondaryButton(refreshBtn);
        refreshBtn.addActionListener(e -> reloadAll());

        toolbar.add(exportBtn);
        toolbar.add(refreshBtn);

        bannerLabel.setVisible(false);
        header.add(titleBox, BorderLayout.CENTER);
        header.add(toolbar, BorderLayout.EAST);
        header.add(bannerLabel, BorderLayout.SOUTH);

        classBadgeLabel.setFont(ThemeSupport.FONT_BODY_BOLD);
        classBadgeLabel.setOpaque(true);
        classBadgeLabel.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        classSummaryLabel.setFont(ThemeSupport.FONT_BODY);
        classWarningBanner.add(classBadgeLabel, BorderLayout.WEST);
        classWarningBanner.add(classSummaryLabel, BorderLayout.CENTER);
        styleClassBanner(ClassWarningLevel.INSUFFICIENT_DATA);

        classCombo.addActionListener(e -> {
            if (!updatingSelector) {
                reloadWarnings();
            }
        });

        levelCombo.addItem(new LevelFilterItem(null, "全部等级"));
        levelCombo.addItem(new LevelFilterItem(WarningLevel.SEVERE, "仅重度 (SEVERE)"));
        levelCombo.addItem(new LevelFilterItem(WarningLevel.MODERATE, "仅中度 (MODERATE)"));
        levelCombo.addItem(new LevelFilterItem(WarningLevel.MILD, "仅轻度 (MILD)"));
        levelCombo.addItem(new LevelFilterItem(WarningLevel.NORMAL, "仅正常 (NORMAL)"));
        levelCombo.addItem(new LevelFilterItem(WarningLevel.INSUFFICIENT_DATA, "仅数据不足"));
        levelCombo.addActionListener(e -> refreshFilterAndSyncDetail());

        onlyWarningCheck.setOpaque(false);
        onlyWarningCheck.setFont(ThemeSupport.FONT_BODY);
        onlyWarningCheck.addActionListener(e -> refreshFilterAndSyncDetail());

        tablePanel.addFilterControl(new JLabel("班级："));
        tablePanel.addFilterControl(classCombo);
        tablePanel.addFilterControl(levelCombo);
        tablePanel.addFilterControl(onlyWarningCheck);
        tablePanel.setCustomRowPredicate(this::matchesFilters);
        tablePanel.setColumnWidths(95, 85, 130, 75, 85, 360);

        JTable table = tablePanel.getTable();
        WarningLevelCellRenderer renderer = new WarningLevelCellRenderer(row ->
                (row >= 0 && row < currentResults.size()) ? currentResults.get(row).level() : null);
        for (int c = 0; c < table.getColumnCount(); c++) {
            table.getColumnModel().getColumn(c).setCellRenderer(renderer);
        }
        tablePanel.addSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateSelectedDetail();
            }
        });

        JPanel tableCard = ThemeSupport.createCardPanel(14);
        tableCard.setLayout(new BorderLayout(0, 10));
        tableCard.add(classWarningBanner, BorderLayout.NORTH);
        tableCard.add(tablePanel, BorderLayout.CENTER);

        JPanel detailCard = ThemeSupport.createCardPanel(14);
        detailCard.setLayout(new BorderLayout(0, 6));
        JLabel detailTitle = new JLabel("选中学生预警规则完整详情");
        detailTitle.setFont(ThemeSupport.FONT_SECTION);
        detailTitle.setForeground(ThemeSupport.TEXT_PRIMARY);
        detailSummaryLabel.setFont(ThemeSupport.FONT_BODY_BOLD);
        detailSummaryLabel.setForeground(ThemeSupport.TEXT_SECONDARY);

        JPanel detailHeader = new JPanel(new BorderLayout(0, 4));
        detailHeader.setOpaque(false);
        detailHeader.add(detailTitle, BorderLayout.NORTH);
        detailHeader.add(detailSummaryLabel, BorderLayout.SOUTH);

        detailRulesArea.setEditable(false);
        detailRulesArea.setLineWrap(true);
        detailRulesArea.setWrapStyleWord(true);
        detailRulesArea.setFont(ThemeSupport.FONT_BODY);
        detailRulesArea.setBackground(ThemeSupport.BG_SUBTLE);
        detailRulesArea.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        JScrollPane detailScroll = new JScrollPane(detailRulesArea);
        detailScroll.setBorder(BorderFactory.createLineBorder(ThemeSupport.BORDER_SUBTLE, 1));

        detailCard.add(detailHeader, BorderLayout.NORTH);
        detailCard.add(detailScroll, BorderLayout.CENTER);

        JPanel centerBox = new JPanel(new BorderLayout(0, 10));
        centerBox.setOpaque(false);
        centerBox.add(tableCard, BorderLayout.CENTER);
        centerBox.add(detailCard, BorderLayout.SOUTH);

        add(header, BorderLayout.NORTH);
        add(centerBox, BorderLayout.CENTER);
    }

    private boolean matchesFilters(int modelRow) {
        if (modelRow < 0 || modelRow >= currentResults.size()) {
            return false;
        }
        WarningResult result = currentResults.get(modelRow);
        if (onlyWarningCheck.isSelected() && !isWarningStatus(result.level())) {
            return false;
        }
        LevelFilterItem levelItem = (LevelFilterItem) levelCombo.getSelectedItem();
        return levelItem == null || levelItem.level() == null || result.level() == levelItem.level();
    }

    public final void reloadAll() {
        ValidationSupport.clearBanner(bannerLabel);
        try {
            ClassOption prev = (ClassOption) classCombo.getSelectedItem();
            Long prevId = prev == null ? null : prev.schoolClass().getId();

            List<SchoolClass> classes = classService.list();
            updatingSelector = true;
            try {
                DefaultComboBoxModel<ClassOption> model = new DefaultComboBoxModel<>();
                int selectedIdx = 0;
                for (int i = 0; i < classes.size(); i++) {
                    SchoolClass sc = classes.get(i);
                    model.addElement(new ClassOption(sc));
                    if (prevId != null && prevId.equals(sc.getId())) {
                        selectedIdx = i;
                    }
                }
                classCombo.setModel(model);
                if (!classes.isEmpty()) {
                    classCombo.setSelectedIndex(selectedIdx);
                }
            } finally {
                updatingSelector = false;
            }
            reloadWarnings();
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "读取预警班级失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "加载学习预警异常", ex);
        }
    }

    private void reloadWarnings() {
        ValidationSupport.clearBanner(bannerLabel);
        ClassOption option = (ClassOption) classCombo.getSelectedItem();
        if (option == null) {
            this.currentResults = List.of();
            tablePanel.setRows(List.of());
            classSummaryLabel.setText("暂无可查看的班级");
            styleClassBanner(ClassWarningLevel.INSUFFICIENT_DATA);
            clearDetail();
            return;
        }
        try {
            long classId = option.schoolClass().getId();
            ClassWarning classWarning = warningService.classWarning(classId);
            updateClassBanner(classWarning);

            List<WarningResult> results = warningService.studentWarnings(classId);
            this.currentResults = results;

            List<Object[]> rows = new ArrayList<>(results.size());
            for (WarningResult wr : results) {
                String rulesText = wr.hitRules().isEmpty()
                        ? (wr.level() == WarningLevel.INSUFFICIENT_DATA ? "暂无成绩记录" : "无命中规则")
                        : String.join("；", wr.hitRules());
                rows.add(new Object[]{
                        wr.studentNo(),
                        wr.name(),
                        WarningLevelCellRenderer.formatLevel(wr.level()),
                        wr.average() == null ? "-" : String.format("%.1f", wr.average()),
                        wr.failedCount() == null ? "-" : wr.failedCount(),
                        rulesText
                });
            }
            tablePanel.setRows(rows);
            if (tablePanel.getTable().getRowCount() > 0) {
                tablePanel.getTable().setRowSelectionInterval(0, 0);
                updateSelectedDetail();
            } else {
                clearDetail();
            }
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "计算学习预警失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "加载预警列表异常", ex);
        }
    }

    private void updateClassBanner(ClassWarning cw) {
        styleClassBanner(cw.level());
        if (cw.level() == ClassWarningLevel.INSUFFICIENT_DATA) {
            classBadgeLabel.setText("班级状态：数据不足");
            classSummaryLabel.setText(cw.className() + " — 尚无有效成绩记录，录入成绩后将自动评估整体及格率与均分风险。");
        } else if (cw.level() == ClassWarningLevel.NEEDS_ATTENTION) {
            classBadgeLabel.setText("班级整体预警：NEEDS_ATTENTION");
            classSummaryLabel.setText(String.format("%s — 及格率 %.1f%% / 平均分 %.1f（共 %d 条成绩，已触发 <60 风险阈值，请重点关注！）",
                    cw.className(), cw.passRate(), cw.average(), cw.scoreCount()));
        } else {
            classBadgeLabel.setText("班级整体状态：NORMAL");
            classSummaryLabel.setText(String.format("%s — 及格率 %.1f%% / 平均分 %.1f（共 %d 条成绩，整体学情良好）",
                    cw.className(), cw.passRate(), cw.average(), cw.scoreCount()));
        }
    }

    private void styleClassBanner(ClassWarningLevel level) {
        Color bg;
        Color border;
        Color badgeBg;
        Color badgeFg;
        if (level == ClassWarningLevel.NEEDS_ATTENTION) {
            bg = ThemeSupport.SEVERE_BG;
            border = ThemeSupport.BORDER_ERROR;
            badgeBg = ThemeSupport.DANGER;
            badgeFg = Color.WHITE;
        } else if (level == ClassWarningLevel.NORMAL) {
            bg = ThemeSupport.NORMAL_BG;
            border = ThemeSupport.SUCCESS;
            badgeBg = ThemeSupport.SUCCESS;
            badgeFg = Color.WHITE;
        } else {
            bg = ThemeSupport.INSUFFICIENT_BG;
            border = ThemeSupport.BORDER_SUBTLE;
            badgeBg = ThemeSupport.TEXT_MUTED;
            badgeFg = Color.WHITE;
        }
        classWarningBanner.setBackground(bg);
        classWarningBanner.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(border, 1),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)));
        classBadgeLabel.setBackground(badgeBg);
        classBadgeLabel.setForeground(badgeFg);
        classSummaryLabel.setForeground(ThemeSupport.TEXT_PRIMARY);
    }

    private void updateSelectedDetail() {
        int modelRow = tablePanel.getSelectedModelRow();
        if (modelRow < 0 || modelRow >= currentResults.size()) {
            clearDetail();
            return;
        }
        WarningResult wr = currentResults.get(modelRow);
        String avgText = wr.average() == null ? "-" : String.format("%.1f", wr.average());
        String failText = wr.failedCount() == null ? "-" : String.valueOf(wr.failedCount());
        detailSummaryLabel.setText(wr.studentNo() + "  " + wr.name()
                + "  |  风险等级：" + WarningLevelCellRenderer.formatLevel(wr.level())
                + "  |  可见均分：" + avgText
                + "  |  不及格课程：" + failText + " 门");
        detailSummaryLabel.setForeground(WarningLevelCellRenderer.foregroundFor(wr.level()));

        if (wr.hitRules().isEmpty()) {
            detailRulesArea.setText(wr.level() == WarningLevel.INSUFFICIENT_DATA
                    ? "该生当前暂无成绩记录（INSUFFICIENT_DATA），录入成绩后将自动匹配 R1–R6 预警规则。"
                    : "未命中任何 R1–R6 预警规则（NORMAL），当前学业状态正常。");
        } else {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < wr.hitRules().size(); i++) {
                if (i > 0) {
                    sb.append('\n');
                }
                sb.append(i + 1).append(". ").append(wr.hitRules().get(i));
            }
            detailRulesArea.setText(sb.toString());
        }
        detailRulesArea.setCaretPosition(0);
    }

    private void clearDetail() {
        detailSummaryLabel.setText("请选择一名学生查看完整预警规则详情");
        detailSummaryLabel.setForeground(ThemeSupport.TEXT_SECONDARY);
        detailRulesArea.setText("");
    }

    private void refreshFilterAndSyncDetail() {
        tablePanel.refreshFilter();
        if (tablePanel.getTable().getRowCount() > 0) {
            if (tablePanel.getSelectedModelRow() < 0) {
                tablePanel.getTable().setRowSelectionInterval(0, 0);
            }
            updateSelectedDetail();
        } else {
            clearDetail();
        }
    }

    private void exportCsv() {
        if (tablePanel.getTable().getRowCount() == 0) {
            JOptionPane.showMessageDialog(this, "当前没有可导出的预警记录。", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        ClassOption option = (ClassOption) classCombo.getSelectedItem();
        String code = option == null ? "all" : option.schoolClass().getCode();
        CsvExportHelper.exportTable(this, "warnings_" + code + ".csv", tablePanel.getTable());
    }

    private static boolean isWarningStatus(WarningLevel level) {
        return level == WarningLevel.SEVERE
                || level == WarningLevel.MODERATE
                || level == WarningLevel.MILD;
    }

    private record ClassOption(SchoolClass schoolClass) {
        @Override
        public String toString() {
            return schoolClass.getCode() + " " + schoolClass.getName();
        }
    }

    private record LevelFilterItem(WarningLevel level, String label) {
        @Override
        public String toString() {
            return label;
        }
    }
}
