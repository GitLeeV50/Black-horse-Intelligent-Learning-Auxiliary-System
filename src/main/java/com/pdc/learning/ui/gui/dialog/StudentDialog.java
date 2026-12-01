package com.pdc.learning.ui.gui.dialog;

import com.formdev.flatlaf.FlatClientProperties;
import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.exception.DataAccessException;
import com.pdc.learning.model.SchoolClass;
import com.pdc.learning.model.Student;
import com.pdc.learning.model.enums.Gender;
import com.pdc.learning.service.StudentService;
import com.pdc.learning.ui.gui.ThemeSupport;
import com.pdc.learning.ui.gui.component.ValidationSupport;
import com.pdc.learning.util.Dates;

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
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.KeyEvent;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * UC-09 新增与编辑学生学籍模态对话框。
 */
public class StudentDialog extends JDialog {

    private final StudentService studentService;
    private final List<SchoolClass> classes;
    private final Map<Long, Integer> classStudentCounts;
    private final Student existing;
    private final Runnable onSaved;

    private final JLabel bannerLabel = new JLabel();
    private final JTextField studentNoField = new JTextField(22);
    private final JTextField nameField = new JTextField(22);
    private final JComboBox<Gender> genderCombo = new JComboBox<>(Gender.values());
    private final JTextField phoneField = new JTextField(22);
    private final JComboBox<ClassItem> classCombo = new JComboBox<>();
    private final JTextField enrollmentDateField = new JTextField(22);

    private final JLabel studentNoErrorLabel = createInlineErrorLabel();
    private final JLabel nameErrorLabel = createInlineErrorLabel();
    private final JLabel classErrorLabel = createInlineErrorLabel();
    private final JLabel enrollmentDateErrorLabel = createInlineErrorLabel();

