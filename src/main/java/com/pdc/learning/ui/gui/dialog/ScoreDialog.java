package com.pdc.learning.ui.gui.dialog;

import com.formdev.flatlaf.FlatClientProperties;
import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.exception.DataAccessException;
import com.pdc.learning.model.ClassCourse;
import com.pdc.learning.model.Score;
import com.pdc.learning.model.Student;
import com.pdc.learning.service.ScoreService;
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
import javax.swing.JTextField;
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
 * UC-10 单条成绩录入与修改模态对话框。
 */
public class ScoreDialog extends JDialog {

    private final ScoreService scoreService;
    private final ClassCourse classCourse;
    private final String className;
    private final String courseName;
    private final List<Student> classStudents;
    private final Score existing;
    private final String existingStudentLabel;
    private final Runnable onSaved;

    private final JLabel bannerLabel = new JLabel();
    private final JComboBox<StudentItem> studentCombo = new JComboBox<>();
    private final JTextField scoreField = new JTextField(18);
    private final JLabel studentErrorLabel = createInlineErrorLabel();
    private final JLabel scoreErrorLabel = createInlineErrorLabel();

    public ScoreDialog(Frame owner,
                       ScoreService scoreService,
                       ClassCourse classCourse,
                       String className,
                       String courseName,
                       List<Student> classStudents,
                       Score existing,
                       String existingStudentLabel,
                       Runnable onSaved) {
        super(owner, existing == null ? "单条录入成绩" : "修改成绩", true);
        this.scoreService = Objects.requireNonNull(scoreService, "scoreService");
        this.classCourse = Objects.requireNonNull(classCourse, "classCourse");
        this.className = Objects.requireNonNull(className, "className");
        this.courseName = Objects.requireNonNull(courseName, "courseName");
        this.classStudents = Objects.requireNonNull(classStudents, "classStudents");
        this.existing = existing;
        this.existingStudentLabel = existingStudentLabel;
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
        JLabel title = new JLabel(existing == null ? "录入学生单科成绩（0–100）" : "修改学生成绩（0–100）");
        title.setFont(ThemeSupport.FONT_SECTION);
        title.setForeground(ThemeSupport.TEXT_PRIMARY);
        header.add(title, BorderLayout.NORTH);
        header.add(bannerLabel, BorderLayout.CENTER);

        scoreField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "0–100（支持小数，如 85.5）");
        if (existing != null) {
            scoreField.setText(formatScore(existing.getScore()));
        }

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        addReadOnlyRow(form, 0, "所属班级：", className);
        addReadOnlyRow(form, 1, "教学课程：", courseName);

        if (existing == null) {
            DefaultComboBoxModel<StudentItem> model = new DefaultComboBoxModel<>();
            for (Student student : classStudents) {
                model.addElement(new StudentItem(
                        student.getId(),
                        student.getStudentNo() + "  " + student.getName()));
            }
            studentCombo.setModel(model);
            addFormRow(form, 2, "选择学生*：", studentCombo, studentErrorLabel);
            addFormRow(form, 3, "分数 (0–100)*：", scoreField, scoreErrorLabel);
        } else {
            addReadOnlyRow(form, 2, "学生信息：", existingStudentLabel == null ? "-" : existingStudentLabel);
            addFormRow(form, 3, "分数 (0–100)*：", scoreField, scoreErrorLabel);
        }

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton cancelBtn = new JButton("取消");
        ThemeSupport.styleSecondaryButton(cancelBtn);
        cancelBtn.addActionListener(e -> dispose());

        JButton saveBtn = new JButton("保存成绩");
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

    private void addReadOnlyRow(JPanel form, int logicalRow, String key, String value) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = logicalRow * 2;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(4, 0, 4, 12);
        JLabel keyLabel = new JLabel(key);
        keyLabel.setFont(ThemeSupport.FONT_BODY);
        keyLabel.setForeground(ThemeSupport.TEXT_SECONDARY);
        form.add(keyLabel, gbc);

        gbc = new GridBagConstraints();
        gbc.gridx = 1;
        gbc.gridy = logicalRow * 2;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(4, 0, 4, 0);
        JLabel valLabel = new JLabel(value);
        valLabel.setFont(ThemeSupport.FONT_BODY_BOLD);
        valLabel.setForeground(ThemeSupport.TEXT_PRIMARY);
        form.add(valLabel, gbc);
    }

    private void addFormRow(JPanel form, int logicalRow, String labelText, JComponent input, JLabel errorLabel) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = logicalRow * 2;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(4, 0, 2, 12);
        JLabel label = new JLabel(labelText);
        label.setFont(ThemeSupport.FONT_BODY);
        label.setForeground(ThemeSupport.TEXT_PRIMARY);
        form.add(label, gbc);

        gbc = new GridBagConstraints();
        gbc.gridx = 1;
        gbc.gridy = logicalRow * 2;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.insets = new Insets(4, 0, 2, 0);
        form.add(input, gbc);

        gbc = new GridBagConstraints();
        gbc.gridx = 1;
        gbc.gridy = logicalRow * 2 + 1;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(0, 2, 4, 0);
        form.add(errorLabel, gbc);
    }

    private void handleSubmit() {
        ValidationSupport.clearBanner(bannerLabel);
        ValidationSupport.ValidationSession validation = ValidationSupport.newSession();

        StudentItem selectedStudent = existing == null
                ? validation.requireSelected(studentCombo, studentErrorLabel, "当前班级暂无学生")
                : null;
        Double parsedScore = validation.requireDoubleInRange(
                scoreField, scoreErrorLabel, 0.0, 100.0,
                "请输入分数", "分数必须为 0–100 之间的数字");

        if (!validation.isValid()) {
            validation.focusFirstInvalid();
            pack();
            return;
        }

        try {
            if (existing == null) {
                scoreService.record(selectedStudent.id(), classCourse.getId(), parsedScore);
            } else {
                scoreService.update(existing.getId(), parsedScore);
            }
            onSaved.run();
            dispose();
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
            pack();
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "数据库保存失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "保存成绩失败", ex);
        }
    }

    private static String formatScore(double score) {
        if (score == Math.rint(score)) {
            return String.valueOf((long) score);
        }
        return String.format("%.1f", score);
    }

    private static JLabel createInlineErrorLabel() {
        JLabel label = new JLabel(" ");
        label.setFont(ThemeSupport.FONT_SMALL);
        label.setForeground(ThemeSupport.DANGER);
        label.setVisible(false);
        return label;
    }

    private record StudentItem(long id, String label) {
        @Override
        public String toString() {
            return label;
        }
    }
}
