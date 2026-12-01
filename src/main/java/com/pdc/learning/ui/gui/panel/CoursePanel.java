package com.pdc.learning.ui.gui.panel;

import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.exception.DataAccessException;
import com.pdc.learning.model.Course;
import com.pdc.learning.service.CourseService;
import com.pdc.learning.ui.gui.ThemeSupport;
import com.pdc.learning.ui.gui.component.FilterableTablePanel;
import com.pdc.learning.ui.gui.component.ValidationSupport;
import com.pdc.learning.ui.gui.dialog.CourseDialog;
import com.pdc.learning.ui.gui.event.DataChangeNotifier;
import com.pdc.learning.ui.gui.event.DataChangeTopic;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * UC-06 / UC-06a 课程目录面板：管理员支持完整 CRUD，教师自动切换为只读目录查询模式。
 */
public class CoursePanel extends JPanel {

    private final CourseService courseService;
    private final DataChangeNotifier notifier;
    private final boolean readOnly;

    private final JLabel bannerLabel = new JLabel();
    private final FilterableTablePanel tablePanel = new FilterableTablePanel(
            "按课程编号、名称或简介搜索...", "课程编号", "课程名称", "课程简介");
    private List<Course> currentItems = List.of();

    public CoursePanel(CourseService courseService, DataChangeNotifier notifier, boolean readOnly) {
        this.courseService = Objects.requireNonNull(courseService, "courseService");
        this.notifier = Objects.requireNonNull(notifier, "notifier");
        this.readOnly = readOnly;
        initUi();

        notifier.subscribe(DataChangeTopic.COURSE, topic -> reload());
        reload();
    }

    private void initUi() {
        setLayout(new BorderLayout(0, 12));
        setOpaque(false);

        JPanel header = new JPanel(new BorderLayout(8, 8));
        header.setOpaque(false);

        JPanel titleBox = new JPanel(new BorderLayout(0, 4));
        titleBox.setOpaque(false);
        JLabel title = new JLabel(readOnly ? "课程目录（只读）" : "课程目录管理");
        title.setFont(ThemeSupport.FONT_TITLE);
        title.setForeground(ThemeSupport.TEXT_PRIMARY);
        JLabel subtitle = new JLabel(readOnly
                ? "UC-06a 查看课程目录：教师可检索与排序全校课程编码及教学简介。"
                : "UC-06 / UC-06a：维护全校课程目录；已被班级选用或存在成绩记录的课程禁止删除。");
        subtitle.setFont(ThemeSupport.FONT_SMALL);
        subtitle.setForeground(ThemeSupport.TEXT_MUTED);
        titleBox.add(title, BorderLayout.NORTH);
        titleBox.add(subtitle, BorderLayout.SOUTH);

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        toolbar.setOpaque(false);
        if (!readOnly) {
            JButton addBtn = new JButton("新增课程");
            ThemeSupport.stylePrimaryButton(addBtn);
            addBtn.addActionListener(e -> openDialog(null));

            JButton editBtn = new JButton("编辑");
            ThemeSupport.styleSecondaryButton(editBtn);
            editBtn.addActionListener(e -> editSelected());

            JButton deleteBtn = new JButton("删除");
            ThemeSupport.styleDangerButton(deleteBtn);
            deleteBtn.addActionListener(e -> deleteSelected());

            toolbar.add(addBtn);
            toolbar.add(editBtn);
            toolbar.add(deleteBtn);
        }

        JButton refreshBtn = new JButton("刷新");
        ThemeSupport.styleSecondaryButton(refreshBtn);
        refreshBtn.addActionListener(e -> reload());
        toolbar.add(refreshBtn);

        bannerLabel.setVisible(false);
        header.add(titleBox, BorderLayout.CENTER);
        header.add(toolbar, BorderLayout.EAST);
        header.add(bannerLabel, BorderLayout.SOUTH);

        tablePanel.setColumnWidths(120, 220, 520);
        if (!readOnly) {
            tablePanel.addDoubleClickListener(row -> {
                if (row >= 0 && row < currentItems.size()) {
                    openDialog(currentItems.get(row));
                }
            });
        }

        JPanel card = ThemeSupport.createCardPanel(16);
        card.setLayout(new BorderLayout());
        card.add(tablePanel, BorderLayout.CENTER);

        add(header, BorderLayout.NORTH);
        add(card, BorderLayout.CENTER);
    }

    public final void reload() {
        ValidationSupport.clearBanner(bannerLabel);
        try {
            List<Course> courses = courseService.list();
            this.currentItems = courses;
            List<Object[]> rows = new ArrayList<>(courses.size());
            for (Course course : courses) {
                rows.add(new Object[]{
                        course.getCode(),
                        course.getName(),
                        course.getDescription() == null ? "" : course.getDescription()
                });
            }
            tablePanel.setRows(rows);
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "读取课程目录失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "加载课程目录异常", ex);
        }
    }

    private Course getSelectedCourse() {
        int modelRow = tablePanel.getSelectedModelRow();
        if (modelRow < 0 || modelRow >= currentItems.size()) {
            JOptionPane.showMessageDialog(this, "请先在表格中选择一门课程。", "提示", JOptionPane.INFORMATION_MESSAGE);
            return null;
        }
        return currentItems.get(modelRow);
    }

    private void openDialog(Course existing) {
        Frame owner = (Frame) SwingUtilities.getWindowAncestor(this);
        new CourseDialog(owner, courseService, existing,
                () -> notifier.publish(DataChangeTopic.COURSE)).setVisible(true);
    }

    private void editSelected() {
        Course selected = getSelectedCourse();
        if (selected != null) {
            openDialog(selected);
        }
    }

    private void deleteSelected() {
        Course selected = getSelectedCourse();
        if (selected == null) {
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(
                this,
                "确定要删除课程【" + selected.getCode() + " " + selected.getName() + "】吗？",
                "确认删除课程",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        ValidationSupport.clearBanner(bannerLabel);
        try {
            courseService.delete(selected.getId());
            notifier.publish(DataChangeTopic.COURSE);
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "删除课程失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "删除课程异常", ex);
        }
    }
}