    public StudentDialog(Frame owner,
                         StudentService studentService,
                         List<SchoolClass> classes,
                         Map<Long, Integer> classStudentCounts,
                         Student existing,
                         Runnable onSaved) {
        super(owner, existing == null ? "新增学生" : "编辑学生资料", true);
        this.studentService = Objects.requireNonNull(studentService, "studentService");
        this.classes = Objects.requireNonNull(classes, "classes");
        this.classStudentCounts = Objects.requireNonNull(classStudentCounts, "classStudentCounts");
        this.existing = existing;
        this.onSaved = Objects.requireNonNull(onSaved, "onSaved");
        initUi();
        populateFields();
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
        JLabel title = new JLabel(existing == null ? "登记新入学学生档案" : "修改学生姓名、性别与联系方式（转班请用【学生转班】）");
        title.setFont(ThemeSupport.FONT_SECTION);
        title.setForeground(ThemeSupport.TEXT_PRIMARY);
        header.add(title, BorderLayout.NORTH);
        header.add(bannerLabel, BorderLayout.CENTER);

        studentNoField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "如：2026031");
        nameField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "请输入学生姓名");
        phoneField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "选填，如 13900000031");
        enrollmentDateField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "yyyy-MM-dd");

        genderCombo.setRenderer((list, value, index, isSelected, cellHasFocus) ->
                renderComboLabel(list, formatGender(value), isSelected));

        DefaultComboBoxModel<ClassItem> classModel = new DefaultComboBoxModel<>();
        for (SchoolClass schoolClass : classes) {
            if (schoolClass.canAcceptStudent()) {
                int count = classStudentCounts.getOrDefault(schoolClass.getId(), 0);
                String text = schoolClass.getCode() + " " + schoolClass.getName()
                        + "（" + count + "/" + schoolClass.getCapacity() + "）";
                classModel.addElement(new ClassItem(schoolClass.getId(), text));
            }
        }
        classCombo.setModel(classModel);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        int row = 0;
        addRow(form, row++, existing == null ? "学号*：" : "学号：", studentNoField, studentNoErrorLabel);
        addRow(form, row++, "姓名*：", nameField, nameErrorLabel);
        addRow(form, row++, "性别：", genderCombo, null);
        addRow(form, row++, "手机号：", phoneField, null);
        if (existing == null) {
            addRow(form, row++, "入读班级*：", classCombo, classErrorLabel);
            addRow(form, row, "入学日期*：", enrollmentDateField, enrollmentDateErrorLabel);
        }

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton cancelBtn = new JButton("取消");
        ThemeSupport.styleSecondaryButton(cancelBtn);
        cancelBtn.addActionListener(e -> dispose());

        JButton saveBtn = new JButton("保存");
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

    private void populateFields() {
        if (existing == null) {
            genderCombo.setSelectedItem(Gender.UNKNOWN);
            enrollmentDateField.setText(Dates.formatDate(LocalDate.now()));
            return;
        }
        studentNoField.setText(existing.getStudentNo());
        studentNoField.setEditable(false);
        nameField.setText(existing.getName());
        genderCombo.setSelectedItem(existing.getGender() != null ? existing.getGender() : Gender.UNKNOWN);
        phoneField.setText(existing.getPhone() == null ? "" : existing.getPhone());
    }

    private void addRow(JPanel form, int rowIndex, String labelText, JComponent input, JLabel errorLabel) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = rowIndex * 2;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(4, 0, 2, 12);
        JLabel label = new JLabel(labelText);
        label.setFont(ThemeSupport.FONT_BODY);
        label.setForeground(ThemeSupport.TEXT_PRIMARY);
        form.add(label, gbc);

        gbc = new GridBagConstraints();
        gbc.gridx = 1;
        gbc.gridy = rowIndex * 2;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.insets = new Insets(4, 0, 2, 0);
        form.add(input, gbc);

        if (errorLabel != null) {
            gbc = new GridBagConstraints();
            gbc.gridx = 1;
            gbc.gridy = rowIndex * 2 + 1;
            gbc.anchor = GridBagConstraints.WEST;
            gbc.insets = new Insets(0, 2, 4, 0);
            form.add(errorLabel, gbc);
        }
    }

    private void handleSubmit() {
        ValidationSupport.clearBanner(bannerLabel);
        ValidationSupport.ValidationSession validation = ValidationSupport.newSession();

        String studentNo = existing == null
                ? validation.requireNonBlank(studentNoField, studentNoErrorLabel, "请输入学号")
                : existing.getStudentNo();
        String name = validation.requireNonBlank(nameField, nameErrorLabel, "请输入学生姓名");

        ClassItem selectedClass = null;
        LocalDate enrollmentDate = null;
        if (existing == null) {
            selectedClass = validation.requireSelected(classCombo, classErrorLabel, "暂无可接收学生的班级");
            String dateText = validation.requireNonBlank(
                    enrollmentDateField, enrollmentDateErrorLabel, "请输入入学日期（yyyy-MM-dd）");
            if (dateText != null) {
                try {
                    enrollmentDate = Dates.parseDate(dateText);
                    validation.clear(enrollmentDateField, enrollmentDateErrorLabel);
                } catch (BusinessException ex) {
                    validation.fail(enrollmentDateField, enrollmentDateErrorLabel, ex.getMessage());
                }
            }
        }

        if (!validation.isValid()) {
            validation.focusFirstInvalid();
            pack();
            return;
        }

        Gender gender = (Gender) genderCombo.getSelectedItem();
        String phone = phoneField.getText();

        try {
            if (existing == null) {
                studentService.create(studentNo, name, gender, phone, selectedClass.id(), enrollmentDate);
            } else {
                studentService.update(existing.getId(), name, gender, phone);
            }
            onSaved.run();
            dispose();
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
            pack();
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "数据库保存失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "保存学生失败", ex);
        }
    }

    private static Component renderComboLabel(javax.swing.JList<?> list, String text, boolean isSelected) {
        JLabel label = new JLabel(text);
        label.setOpaque(true);
        label.setFont(ThemeSupport.FONT_BODY);
        label.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        if (isSelected) {
            label.setBackground(list.getSelectionBackground());
            label.setForeground(list.getSelectionForeground());
        } else {
            label.setBackground(list.getBackground());
            label.setForeground(list.getForeground());
        }
        return label;
    }

    private static String formatGender(Gender gender) {
        if (gender == null) {
            return "";
        }
        return switch (gender) {
            case MALE -> "男 (MALE)";
            case FEMALE -> "女 (FEMALE)";
            case OTHER -> "其他 (OTHER)";
            case UNKNOWN -> "未知 (UNKNOWN)";
        };
    }

    private static JLabel createInlineErrorLabel() {
        JLabel label = new JLabel(" ");
        label.setFont(ThemeSupport.FONT_SMALL);
        label.setForeground(ThemeSupport.DANGER);
        label.setVisible(false);
        return label;
    }

    private record ClassItem(long id, String label) {
        @Override
        public String toString() {
            return label;
        }
    }
}
