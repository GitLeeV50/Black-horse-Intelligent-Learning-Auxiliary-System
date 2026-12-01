package com.pdc.learning.ui.gui.dialog;

import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.exception.DataAccessException;
import com.pdc.learning.model.ClassCourse;
import com.pdc.learning.model.Employee;
import com.pdc.learning.service.TeachingService;
import com.pdc.learning.ui.gui.ThemeSupport;
import com.pdc.learning.ui.gui.component.ValidationSupport;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.Objects;

/**
 * UC-08 指派或改派教学任务任课教师模态对话框。
 */
public class AssignTeacherDialog extends JDialog {

    private final TeachingService teachingService;
    private final ClassCourse target;
    private final String className;
    private final String courseName;
    private final List<Employee> teachers;
    private final Runnable onSaved;

    private final JLabel bannerLabel = new JLabel();
    private final JComboBox<TeacherItem> teacherCombo = new JComboBox<>();

    public AssignTeacherDialog(Frame owner,
                               TeachingService teachingService,
                               ClassCourse target,
                               String className,
                               String courseName,
                               List<Employee> teachers,
                               Runnable onSaved) {
        super(owner, "指派任课教师", true);
        this.teachingService = Objects.requireNonNull(teachingService, "teachingService");
        this.target = Objects.requireNonNull(target, "target");
        this.className = Objects.requireNonNull(className, "className");
        this.courseName = Objects.requireNonNull(courseName, "courseName");
        this.teachers = Objects.requireNonNull(teachers, "teachers");
        this.onSaved = Objects.requireNonNull(onSaved, "onSaved");
        initUi();
        pack();
        setResizable(false);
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

        bannerLabel.setVisible(false);

        JPanel header = new JPanel(new BorderLayout(0, 8));
        header.setOpaque(false);
        JLabel title = new JLabel("为教学任务指派 / 改派任课教师");
        title.setFont(ThemeSupport.FONT_SECTION);
        title.setForeground(ThemeSupport.TEXT_PRIMARY);
        header.add(title, BorderLayout.NORTH);
        header.add(bannerLabel, BorderLayout.CENTER);

        DefaultComboBoxModel<TeacherItem> model = new DefaultComboBoxModel<>();
        model.addElement(new TeacherItem(null, "待分配（取消指派）"));
        int selectedIndex = 0;
        for (int i = 0; i < teachers.size(); i++) {
            Employee teacher = teachers.get(i);
            model.addElement(new TeacherItem(teacher.getId(), teacher.getName() + "（" + teacher.getUsername() + "）"));
            if (Objects.equals(target.getTeacherId(), teacher.getId())) {
                selectedIndex = i + 1;
            }
        }
        teacherCombo.setModel(model);
        teacherCombo.setSelectedIndex(selectedIndex);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        addReadOnlyRow(form, 0, "所属班级：", className);
        addReadOnlyRow(form, 1, "开设课程：", courseName);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(6, 0, 4, 12);
        JLabel label = new JLabel("任课教师：");
        label.setFont(ThemeSupport.FONT_BODY);
        form.add(label, gbc);

        gbc = new GridBagConstraints();
        gbc.gridx = 1;
        gbc.gridy = 2;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.insets = new Insets(6, 0, 4, 0);
        form.add(teacherCombo, gbc);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton cancelBtn = new JButton("取消");
        ThemeSupport.styleSecondaryButton(cancelBtn);
        cancelBtn.addActionListener(e -> dispose());

        JButton saveBtn = new JButton("保存指派");
        ThemeSupport.stylePrimaryButton(saveBtn);
        saveBtn.addActionListener(e -> handleSubmit());
        getRootPane().setDefaultButton(saveBtn);

        actions.add(cancelBtn);
        actions.add(saveBtn);

        root.add(header, BorderLayout.NORTH);
        root.add(form, BorderLayout.CENTER);
        root.add(actions, BorderLayout.SOUTH);
        setContentPane(root);
    }

    private void addReadOnlyRow(JPanel form, int rowIndex, String key, String value) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = rowIndex;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(4, 0, 4, 12);
        JLabel keyLabel = new JLabel(key);
        keyLabel.setFont(ThemeSupport.FONT_BODY);
        keyLabel.setForeground(ThemeSupport.TEXT_SECONDARY);
        form.add(keyLabel, gbc);

        gbc = new GridBagConstraints();
        gbc.gridx = 1;
        gbc.gridy = rowIndex;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(4, 0, 4, 0);
        JLabel valueLabel = new JLabel(value);
        valueLabel.setFont(ThemeSupport.FONT_BODY_BOLD);
        valueLabel.setForeground(ThemeSupport.TEXT_PRIMARY);
        form.add(valueLabel, gbc);
    }

    private void handleSubmit() {
        ValidationSupport.clearBanner(bannerLabel);
        TeacherItem selected = (TeacherItem) teacherCombo.getSelectedItem();
        Long teacherId = selected == null ? null : selected.id();
        try {
            teachingService.assignTeacher(target.getId(), teacherId);
            onSaved.run();
            dispose();
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
            pack();
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "数据库保存失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "指派教师失败", ex);
        }
    }

    private record TeacherItem(Long id, String label) {
        @Override
        public String toString() {
            return label;
        }
    }
}
