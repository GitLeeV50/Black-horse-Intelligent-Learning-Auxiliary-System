package com.pdc.learning.ui.gui.dialog;

import com.formdev.flatlaf.FlatClientProperties;
import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.exception.DataAccessException;
import com.pdc.learning.model.Course;
import com.pdc.learning.service.CourseService;
import com.pdc.learning.ui.gui.ThemeSupport;
import com.pdc.learning.ui.gui.component.ValidationSupport;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.KeyEvent;
import java.util.Objects;

/**
 * UC-06 新增与编辑课程模态对话框。
 */
public class CourseDialog extends JDialog {

    private final CourseService courseService;
    private final Course existing;
    private final Runnable onSaved;

    private final JLabel bannerLabel = new JLabel();
    private final JTextField codeField = new JTextField(24);
    private final JLabel codeErrorLabel = createInlineErrorLabel();
    private final JTextField nameField = new JTextField(24);
    private final JLabel nameErrorLabel = createInlineErrorLabel();
    private final JTextArea descriptionArea = new JTextArea(4, 24);

    public CourseDialog(Frame owner,
                        CourseService courseService,
                        Course existing,
                        Runnable onSaved) {
        super(owner, existing == null ? "新增课程" : "编辑课程", true);
        this.courseService = Objects.requireNonNull(courseService, "courseService");
        this.existing = existing;
        this.onSaved = Objects.requireNonNull(onSaved, "onSaved");
        initUi();
        populateIfEditing();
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
        JLabel title = new JLabel(existing == null ? "填写课程目录信息" : "编辑课程目录信息");
        title.setFont(ThemeSupport.FONT_SECTION);
        title.setForeground(ThemeSupport.TEXT_PRIMARY);
        header.add(title, BorderLayout.NORTH);
        header.add(bannerLabel, BorderLayout.CENTER);

        codeField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "如：C006");
        nameField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "如：软件工程实践");
        descriptionArea.setLineWrap(true);
        descriptionArea.setWrapStyleWord(true);
        descriptionArea.setFont(ThemeSupport.FONT_BODY);
        JScrollPane descScroll = new JScrollPane(descriptionArea);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        addRow(form, 0, "课程编号*：", codeField, codeErrorLabel, false);
        addRow(form, 1, "课程名称*：", nameField, nameErrorLabel, false);
        addRow(form, 2, "课程简介：", descScroll, null, true);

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

    private void populateIfEditing() {
        if (existing != null) {
            codeField.setText(existing.getCode());
            nameField.setText(existing.getName());
            descriptionArea.setText(existing.getDescription() == null ? "" : existing.getDescription());
        }
    }

    private void addRow(JPanel form, int rowIndex, String labelText, JComponent input, JLabel errorLabel, boolean tall) {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = rowIndex * 2;
        gbc.anchor = tall ? GridBagConstraints.NORTHWEST : GridBagConstraints.WEST;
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
            gbc.insets = new Insets(0, 2, 6, 0);
            form.add(errorLabel, gbc);
        }
    }

    private void handleSubmit() {
        ValidationSupport.clearBanner(bannerLabel);
        ValidationSupport.ValidationSession validation = ValidationSupport.newSession();
        String code = validation.requireNonBlank(codeField, codeErrorLabel, "请输入课程编号");
        String name = validation.requireNonBlank(nameField, nameErrorLabel, "请输入课程名称");
        if (!validation.isValid()) {
            validation.focusFirstInvalid();
            pack();
            return;
        }
        String description = descriptionArea.getText();
        try {
            if (existing == null) {
                courseService.create(code, name, description);
            } else {
                courseService.update(existing.getId(), code, name, description);
            }
            onSaved.run();
            dispose();
        } catch (BusinessException ex) {
            ValidationSupport.showBanner(bannerLabel, ex.getMessage());
            pack();
        } catch (DataAccessException ex) {
            ThemeSupport.showSystemError(this, "数据库保存失败", ex);
        } catch (RuntimeException ex) {
            ThemeSupport.showSystemError(this, "保存课程失败", ex);
        }
    }

    private static JLabel createInlineErrorLabel() {
        JLabel label = new JLabel(" ");
        label.setFont(ThemeSupport.FONT_SMALL);
        label.setForeground(ThemeSupport.DANGER);
        label.setVisible(false);
        return label;
    }
}
