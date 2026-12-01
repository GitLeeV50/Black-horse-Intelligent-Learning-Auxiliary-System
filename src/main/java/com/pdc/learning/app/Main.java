package com.pdc.learning.app;

import com.pdc.learning.exception.DataAccessException;
import com.pdc.learning.persistence.derby.JdbcExceptionTranslator;
import com.pdc.learning.ui.ConsoleIO;

/**
 * 程序入口。默认启动 Swing + FlatLaf GUI，传入 {@code --cui} 可进入控制台模式。
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        ApplicationBootstrap bootstrap = new ApplicationBootstrap();
        try {
            if (hasArg(args, "--cui")) {
                bootstrap.startCui();
            } else {
                bootstrap.start();
            }
        } catch (ConsoleIO.QuitRequestedException e) {
            bootstrap.shutdown();
        } catch (DataAccessException e) {
            if (JdbcExceptionTranslator.isDatabaseLocked(e)) {
                System.err.println("启动失败：系统已在运行中，数据库被占用，请勿重复启动。");
            } else {
                System.err.println("启动失败：" + e.getMessage());
            }
            bootstrap.shutdown();
            System.exit(1);
        }
    }

    private static boolean hasArg(String[] args, String flag) {
        if (args == null) {
            return false;
        }
        for (String arg : args) {
            if (flag.equalsIgnoreCase(arg)) {
                return true;
            }
        }
        return false;
    }
}
