package com.pdc.learning.ui.gui.component;

import com.formdev.flatlaf.FlatClientProperties;
import com.pdc.learning.ui.gui.ThemeSupport;

import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPasswordField;
import javax.swing.text.JTextComponent;
import java.util.ArrayList;
import java.util.List;

/**
 * 一级字段格式校验与二级业务错误条统一辅助工具。
 * 校验失败时为控件附加 FlatLaf {@code error} 红框与内联红字提示，并将焦点定位于首个出错控件。
 */
public final class ValidationSupport {

    private ValidationSupport() {
    }

    public static ValidationSession newSession() {
        return new ValidationSession();
    }

    public static void setFieldError(JComponent field, JLabel errorLabel, String message) {
        if (field != null) {
            field.putClientProperty(FlatClientProperties.OUTLINE, FlatClientProperties.OUTLINE_ERROR);
        }
        if (errorLabel != null) {
            errorLabel.setText(message);
            errorLabel.setForeground(ThemeSupport.DANGER);
            errorLabel.setVisible(true);
        }
    }

    public static void clearFieldError(JComponent field, JLabel errorLabel) {
        if (field != null) {
            field.putClientProperty(FlatClientProperties.OUTLINE, null);
        }
        if (errorLabel != null) {
            errorLabel.setText(" ");
            errorLabel.setVisible(false);
        }
    }

    public static void showBanner(JLabel banner, String message) {
        if (banner == null) {
            return;
        }
        ThemeSupport.applyErrorBannerStyle(banner);
        banner.setText("<html>" + escapeHtml(message) + "</html>");
        banner.setVisible(true);
    }

    public static void clearBanner(JLabel banner) {
        if (banner == null) {
            return;
        }
        banner.setText("");
        banner.setVisible(false);
    }

    private static String escapeHtml(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }

    /**
     * 一次弹窗提交的校验上下文，收集多个字段错误并在结束后统一聚焦首个非法控件。
     */
    public static final class ValidationSession {

        private final List<JComponent> invalidFields = new ArrayList<>();

        public void clear(JComponent field, JLabel errorLabel) {
            clearFieldError(field, errorLabel);
        }

        public String requireNonBlank(JTextComponent field, JLabel errorLabel, String message) {
            String value = field.getText() == null ? "" : field.getText().trim();
            if (value.isEmpty()) {
                fail(field, errorLabel, message);
                return null;
            }
            clearFieldError(field, errorLabel);
            return value;
        }

        public String requirePasswordNonEmpty(JPasswordField field, JLabel errorLabel, String message) {
            String value = new String(field.getPassword());
            if (value.isEmpty()) {
                fail(field, errorLabel, message);
                return null;
            }
            clearFieldError(field, errorLabel);
            return value;
        }

        public String requirePasswordMinLength(JPasswordField field,
                                               JLabel errorLabel,
                                               int minLength,
                                               String emptyMessage,
                                               String shortMessage) {
            String value = new String(field.getPassword());
            if (value.isEmpty()) {
                fail(field, errorLabel, emptyMessage);
                return null;
            }
            if (value.length() < minLength) {
                fail(field, errorLabel, shortMessage);
                return null;
            }
            clearFieldError(field, errorLabel);
            return value;
        }

        public boolean requirePasswordMatch(JPasswordField confirmField,
                                            String expected,
                                            JLabel errorLabel,
                                            String message) {
            String value = new String(confirmField.getPassword());
            if (expected == null || !expected.equals(value)) {
                fail(confirmField, errorLabel, message);
                return false;
            }
            clearFieldError(confirmField, errorLabel);
            return true;
        }

        public Double requireDoubleInRange(JTextComponent field,
                                           JLabel errorLabel,
                                           double min,
                                           double max,
                                           String emptyMessage,
                                           String invalidMessage) {
            String text = requireNonBlank(field, errorLabel, emptyMessage);
            if (text == null) {
                return null;
            }
            try {
                double parsed = Double.parseDouble(text);
                if (Double.isNaN(parsed) || Double.isInfinite(parsed) || parsed < min || parsed > max) {
                    fail(field, errorLabel, invalidMessage);
                    return null;
                }
                clearFieldError(field, errorLabel);
                return parsed;
            } catch (NumberFormatException e) {
                fail(field, errorLabel, invalidMessage);
                return null;
            }
        }

        public Integer requirePositiveInt(JTextComponent field,
                                          JLabel errorLabel,
                                          String emptyMessage,
                                          String invalidMessage) {
            String text = requireNonBlank(field, errorLabel, emptyMessage);
            if (text == null) {
                return null;
            }
            try {
                int parsed = Integer.parseInt(text);
                if (parsed <= 0) {
                    fail(field, errorLabel, invalidMessage);
                    return null;
                }
                clearFieldError(field, errorLabel);
                return parsed;
            } catch (NumberFormatException e) {
                fail(field, errorLabel, invalidMessage);
                return null;
            }
        }

        public <T> T requireSelected(JComboBox<T> comboBox, JLabel errorLabel, String message) {
            @SuppressWarnings("unchecked")
            T item = (T) comboBox.getSelectedItem();
            if (item == null) {
                fail(comboBox, errorLabel, message);
                return null;
            }
            clearFieldError(comboBox, errorLabel);
            return item;
        }

        public void fail(JComponent field, JLabel errorLabel, String message) {
            setFieldError(field, errorLabel, message);
            if (field != null && !invalidFields.contains(field)) {
                invalidFields.add(field);
            }
        }

        public boolean isValid() {
            return invalidFields.isEmpty();
        }

        public void focusFirstInvalid() {
            if (!invalidFields.isEmpty()) {
                invalidFields.get(0).requestFocusInWindow();
            }
        }
    }
}
