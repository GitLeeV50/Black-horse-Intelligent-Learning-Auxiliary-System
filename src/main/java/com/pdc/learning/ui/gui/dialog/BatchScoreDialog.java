package com.pdc.learning.ui.gui.dialog;

import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.exception.DataAccessException;
import com.pdc.learning.model.ClassCourse;
import com.pdc.learning.model.Score;
import com.pdc.learning.model.Student;
import com.pdc.learning.service.ScoreService;
import com.pdc.learning.ui.gui.ThemeSupport;
import com.pdc.learning.ui.gui.component.ValidationSupport;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * UC-10a 表格化批量录入成绩模态对话框（落实 UI 评审修订 #1：允许留空跳过，任一非空非法分数阻止整批保存）。
 */
public class BatchScoreDialog extends JDialog {

    private static final int COL_STUDENT_NO = 0;
    private static final int COL_NAME = 1;
    private static final int COL_CURRENT_SCORE = 2;
    private static final int COL_NEW_SCORE = 3;
    private static final int COL_STATUS = 4;

    private final ScoreService scoreService;
    private final ClassCourse classCourse;
    private final String className;
    private final String courseName;
    private final List<Student> classStudents;
    private final Runnable onSaved;

    private final JLabel bannerLabel = new JLabel();
    private final DefaultTableModel model;
    private final JTable table;
    private final Set<Integer> invalidRows = new HashSet<>();

    public BatchScoreDialog(Frame owner,
                            ScoreService scoreService,
                            ClassCourse classCourse,
                            String className,
                            String courseName,
                            List<Student> classStudents,
                            Runnable onSaved) {
        super(owner, "批量录入成绩", true);
        this.scoreService = Objects.requireNonNull(scoreService, "scoreService");
        this.classCourse = Objects.requireNonNull(classCourse, "classCourse");
        this.className = Objects.requireNonNull(className, "className");
        this.courseName = Objects.requireNonNull(courseName, "courseName");
        this.classStudents = Objects.requireNonNull(classStudents, "classStudents");
        this.onSaved = Objects.requireNonNull(onSaved, "onSaved");

        this.model = new DefaultTableModel(
                new String[]{"学号", "姓名", "当前分数", "新分数（0–100，留空跳过）", "校验状态"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return column == COL_NEW_SCORE;
            }
        };
        this.table = new JTable(model);

        initUi();
        loadStudents();
        setSize(new Dimension(780, 540));
        setMinimumSize(new Dimension(680, 440));
        setLocationRelativeTo(owner);
    }

    private void initUi() {
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        getRootPane().registerKeyboardAction(
                e -> dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(ThemeSupport.BG_CARD);
        root.setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));

        JPanel header = new JPanel(new BorderLayout(0, 6));
        header.setOpaque(false);

        JLabel title = new JLabel("批量录入成绩 — " + className + " / " + courseName);
        title.setFont(ThemeSupport.FONT_SECTION);
        title.setForeground(ThemeSupport.TEXT_PRIMARY);

        JLabel hint = new JLabel("操作规则：直接双击或选中“新分数”列输入 0–100；留空自动跳过；若任一非空分数非法将标红全部错行并阻止整批保存。");
        hint.setFont(ThemeSupport.FONT_SMALL);
        hint.setForeground(ThemeSupport.TEXT_MUTED);

        bannerLabel.setVisible(false);

        header.add(title, BorderLayout.NORTH);
        header.add(hint, BorderLayout.CENTER);
        header.add(bannerLabel, BorderLayout.SOUTH);

        ThemeSupport.styleTable(table);
        table.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        table.getColumnModel().getColumn(COL_STUDENT_NO).setPreferredWidth(100);
        table.getColumnModel().getColumn(COL_NAME).setPreferredWidth(100);
        table.getColumnModel().getColumn(COL_CURRENT_SCORE).setPreferredWidth(90);
        table.getColumnModel().getColumn(COL_NEW_SCORE).setPreferredWidth(180);
        table.getColumnModel().getColumn(COL_STATUS).setPreferredWidth(180);

        StatusCellRenderer renderer = new StatusCellRenderer();
        table.getColumnModel().getColumn(COL_NEW_SCORE).setCellRenderer(renderer);
        table.getColumnModel().getColumn(COL_STATUS).setCellRenderer(renderer);

        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setBorder(BorderFactory.createLineBorder(ThemeSupport.BORDER_SUBTLE, 1));

        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        JLabel countLabel = new JLabel("班级学生共 " + classStudents.size() + " 人");
        countLabel.setFont(ThemeSupport.FONT_SMALL);
        countLabel.setForeground(ThemeSupport.TEXT_MUTED);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton clearInputsBtn = new JButton("清空输入");
        ThemeSupport.styleSecondaryButton(clearInputsBtn);
        clearInputsBtn.addActionListener(e -> clearAllInputs());

        JButton cancelBtn = new JButton("取消");
        ThemeSupport.styleSecondaryButton(cancelBtn);
        cancelBtn.addActionListener(e -> dispose());

        JButton saveBtn = new JButton("保存全部");
        ThemeSupport.stylePrimaryButton(saveBtn);
        saveBtn.addActionListener(e -> handleSaveAll());
        getRootPane().setDefaultButton(saveBtn);

        actions.add(clearInputsBtn);
        actions.add(cancelBtn);
        actions.add(saveBtn);

        footer.add(countLabel, BorderLayout.WEST);
        footer.add(actions, BorderLayout.EAST);

