package com.pdc.learning.ui.gui.component;

import com.pdc.learning.ui.gui.ThemeSupport;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/**
 * 纯 Java2D 分数段分布柱状图（&lt;60 / 60–69 / 70–79 / 80–89 / 90–100）。
 */
public class ScoreBarChartPanel extends JPanel {

    private static final String[] BUCKET_LABELS = {
            "<60 (不及格)", "60–69 (及格)", "70–79 (中等)", "80–89 (良好)", "90–100 (优秀)"
    };
    private static final Color[] BUCKET_COLORS = {
            ThemeSupport.DANGER,
            ThemeSupport.WARNING,
            new Color(59, 130, 246),
            ThemeSupport.PRIMARY,
            ThemeSupport.SUCCESS
    };

    private final int[] counts = new int[5];
    private int totalCount = 0;

    public ScoreBarChartPanel() {
        setBackground(ThemeSupport.BG_CARD);
        setBorder(ThemeSupport.createCardBorder(14));
        setPreferredSize(new Dimension(0, 195));
    }

    public void setScores(List<Double> scores) {
        for (int i = 0; i < counts.length; i++) {
            counts[i] = 0;
        }
        totalCount = 0;
        if (scores != null) {
            for (Double s : scores) {
                if (s == null || Double.isNaN(s)) {
                    continue;
                }
                double val = s;
                if (val < 60.0) {
                    counts[0]++;
                } else if (val < 70.0) {
                    counts[1]++;
                } else if (val < 80.0) {
                    counts[2]++;
                } else if (val < 90.0) {
                    counts[3]++;
                } else {
                    counts[4]++;
                }
                totalCount++;
            }
        }
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int width = getWidth();
            int height = getHeight();
            int leftPad = 40;
            int rightPad = 24;
            int topPad = 36;
            int bottomPad = 34;

            g2.setFont(ThemeSupport.FONT_BODY_BOLD);
            g2.setColor(ThemeSupport.TEXT_PRIMARY);
            g2.drawString("分数段分布直方图（共 " + totalCount + " 条成绩）", 16, 24);

            if (totalCount == 0) {
                g2.setFont(ThemeSupport.FONT_BODY);
                g2.setColor(ThemeSupport.TEXT_MUTED);
                String msg = "暂无成绩数据，录入成绩后将自动绘制分数分布图";
                FontMetrics fm = g2.getFontMetrics();
                int x = (width - fm.stringWidth(msg)) / 2;
                int y = height / 2 + fm.getAscent() / 2;
                g2.drawString(msg, Math.max(16, x), y);
                return;
            }

            int plotW = Math.max(100, width - leftPad - rightPad);
            int plotH = Math.max(40, height - topPad - bottomPad);
            int maxCount = 1;
            for (int c : counts) {
                if (c > maxCount) {
                    maxCount = c;
                }
            }

            g2.setColor(ThemeSupport.BORDER_SUBTLE);
            int gridSteps = Math.min(4, maxCount);
            for (int i = 0; i <= gridSteps; i++) {
                int y = topPad + (int) Math.round(plotH * (1.0 - (double) i / gridSteps));
                g2.drawLine(leftPad, y, leftPad + plotW, y);
            }

            int slotW = plotW / counts.length;
            int barW = Math.min(68, Math.max(28, (int) (slotW * 0.46)));
            int baseLineY = topPad + plotH;

            g2.setFont(ThemeSupport.FONT_SMALL);
            FontMetrics fm = g2.getFontMetrics();

            for (int i = 0; i < counts.length; i++) {
                int count = counts[i];
                int barH = count == 0 ? 4 : Math.max(8, (int) Math.round(plotH * ((double) count / maxCount)));
                int centerX = leftPad + i * slotW + slotW / 2;
                int x = centerX - barW / 2;
                int y = baseLineY - barH;

                g2.setColor(count == 0 ? ThemeSupport.BG_SUBTLE : BUCKET_COLORS[i]);
                g2.fill(new RoundRectangle2D.Double(x, y, barW, barH, 8, 8));

                String countText = count + " 人";
                int countW = fm.stringWidth(countText);
                g2.setColor(ThemeSupport.TEXT_PRIMARY);
                g2.drawString(countText, centerX - countW / 2, y - 5);

                String label = BUCKET_LABELS[i];
                int labelW = fm.stringWidth(label);
                g2.setColor(ThemeSupport.TEXT_SECONDARY);
                g2.drawString(label, centerX - labelW / 2, baseLineY + 18);
            }
        } finally {
            g2.dispose();
        }
    }
}
