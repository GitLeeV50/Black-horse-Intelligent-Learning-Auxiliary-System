package com.pdc.learning.persistence.derby;

import com.pdc.learning.exception.BusinessException;
import com.pdc.learning.exception.DataAccessException;

import java.sql.SQLException;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * 将 Apache Derby {@link SQLException} 的 SQLState 翻译为应用层异常。
 */
public final class JdbcExceptionTranslator {

    private static final String SQLSTATE_UNIQUE_VIOLATION = "23505";
    private static final String SQLSTATE_FOREIGN_KEY_VIOLATION = "23503";
    private static final String SQLSTATE_CHECK_VIOLATION = "23513";
    private static final String SQLSTATE_TABLE_ALREADY_EXISTS = "X0Y32";
    private static final String SQLSTATE_DB_LOCKED = "XSDB6";
    private static final String SQLSTATE_DB_SHUTDOWN = "08006";
    private static final String SQLSTATE_ENGINE_SHUTDOWN = "XJ015";

    private JdbcExceptionTranslator() {
    }

    public static RuntimeException translate(String context, SQLException e) {
        if (isDatabaseLocked(e)) {
            return new DataAccessException("数据库已被另一个系统实例占用，请先关闭其他窗口", e);
        }
        String state = findSqlState(e);
        if (SQLSTATE_UNIQUE_VIOLATION.equals(state)) {
            return new BusinessException("数据已存在，违反唯一性约束，请检查编码/名称");
        }
        if (SQLSTATE_FOREIGN_KEY_VIOLATION.equals(state)) {
            return new BusinessException("存在关联数据或引用对象不存在，无法执行此操作");
        }
        if (SQLSTATE_CHECK_VIOLATION.equals(state)) {
            return new BusinessException("输入数据不符合业务取值约束");
        }
        String detail = e.getMessage() == null ? "" : e.getMessage();
        return new DataAccessException(context + "：" + detail, e);
    }

    /**
     * 遍历完整异常链（含 {@code getCause()} 与 {@code getNextException()}），
     * 判断是否为 Derby 多实例文件锁冲突（XSDB6）。
     */
    public static boolean isDatabaseLocked(Throwable root) {
        Set<Throwable> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        return containsLockedError(root, visited);
    }

    public static boolean isTableAlreadyExists(SQLException e) {
        return hasSqlState(e, SQLSTATE_TABLE_ALREADY_EXISTS);
    }

    public static boolean isExpectedShutdown(SQLException e) {
        return hasSqlState(e, SQLSTATE_DB_SHUTDOWN) || hasSqlState(e, SQLSTATE_ENGINE_SHUTDOWN);
    }

    private static boolean containsLockedError(Throwable current, Set<Throwable> visited) {
        if (current == null || !visited.add(current)) {
            return false;
        }
        if (current instanceof SQLException sqlEx) {
            if (SQLSTATE_DB_LOCKED.equals(sqlEx.getSQLState())) {
                return true;
            }
            if (containsLockedError(sqlEx.getNextException(), visited)) {
                return true;
            }
        }
        String msg = current.getMessage();
        if (msg != null && msg.contains("Another instance of Derby may have already booted the database")) {
            return true;
        }
        return containsLockedError(current.getCause(), visited);
    }

    private static boolean hasSqlState(SQLException e, String expectedState) {
        SQLException cursor = e;
        while (cursor != null) {
            if (expectedState.equals(cursor.getSQLState())) {
                return true;
            }
            cursor = cursor.getNextException();
        }
        return false;
    }

    private static String findSqlState(SQLException e) {
        SQLException cursor = e;
        while (cursor != null) {
            String state = cursor.getSQLState();
            if (state != null && (SQLSTATE_UNIQUE_VIOLATION.equals(state)
                    || SQLSTATE_FOREIGN_KEY_VIOLATION.equals(state)
                    || SQLSTATE_CHECK_VIOLATION.equals(state))) {
                return state;
            }
            cursor = cursor.getNextException();
        }
        return e.getSQLState();
    }
}
