package com.pdc.learning.ui.gui.dialog;

import com.formdev.flatlaf.FlatClientProperties;
import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.exception.DataAccessException;
import com.pdc.learning.model.Employee;
import com.pdc.learning.model.SchoolClass;
import com.pdc.learning.service.ClassService;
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
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.KeyEvent;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * UC-07 新增与编辑班级模态对话框。
 */
public class ClassDialog extends JDialog {

    private final ClassService classService;
    private final List<Employee> teachers;
    private final SchoolClass existing;
    private final Runnable onSaved;

    private final JLabel bannerLabel = new JLabel();
    private final JTextField codeField = new JTextField(22);
    private final JTextField nameField = new JTextField(22);
    private final JComboBox<TeacherItem> headTeacherCombo = new JComboBox<>();
    private final JTextField startDateField = new JTextField(22);
    private final JTextField endDateField = new JTextField(22);
    private final JTextField capacityField = new JTextField(22);

    private final JLabel codeErrorLabel = createInlineErrorLabel();
    private final JLabel nameErrorLabel = createInlineErrorLabel();
    private final JLabel startDateErrorLabel = createInlineErrorLabel();
    private final JLabel endDateErrorLabel = createInlineErrorLabel();
    private final JLabel capacityErrorLabel = createInlineErrorLabel();

    public ClassDialog(Frame owner,
                       ClassService classService,
                       List<Employee> teachers,
                       SchoolClass existing,
                       Runnable onSaved) {
        super(owner, existing == null ? "新增班级" : "编辑班级", true);
        this.classService = Objects.requireNonNull(classService, "classService");
        this.teachers = Objects.requireNonNull(teachers, "teachers");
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
        JLabel title = new JLabel(existing == null ? "填写班级基础信息（初始状态为 PLANNED）" : "编辑班级资料与容量");
        title.setFont(ThemeSupport.FONT_SECTION);
        title.setForeground(ThemeSupport.TEXT_PRIMARY);
        header.add(title, BorderLayout.NORTH);
        header.add(bannerLabel, BorderLayout.CENTER);

        codeField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "如：CLS-2026-03");
        nameField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "如：计科2603");
        startDateField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "yyyy-MM-dd");
        endDateField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "yyyy-MM-dd");
        capacityField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "正整数，如 40");

        DefaultComboBoxModel<TeacherItem> teacherModel = new DefaultComboBoxModel<>();
        teacherModel.addElement(new TeacherItem(null, "暂不指定"));
        for (Employee teacher : teachers) {
            teacherModel.addElement(new TeacherItem(teacher.getId(), teacher.getName() + "（" + teacher.getUsername() + "）"));
        }
        headTeacherCombo.setModel(teacherModel);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        addRow(form, 0, "班级编号*：", codeField, codeErrorLabel);
        addRow(form, 1, "班级名称*：", nameField, nameErrorLabel);
        addRow(form, 2, "班主任：", headTeacherCombo, null);
        addRow(form, 3, "开班日期*：", startDateField, startDateErrorLabel);
        addRow(form, 4, "结业日期*：", endDateField, endDateErrorLabel);
        addRow(form, 5, "班级容量*：", capacityField, capacityErrorLabel);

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
            LocalDate today = LocalDate.now();
            startDateField.setText(Dates.formatDate(today));
            endDateField.setText(Dates.formatDate(today.plusMonths(4)));
            capacityField.setText("40");
            return;
        }
        codeField.setText(existing.getCode());
        nameField.setText(existing.getName());
        startDateField.setText(Dates.formatDate(existing.getStartDate()));
        endDateField.setText(Dates.formatDate(existing.getEndDate()));
        capacityField.setText(String.valueOf(existing.getCapacity()));

        Long headTeacherId = existing.getHeadTeacherId();
        if (headTeacherId != null) {
            for (int i = 0; i < headTeacherCombo.getItemCount(); i++) {
                TeacherItem item = headTeacherCombo.getItemAt(i);
                if (Objects.equals(item.id(), headTeacherId)) {
                    headTeacherCombo.setSelectedIndex(i);
                    break;
                }
            }
        }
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

        String code = validation.requireNonBlank(codeField, codeErrorLabel, "请输入班级编号");
        String name = validation.requireNonBlank(nameField, nameErrorLabel, "请输入班级名称");
        LocalDate startDate = parseDateField(validation, startDateField, startDateErrorLabel, "请输入开班日期（yyyy-MM-dd）");
        LocalDate endDate = parseDateField(validation, endDateField, endDateErrorLabel, "请输入结业日期（yyyy-MM-dd）");
        if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
            validation.fail(endDateField, endDateErrorLabel, "结业日期不能早于开班日期");
        }
        Integer capacity = validation.requirePositiveInt(
                capacityField, capacityErrorLabel, "请输入班级容量", "班级容量必须为大于 0 的整数");

        if (!validation.isValid()) {
            validation.focusFirstInvalid();
            pack();
            return;
        }

        TeacherItem teacherItem = (TeacherItem) headTeacherCombo.getSelectedItem();
        Long headTeacherId = teacherItem == null ? null : teacherItem.id();

        try {
            if (existing == null) {
                classService.create(code, name, headTeacherId, startDate, endDate, capacity);
            } else {
                classService.update(existing.getId(), code, name, headTeacherId, startDate, endDate, capacity);
            }
            onSaved.run();
            dispose();
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
            pack();
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "数据库保存失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "保存班级失败", ex);
        }
    }

    private static LocalDate parseDateField(ValidationSupport.ValidationSession validation,
                                            JTextField field,
                                            JLabel errorLabel,
                                            String emptyMessage) {
        String text = validation.requireNonBlank(field, errorLabel, emptyMessage);
        if (text == null) {
            return null;
        }
        try {
            LocalDate date = Dates.parseDate(text);
            validation.clear(field, errorLabel);
            return date;
        } catch (BusinessException ex) {
            validation.fail(field, errorLabel, ex.getMessage());
            return null;
        }
    }

    private static JLabel createInlineErrorLabel() {
        JLabel label = new JLabel(" ");
        label.setFont(ThemeSupport.FONT_SMALL);
        label.setForeground(ThemeSupport.DANGER);
        label.setVisible(false);
        return label;
    }

    private record TeacherItem(Long id, String label) {
        @Override
        public String toString() {
            return label;
        }
    }
}