        root.add(header, BorderLayout.NORTH);
        root.add(scrollPane, BorderLayout.CENTER);
        root.add(footer, BorderLayout.SOUTH);
        setContentPane(root);
    }

    private void loadStudents() {
        model.setRowCount(0);
        for (Student student : classStudents) {
            Optional<Score> existing = scoreService.findByStudentAndCourse(
                    student.getId(), classCourse.getCourseId());
            String currentScoreText = existing.map(score -> formatScore(score.getScore())).orElse("-");
            model.addRow(new Object[]{
                    student.getStudentNo(),
                    student.getName(),
                    currentScoreText,
                    "",
                    "待填写"
            });
        }
    }

    private void clearAllInputs() {
        if (table.isEditing()) {
            table.getCellEditor().stopCellEditing();
        }
        invalidRows.clear();
        ValidationSupport.clearBanner(bannerLabel);
        for (int r = 0; r < model.getRowCount(); r++) {
            model.setValueAt("", r, COL_NEW_SCORE);
            model.setValueAt("待填写", r, COL_STATUS);
        }
        table.repaint();
    }

    private void handleSaveAll() {
        if (table.isEditing()) {
            table.getCellEditor().stopCellEditing();
        }
        ValidationSupport.clearBanner(bannerLabel);
        invalidRows.clear();

        Map<String, Double> validEntries = new LinkedHashMap<>();
        int firstInvalidRow = -1;

        for (int r = 0; r < model.getRowCount(); r++) {
            Object rawObj = model.getValueAt(r, COL_NEW_SCORE);
            String rawText = rawObj == null ? "" : rawObj.toString().trim();
            String studentNo = String.valueOf(model.getValueAt(r, COL_STUDENT_NO));

            if (rawText.isEmpty()) {
                model.setValueAt("留空跳过", r, COL_STATUS);
                continue;
            }
            Double parsed = tryParseScore(rawText);
            if (parsed == null) {
                invalidRows.add(r);
                if (firstInvalidRow < 0) {
                    firstInvalidRow = r;
                }
                model.setValueAt("错误：需为 0–100 数字", r, COL_STATUS);
            } else {
                validEntries.put(studentNo, parsed);
                model.setValueAt("待保存", r, COL_STATUS);
            }
        }
        table.repaint();

        if (!invalidRows.isEmpty()) {
            String firstNo = String.valueOf(model.getValueAt(firstInvalidRow, COL_STUDENT_NO));
            String firstName = String.valueOf(model.getValueAt(firstInvalidRow, COL_NAME));
            table.setRowSelectionInterval(firstInvalidRow, firstInvalidRow);
            Rectangle cellRect = table.getCellRect(firstInvalidRow, COL_NEW_SCORE, true);
            table.scrollRectToVisible(cellRect);
            ValidationSupport.showBanner(
                    bannerLabel,
                    "发现 " + invalidRows.size() + " 行非法分数（首错行：第 " + (firstInvalidRow + 1)
                            + " 行 " + firstNo + " " + firstName + "），已阻止整批保存，请全部修正后再提交。");
            return;
        }

        if (validEntries.isEmpty()) {
            ValidationSupport.showBanner(bannerLabel, "所有行均已留空，未检测到需要提交的新分数。");
            return;
        }

        try {
            List<String> messages = scoreService.batchRecord(classCourse.getId(), validEntries);
            onSaved.run();
            StringBuilder summary = new StringBuilder();
            int limit = Math.min(messages.size(), 12);
            for (int i = 0; i < limit; i++) {
                summary.append(messages.get(i)).append('\n');
            }
            if (messages.size() > limit) {
                summary.append("……其余 ").append(messages.size() - limit).append(" 条已处理");
            }
            JOptionPane.showMessageDialog(
                    this,
                    "批量录入完成（提交 " + validEntries.size() + " 条）：\n" + summary,
                    "保存成功",
                    JOptionPane.INFORMATION_MESSAGE);
            dispose();
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "数据库保存失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "批量录入失败", ex);
        }
    }

    private static Double tryParseScore(String text) {
        try {
            double val = Double.parseDouble(text);
            if (Double.isNaN(val) || Double.isInfinite(val) || val < 0.0 || val > 100.0) {
                return null;
            }
            return val;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String formatScore(double score) {
        if (score == Math.rint(score)) {
            return String.valueOf((long) score);
        }
        return String.format("%.1f", score);
    }

    private class StatusCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable tbl,
                                                       Object value,
                                                       boolean isSelected,
                                                       boolean hasFocus,
                                                       int row,
                                                       int column) {
            Component comp = super.getTableCellRendererComponent(tbl, value, isSelected, hasFocus, row, column);
            int modelRow = tbl.convertRowIndexToModel(row);
            String status = String.valueOf(model.getValueAt(modelRow, COL_STATUS));
            if (invalidRows.contains(modelRow)) {
                comp.setBackground(ThemeSupport.SEVERE_BG);
                comp.setForeground(ThemeSupport.DANGER);
            } else if (!isSelected) {
                comp.setBackground(ThemeSupport.BG_CARD);
                if ("待保存".equals(status)) {
                    comp.setForeground(ThemeSupport.SUCCESS);
                } else if ("留空跳过".equals(status)) {
                    comp.setForeground(ThemeSupport.TEXT_MUTED);
                } else {
                    comp.setForeground(ThemeSupport.TEXT_PRIMARY);
                }
            }
            return comp;
        }
    }
}
