package com.pdc.learning.ui.gui.panel;

import com.pdc.learning.dto.ClassStatistics;
import com.pdc.learning.dto.CourseStatistics;
import com.pdc.learning.dto.DataStatus;
import com.pdc.learning.dto.RankEntry;
import com.pdc.learning.dto.ScoreDetail;
import com.pdc.learning.dto.StudentStatistics;
import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.exception.DataAccessException;
import com.pdc.learning.model.SchoolClass;
import com.pdc.learning.model.Score;
import com.pdc.learning.service.ClassService;
import com.pdc.learning.service.ScoreService;
import com.pdc.learning.service.StatisticsService;
import com.pdc.learning.ui.gui.ThemeSupport;
import com.pdc.learning.ui.gui.component.CsvExportHelper;
import com.pdc.learning.ui.gui.component.FilterableTablePanel;
import com.pdc.learning.ui.gui.component.ScoreBarChartPanel;
import com.pdc.learning.ui.gui.component.StatCardPanel;
import com.pdc.learning.ui.gui.component.ValidationSupport;
import com.pdc.learning.ui.gui.event.DataChangeListener;
import com.pdc.learning.ui.gui.event.DataChangeNotifier;
import com.pdc.learning.ui.gui.event.DataChangeTopic;
import com.pdc.learning.util.Dates;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * UC-11 / UC-12 班级与学生统计可视化仪表盘：KPI 指标卡、Java2D 分数分布图、排名表、个人明细与 CSV 导出。
 */
public class StatisticsPanel extends JPanel {

    private final StatisticsService statisticsService;
    private final ClassService classService;
    private final ScoreService scoreService;
    private final DataChangeNotifier notifier;

    private final JLabel bannerLabel = new JLabel();
    private final JComboBox<ClassOption> classCombo = new JComboBox<>();

    private final StatCardPanel studentCountCard = new StatCardPanel("班级人数");
    private final StatCardPanel scoreCountCard = new StatCardPanel("成绩记录");
    private final StatCardPanel averageCard = new StatCardPanel("班级平均分");
    private final StatCardPanel passRateCard = new StatCardPanel("班级及格率");
    private final StatCardPanel rangeCard = new StatCardPanel("最高 / 最低分");
    private final ScoreBarChartPanel chartPanel = new ScoreBarChartPanel();

    private final JTabbedPane tabs = new JTabbedPane();
    private final FilterableTablePanel rankingTablePanel = new FilterableTablePanel(
            "按学号或姓名搜索排名...",
            "排名", "学号", "姓名", "平均分", "不及格门数");
    private final FilterableTablePanel courseStatsTablePanel = new FilterableTablePanel(
            "按课程编号、名称或教师搜索...",
            "课程编号", "课程名称", "任课教师", "成绩数", "平均分", "及格率", "最高分", "最低分");

    private final JLabel studentSummaryLabel = new JLabel("点击左侧排名行查看学生个人各科成绩明细");
    private final DefaultTableModel studentDetailModel;
    private List<RankEntry> currentRankings = List.of();
    private boolean updatingSelector = false;

