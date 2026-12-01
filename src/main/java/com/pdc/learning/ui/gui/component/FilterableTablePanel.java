package com.pdc.learning.ui.gui.component;

import com.formdev.flatlaf.FlatClientProperties;
import com.pdc.learning.ui.gui.ThemeSupport;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.ListSelectionListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumnModel;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.function.IntPredicate;

/**
 * 可搜索、可点击表头排序、支持扩展筛选控件的通用表格容器。
 */
public class FilterableTablePanel extends JPanel {

    private final DefaultTableModel model;
    private final JTable table;
    private final TableRowSorter<DefaultTableModel> sorter;
    private final JTextField searchField;
    private final JPanel filterControlsPanel;
    private final JLabel statusCountLabel;
    private IntPredicate customRowPredicate;

    public FilterableTablePanel(String searchPlaceholder, String... columnNames) {
        setLayout(new BorderLayout(0, 8));
        setOpaque(false);

        this.model = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        this.table = new JTable(model);
        ThemeSupport.styleTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        this.sorter = new TableRowSorter<>(model);
        table.setRowSorter(sorter);

        JPanel topBar = new JPanel();
        topBar.setLayout(new BoxLayout(topBar, BoxLayout.Y_AXIS));
        topBar.setOpaque(false);

        JPanel searchRow = new JPanel(new BorderLayout(8, 0));
        searchRow.setOpaque(false);

        JPanel leftBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        leftBar.setOpaque(false);

        this.searchField = new JTextField(22);
        searchField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT,
                searchPlaceholder == null ? "输入关键字搜索..." : searchPlaceholder);
        searchField.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);

        JButton clearButton = new JButton("清空");
        ThemeSupport.styleSecondaryButton(clearButton);
        clearButton.addActionListener(e -> {
            searchField.setText("");
            refreshFilter();
        });

        leftBar.add(new JLabel("搜索："));
        leftBar.add(searchField);
        leftBar.add(clearButton);

        // 筛选控件独立成行：搜索行放不下时不再被 FlowLayout 挤出可视区域
        this.filterControlsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filterControlsPanel.setOpaque(false);
        filterControlsPanel.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        filterControlsPanel.setVisible(false);

        this.statusCountLabel = new JLabel("共 0 条");
        statusCountLabel.setFont(ThemeSupport.FONT_SMALL);
        statusCountLabel.setForeground(ThemeSupport.TEXT_MUTED);
        statusCountLabel.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 4));

        searchRow.add(leftBar, BorderLayout.CENTER);
        searchRow.add(statusCountLabel, BorderLayout.EAST);

        topBar.add(searchRow);
        topBar.add(filterControlsPanel);

        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setBorder(BorderFactory.createLineBorder(ThemeSupport.BORDER_SUBTLE, 1));

        add(topBar, BorderLayout.NORTH);
        add(scrollPane, BorderLayout.CENTER);

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                refreshFilter();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                refreshFilter();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                refreshFilter();
            }
        });
    }

    public void addFilterControl(JComponent component) {
        filterControlsPanel.add(component);
        filterControlsPanel.setVisible(filterControlsPanel.getComponentCount() > 0);
        filterControlsPanel.revalidate();
        filterControlsPanel.repaint();
    }

    public void setCustomRowPredicate(IntPredicate predicate) {
        this.customRowPredicate = predicate;
        refreshFilter();
    }

    public void setRows(List<Object[]> rows) {
        int previousRow = getSelectedModelRow();
        model.setRowCount(0);
        if (rows != null) {
            for (Object[] row : rows) {
                model.addRow(row);
            }
        }
        refreshFilter();
        if (previousRow >= 0 && previousRow < model.getRowCount()) {
            int viewRow = table.convertRowIndexToView(previousRow);
            if (viewRow >= 0) {
                table.setRowSelectionInterval(viewRow, viewRow);
            }
        }
    }

    public void refreshFilter() {
        String query = searchField.getText() == null
                ? ""
                : searchField.getText().trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty() && customRowPredicate == null) {
            sorter.setRowFilter(null);
        } else {
            sorter.setRowFilter(new RowFilter<>() {
                @Override
                public boolean include(Entry<? extends DefaultTableModel, ? extends Integer> entry) {
                    int modelRow = entry.getIdentifier();
                    if (customRowPredicate != null && !customRowPredicate.test(modelRow)) {
                        return false;
                    }
                    if (query.isEmpty()) {
                        return true;
                    }
                    for (int i = 0; i < entry.getValueCount(); i++) {
                        Object value = entry.getValue(i);
                        if (value != null && value.toString().toLowerCase(Locale.ROOT).contains(query)) {
                            return true;
                        }
                    }
                    return false;
                }
            });
        }
        updateCountLabel();
    }

    private void updateCountLabel() {
        int visible = table.getRowCount();
        int total = model.getRowCount();
        if (visible == total) {
            statusCountLabel.setText("共 " + total + " 条");
        } else {
            statusCountLabel.setText("显示 " + visible + " / " + total + " 条");
        }
    }

    public int getSelectedModelRow() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            return -1;
        }
        return table.convertRowIndexToModel(viewRow);
    }

    public Object getValueAtModelRow(int modelRow, int column) {
        if (modelRow < 0 || modelRow >= model.getRowCount()) {
            return null;
        }
        return model.getValueAt(modelRow, column);
    }

    public void addSelectionListener(ListSelectionListener listener) {
        table.getSelectionModel().addListSelectionListener(listener);
    }

    public void addDoubleClickListener(IntConsumer modelRowConsumer) {
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int row = getSelectedModelRow();
                    if (row >= 0) {
                        modelRowConsumer.accept(row);
                    }
                }
            }
        });
    }

    public void setColumnWidths(int... widths) {
        TableColumnModel columnModel = table.getColumnModel();
        for (int i = 0; i < widths.length && i < columnModel.getColumnCount(); i++) {
            if (widths[i] > 0) {
                columnModel.getColumn(i).setPreferredWidth(widths[i]);
            }
        }
    }

    public void hideColumn(int columnIndex) {
        if (columnIndex < 0 || columnIndex >= table.getColumnModel().getColumnCount()) {
            return;
        }
        var col = table.getColumnModel().getColumn(columnIndex);
        col.setMinWidth(0);
        col.setMaxWidth(0);
        col.setPreferredWidth(0);
        col.setWidth(0);
    }

    public JTable getTable() {
        return table;
    }

    public DefaultTableModel getModel() {
        return model;
    }
}
