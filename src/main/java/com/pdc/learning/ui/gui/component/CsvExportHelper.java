package com.pdc.learning.ui.gui.component;

import com.pdc.learning.ui.gui.ThemeSupport;
import com.pdc.learning.util.CsvUtil;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.TableColumnModel;
import java.awt.Component;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 报表与成绩 UTF-8（含 BOM）CSV 导出工具，复用 {@link CsvUtil} 转义规则以兼容中文与 Excel 打开。
 */
public final class CsvExportHelper {

    private CsvExportHelper() {
    }

    public static void exportTable(Component parent, String defaultFileName, JTable table) {
        TableColumnModel columnModel = table.getColumnModel();
        int colCount = columnModel.getColumnCount();
        String[] headers = new String[colCount];
        for (int c = 0; c < colCount; c++) {
            Object headerVal = columnModel.getColumn(c).getHeaderValue();
            headers[c] = headerVal == null ? "" : headerVal.toString();
        }
        int rowCount = table.getRowCount();
        List<String[]> rows = new ArrayList<>(rowCount);
        for (int r = 0; r < rowCount; r++) {
            String[] row = new String[colCount];
            for (int c = 0; c < colCount; c++) {
                Object val = table.getValueAt(r, c);
                row[c] = val == null ? "" : val.toString();
            }
            rows.add(row);
        }
        export(parent, defaultFileName, headers, rows);
    }

    public static void export(Component parent, String defaultFileName, String[] headers, List<String[]> rows) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("导出 CSV 文件");
        chooser.setFileFilter(new FileNameExtensionFilter("CSV 文件 (*.csv)", "csv"));
        String safeDefault = (defaultFileName == null || defaultFileName.isBlank())
                ? "export.csv"
                : defaultFileName;
        if (!safeDefault.toLowerCase().endsWith(".csv")) {
            safeDefault = safeDefault + ".csv";
        }
        chooser.setSelectedFile(new File(safeDefault));

        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File selected = chooser.getSelectedFile();
        Path path = selected.toPath();
        if (!path.getFileName().toString().toLowerCase().endsWith(".csv")) {
            path = path.resolveSibling(path.getFileName() + ".csv");
        }
        if (Files.exists(path)) {
            int overwrite = JOptionPane.showConfirmDialog(
                    parent,
                    "文件已存在，确定要覆盖吗？\n" + path.toAbsolutePath(),
                    "确认覆盖",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE);
            if (overwrite != JOptionPane.YES_OPTION) {
                return;
            }
        }

        // 先写盘并关闭流，确认落盘成功后再提示，避免用户在缓冲区未 flush 时打开空文件
        try (BufferedWriter writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            writer.write('\uFEFF');
            if (headers != null && headers.length > 0) {
                writer.write(CsvUtil.join(headers));
                writer.newLine();
            }
            if (rows != null) {
                for (String[] row : rows) {
                    writer.write(CsvUtil.join(row));
                    writer.newLine();
                }
            }
            writer.flush();
        } catch (IOException ex) {
            ThemeSupport.showSystemError(parent, "导出 CSV 失败", ex);
            return;
        }
        JOptionPane.showMessageDialog(
                parent,
                "已成功导出 " + (rows == null ? 0 : rows.size()) + " 条记录：\n" + path.toAbsolutePath(),
                "导出成功",
                JOptionPane.INFORMATION_MESSAGE);
    }
}