    public StatisticsPanel(StatisticsService statisticsService,
                           ClassService classService,
                           ScoreService scoreService,
                           DataChangeNotifier notifier) {
        this.statisticsService = Objects.requireNonNull(statisticsService, "statisticsService");
        this.classService = Objects.requireNonNull(classService, "classService");
        this.scoreService = Objects.requireNonNull(scoreService, "scoreService");
        this.notifier = Objects.requireNonNull(notifier, "notifier");

        this.studentDetailModel = new DefaultTableModel(
                new String[]{"修读班级", "课程编号", "课程名称", "成绩", "更新时间"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        initUi();

        DataChangeListener listener = topic -> reloadAll();
        notifier.subscribe(DataChangeTopic.SCORE, listener);
        notifier.subscribe(DataChangeTopic.STUDENT, listener);
        notifier.subscribe(DataChangeTopic.SCHOOL_CLASS, listener);
        notifier.subscribe(DataChangeTopic.CLASS_COURSE, listener);
        notifier.subscribe(DataChangeTopic.COURSE, listener);
        reloadAll();
    }

    private void initUi() {
        setLayout(new BorderLayout(0, 12));
        setOpaque(false);

        JPanel header = new JPanel(new BorderLayout(8, 8));
        header.setOpaque(false);

        JPanel titleBox = new JPanel(new BorderLayout(0, 4));
        titleBox.setOpaque(false);
        JLabel title = new JLabel("统计分析仪表盘");
        title.setFont(ThemeSupport.FONT_TITLE);
        title.setForeground(ThemeSupport.TEXT_PRIMARY);
        JLabel subtitle = new JLabel("UC-11 / UC-12：自动响应成绩、学籍与教学任务变更并重算指标；教师端口径仅汇总本人任课课程。");
        subtitle.setFont(ThemeSupport.FONT_SMALL);
        subtitle.setForeground(ThemeSupport.TEXT_MUTED);
        titleBox.add(title, BorderLayout.NORTH);
        titleBox.add(subtitle, BorderLayout.SOUTH);

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        toolbar.setOpaque(false);
        classCombo.addActionListener(e -> {
            if (!updatingSelector) {
                reloadClassStatistics();
            }
        });

        JButton exportBtn = new JButton("导出当前 CSV");
        ThemeSupport.styleSecondaryButton(exportBtn);
        exportBtn.addActionListener(e -> exportCurrentTabCsv());

        JButton refreshBtn = new JButton("刷新");
        ThemeSupport.styleSecondaryButton(refreshBtn);
        refreshBtn.addActionListener(e -> reloadAll());

        toolbar.add(new JLabel("统计班级："));
        toolbar.add(classCombo);
        toolbar.add(exportBtn);
        toolbar.add(refreshBtn);

        bannerLabel.setVisible(false);
        header.add(titleBox, BorderLayout.CENTER);
        header.add(toolbar, BorderLayout.EAST);
        header.add(bannerLabel, BorderLayout.SOUTH);

        JPanel topMetrics = new JPanel();
        topMetrics.setLayout(new BoxLayout(topMetrics, BoxLayout.Y_AXIS));
        topMetrics.setOpaque(false);

        JPanel cardRow = new JPanel(new GridLayout(1, 5, 10, 0));
        cardRow.setOpaque(false);
        cardRow.add(studentCountCard);
        cardRow.add(scoreCountCard);
        cardRow.add(averageCard);
        cardRow.add(passRateCard);
        cardRow.add(rangeCard);

        topMetrics.add(cardRow);
        topMetrics.add(Box.createVerticalStrut(10));
        topMetrics.add(chartPanel);

        rankingTablePanel.setColumnWidths(55, 90, 85, 75, 85);
        rankingTablePanel.addSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                loadSelectedStudentDetail();
            }
        });

        JTable detailTable = new JTable(studentDetailModel);
        ThemeSupport.styleTable(detailTable);
        JScrollPane detailScroll = new JScrollPane(detailTable);
        detailScroll.setBorder(BorderFactory.createLineBorder(ThemeSupport.BORDER_SUBTLE, 1));

        JPanel detailPanel = ThemeSupport.createCardPanel(14);
        detailPanel.setLayout(new BorderLayout(0, 8));
        JLabel detailTitle = new JLabel("学生个人成绩明细（UC-12）");
        detailTitle.setFont(ThemeSupport.FONT_SECTION);
        detailTitle.setForeground(ThemeSupport.TEXT_PRIMARY);
        studentSummaryLabel.setFont(ThemeSupport.FONT_SMALL);
        studentSummaryLabel.setForeground(ThemeSupport.TEXT_SECONDARY);

        JPanel detailHeader = new JPanel(new BorderLayout(0, 4));
        detailHeader.setOpaque(false);
        detailHeader.add(detailTitle, BorderLayout.NORTH);
        detailHeader.add(studentSummaryLabel, BorderLayout.SOUTH);

