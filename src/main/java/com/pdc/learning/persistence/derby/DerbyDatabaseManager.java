package com.pdc.learning.persistence.derby;

import com.pdc.learning.exception.DataAccessException;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/**
 * Apache Derby 嵌入式数据库连接与事务管理器（通过构造器注入，不使用全局单例）。
 */
public class DerbyDatabaseManager {

    private static final String EMBEDDED_DRIVER = "org.apache.derby.jdbc.EmbeddedDriver";

    private final String jdbcUrl;
    private final String shutdownUrl;
    private final ThreadLocal<Connection> txConnection = new ThreadLocal<>();
    private final AtomicBoolean closed = new AtomicBoolean(false);

    private DerbyDatabaseManager(String jdbcUrl, String shutdownUrl) {
        this.jdbcUrl = Objects.requireNonNull(jdbcUrl, "jdbcUrl");
        this.shutdownUrl = Objects.requireNonNull(shutdownUrl, "shutdownUrl");
        loadEmbeddedDriver();
    }

    /**
     * 生产目录模式：相对 {@code derby.system.home} 的嵌入式数据库路径（例如 {@code db/learning_db}）。
     */
    public static DerbyDatabaseManager forDirectory(String dbName) {
        String normalized = Objects.requireNonNull(dbName, "dbName").trim();
        return new DerbyDatabaseManager(
                "jdbc:derby:" + normalized + ";create=true",
                "jdbc:derby:" + normalized + ";shutdown=true");
    }

    /**
     * JUnit 4 内存隔离模式：使用 {@code jdbc:derby:memory:<dbName>;create=true}，关闭时 {@code drop=true}。
     */
    public static DerbyDatabaseManager forInMemory(String dbName) {
        String normalized = Objects.requireNonNull(dbName, "dbName").trim();
        return new DerbyDatabaseManager(
                "jdbc:derby:memory:" + normalized + ";create=true",
                "jdbc:derby:memory:" + normalized + ";drop=true");
    }

    /**
     * 获取数据库连接。若当前线程处于事务中，则复用事务连接；否则新建连接。
     */
    public Connection getConnection() {
        Connection active = txConnection.get();
        if (active != null) {
            return active;
        }
        try {
            return DriverManager.getConnection(jdbcUrl);
        } catch (SQLException e) {
            throw JdbcExceptionTranslator.translate("连接 Derby 数据库失败", e);
        }
    }

    public boolean isInTransaction() {
        return txConnection.get() != null;
    }

    /**
     * 非事务状态下关闭短连接；事务状态下交由外层 {@link #executeInTransaction(Supplier)} 统一提交并关闭。
     */
    public void closeIfNotInTransaction(Connection connection) {
        if (connection == null || connection == txConnection.get()) {
            return;
        }
        try {
            connection.close();
        } catch (SQLException ignored) {
            // 关闭阶段异常不覆盖业务或查询结果
        }
    }

    /**
     * 在同一数据库事务内执行工作单元，支持同线程重入。
     */
    public <T> T executeInTransaction(Supplier<T> work) {
        if (txConnection.get() != null) {
            return work.get();
        }
        Connection conn;
        try {
            conn = DriverManager.getConnection(jdbcUrl);
        } catch (SQLException e) {
            throw JdbcExceptionTranslator.translate("开启数据库事务失败", e);
        }

        try {
            conn.setAutoCommit(false);
            txConnection.set(conn);
            T result = work.get();
            conn.commit();
            return result;
        } catch (RuntimeException | Error ex) {
            rollbackQuietly(conn);
            throw ex;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw JdbcExceptionTranslator.translate("提交数据库事务失败", e);
        } finally {
            txConnection.remove();
            restoreAutoCommitAndClose(conn);
        }
    }

    /**
     * 幂等关闭当前嵌入式数据库；识别并忽略 Derby 正常的 08006 / XJ015 关闭状态码。
     */
    public void shutdown() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        try {
            DriverManager.getConnection(shutdownUrl);
        } catch (SQLException e) {
            if (!JdbcExceptionTranslator.isExpectedShutdown(e)) {
                System.err.println("警告：关闭 Derby 数据库异常：" + e.getMessage());
            }
        }
    }

    private void loadEmbeddedDriver() {
        try {
            Class.forName(EMBEDDED_DRIVER);
        } catch (ClassNotFoundException e) {
            throw new DataAccessException("未找到 Apache Derby EmbeddedDriver，请检查 derbytools 依赖", e);
        }
    }

    private void rollbackQuietly(Connection conn) {
        try {
            conn.rollback();
        } catch (SQLException ignored) {
            // 保留原始业务或数据库异常
        }
    }

    private void restoreAutoCommitAndClose(Connection conn) {
        try {
            conn.setAutoCommit(true);
        } catch (SQLException ignored) {
            // 忽略清理异常
        }
        try {
            conn.close();
        } catch (SQLException ignored) {
            // 忽略关闭异常
        }
    }
}