        detailPanel.add(detailHeader, BorderLayout.NORTH);
        detailPanel.add(detailScroll, BorderLayout.CENTER);

        JPanel rankingContainer = ThemeSupport.createCardPanel(12);
        rankingContainer.setLayout(new BorderLayout());
        rankingContainer.add(rankingTablePanel, BorderLayout.CENTER);

        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, rankingContainer, detailPanel);
        splitPane.setResizeWeight(0.52);
        splitPane.setBorder(null);
        splitPane.setOpaque(false);

        JPanel courseContainer = ThemeSupport.createCardPanel(14);
        courseContainer.setLayout(new BorderLayout());
        courseStatsTablePanel.setColumnWidths(90, 150, 100, 75, 80, 80, 75, 75);
        courseContainer.add(courseStatsTablePanel, BorderLayout.CENTER);

        tabs.setOpaque(false);
        tabs.addTab("班级排名与学生个人明细", splitPane);
        tabs.addTab("各课程统计汇总", courseContainer);

        JPanel body = new JPanel(new BorderLayout(0, 12));
        body.setOpaque(false);
        body.add(topMetrics, BorderLayout.NORTH);
        body.add(tabs, BorderLayout.CENTER);

        add(header, BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);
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
            reloadClassStatistics();
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "读取统计班级失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "加载统计仪表盘异常", ex);
        }
    }

    private void reloadClassStatistics() {
        ValidationSupport.clearBanner(bannerLabel);
        ClassOption option = (ClassOption) classCombo.getSelectedItem();
        if (option == null) {
            clearStatisticsView();
            return;
        }
        try {
            long classId = option.schoolClass().getId();
            ClassStatistics stats = statisticsService.classStatistics(classId);

            studentCountCard.setValue(stats.studentCount() + " 人", option.schoolClass().getCode(), ThemeSupport.TEXT_PRIMARY);
            scoreCountCard.setValue(stats.scoreCount() + " 条", "可见课程 " + stats.courses().size() + " 门", ThemeSupport.PRIMARY);
            if (stats.dataStatus() == DataStatus.AVAILABLE) {
                averageCard.setValue(formatDecimal(stats.average()), "总分均值（0–100）",
                        stats.average() < 60 ? ThemeSupport.DANGER : ThemeSupport.PRIMARY);
                passRateCard.setValue(formatDecimal(stats.passRate()) + "%", "≥ 60 分占比",
                        stats.passRate() < 60 ? ThemeSupport.DANGER : ThemeSupport.SUCCESS);
                rangeCard.setValue(formatDecimal(stats.highest()) + " / " + formatDecimal(stats.lowest()),
                        "最高分 / 最低分", ThemeSupport.TEXT_PRIMARY);
            } else {
                averageCard.setValue("-", "暂无有效成绩", ThemeSupport.TEXT_MUTED);
                passRateCard.setValue("-", "数据不足", ThemeSupport.TEXT_MUTED);
                rangeCard.setValue("- / -", "数据不足", ThemeSupport.TEXT_MUTED);
            }

            List<Double> allScores = new ArrayList<>();
            List<Object[]> courseRows = new ArrayList<>(stats.courses().size());
            for (CourseStatistics cs : stats.courses()) {
                for (Score score : scoreService.listByClassCourse(cs.classCourseId())) {
                    allScores.add(score.getScore());
                }
                boolean avail = cs.dataStatus() == DataStatus.AVAILABLE;
                courseRows.add(new Object[]{
                        cs.courseCode(),
                        cs.courseName(),
                        cs.teacherName(),
                        cs.scoreCount(),
                        avail ? formatDecimal(cs.average()) : "-",
                        avail ? formatDecimal(cs.passRate()) + "%" : "-",
                        avail ? formatDecimal(cs.highest()) : "-",
                        avail ? formatDecimal(cs.lowest()) : "-"
                });
            }
            chartPanel.setScores(allScores);
            courseStatsTablePanel.setRows(courseRows);

            List<RankEntry> rankings = statisticsService.classRanking(classId);
            this.currentRankings = rankings;
            List<Object[]> rankRows = new ArrayList<>(rankings.size());
            for (RankEntry entry : rankings) {
                rankRows.add(new Object[]{
                        entry.rank(),
                        entry.studentNo(),
                        entry.name(),
                        formatDecimal(entry.average()),
                        entry.failedCount()
                });
            }
            rankingTablePanel.setRows(rankRows);
            if (!rankings.isEmpty() && rankingTablePanel.getTable().getRowCount() > 0) {
                rankingTablePanel.getTable().setRowSelectionInterval(0, 0);
                loadSelectedStudentDetail();
            } else {
                clearStudentDetail();
            }
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "读取班级统计失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "计算班级统计异常", ex);
        }
    }

    private void loadSelectedStudentDetail() {
        int modelRow = rankingTablePanel.getSelectedModelRow();
        if (modelRow < 0 || modelRow >= currentRankings.size()) {
            clearStudentDetail();
            return;
        }
        RankEntry entry = currentRankings.get(modelRow);
        try {
            StudentStatistics detail = statisticsService.studentStatistics(entry.studentId());
            String rankText = detail.rank() != null
                    ? "第 " + detail.rank() + " 名"
                    : (detail.rankNote() == null ? "-" : detail.rankNote());
            studentSummaryLabel.setText(detail.studentNo() + " " + detail.name()
                    + "  |  均分：" + (detail.average() == null ? "-" : formatDecimal(detail.average()))
                    + "  |  班排：" + rankText
                    + "  |  不及格：" + (detail.failedCount() == null ? 0 : detail.failedCount()) + " 门");

            studentDetailModel.setRowCount(0);
            for (ScoreDetail sd : detail.details()) {
                studentDetailModel.addRow(new Object[]{
                        sd.className(),
                        sd.courseCode(),
                        sd.courseName(),
                        formatDecimal(sd.score()),
                        Dates.formatDateTime(sd.updatedAt())
                });
            }
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "读取学生明细失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "加载学生明细异常", ex);
        }
    }

    private void clearStatisticsView() {
        studentCountCard.setValue("-", "暂无班级", ThemeSupport.TEXT_MUTED);
        scoreCountCard.setValue("-", "", ThemeSupport.TEXT_MUTED);
        averageCard.setValue("-", "", ThemeSupport.TEXT_MUTED);
        passRateCard.setValue("-", "", ThemeSupport.TEXT_MUTED);
        rangeCard.setValue("- / -", "", ThemeSupport.TEXT_MUTED);
        chartPanel.setScores(List.of());
        courseStatsTablePanel.setRows(List.of());
        currentRankings = List.of();
        rankingTablePanel.setRows(List.of());
        clearStudentDetail();
    }

    private void clearStudentDetail() {
        studentSummaryLabel.setText("点击左侧排名行查看学生个人各科成绩明细");
        studentDetailModel.setRowCount(0);
    }

    private void exportCurrentTabCsv() {
        ClassOption option = (ClassOption) classCombo.getSelectedItem();
        String code = option == null ? "all" : option.schoolClass().getCode();
        boolean courseTab = tabs.getSelectedIndex() == 1;
        JTable targetTable = courseTab ? courseStatsTablePanel.getTable() : rankingTablePanel.getTable();
        if (targetTable.getRowCount() == 0) {
            JOptionPane.showMessageDialog(this, "当前视图没有可导出的统计数据。", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        String fileName = (courseTab ? "course_stats_" : "class_ranking_") + code + ".csv";
        CsvExportHelper.exportTable(this, fileName, targetTable);
    }

    private static String formatDecimal(Double value) {
        return value == null ? "-" : String.format("%.1f", value);
    }

    private record ClassOption(SchoolClass schoolClass) {
        @Override
        public String toString() {
            return schoolClass.getCode() + " " + schoolClass.getName();
        }
    }
}
