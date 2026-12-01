package com.pdc.learning.persistence.derby;

import com.pdc.learning.exception.DataAccessException;
import com.pdc.learning.model.Identifiable;
import com.pdc.learning.persistence.Repository;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * 纯 JDBC 仓储模板基类。统一管理 {@link PreparedStatement}、{@code try-with-resources}、
 * 事务连接复用以及 Derby {@code SQLState} 异常翻译。
 *
 * @param <T> 实现 {@link Identifiable} 的领域实体
 */
public abstract class AbstractJdbcDao<T extends Identifiable> implements Repository<T> {

    private final DerbyDatabaseManager dbManager;
    private final String tableName;

    protected AbstractJdbcDao(DerbyDatabaseManager dbManager, String tableName) {
        this.dbManager = Objects.requireNonNull(dbManager, "dbManager");
        this.tableName = Objects.requireNonNull(tableName, "tableName");
    }

    @Override
    public List<T> findAll() {
        return List.copyOf(queryList("SELECT * FROM " + tableName + " ORDER BY id", this::mapRow));
    }

    @Override
    public Optional<T> findById(long id) {
        return queryOne("SELECT * FROM " + tableName + " WHERE id = ?", this::mapRow, id);
    }

    @Override
    public T save(T entity) {
        Objects.requireNonNull(entity, "entity");
        if (entity.getId() == 0) {
            long generatedId = insertAndReturnKey(insertSql(), ps -> bindForInsert(ps, entity));
            return withId(entity, generatedId);
        }
        int updated = executeUpdate(updateSql(), ps -> bindForUpdate(ps, entity));
        if (updated == 0) {
            throw new DataAccessException("更新失败：未找到表 " + tableName + " 中 id=" + entity.getId() + " 的记录");
        }
        return entity;
    }

    @Override
    public void delete(long id) {
        executeUpdate("DELETE FROM " + tableName + " WHERE id = ?", ps -> ps.setLong(1, id));
    }

    @Override
    public void saveAll() {
        // JDBC DAO 每次写操作实时持久化至 Derby，无需全量刷盘
    }

    /**
     * 通用谓词过滤回退实现（全表读取后内存过滤）；热点路径应优先使用子接口专项 SQL。
     */
    @Override
    public List<T> findAll(Predicate<T> filter) {
        Objects.requireNonNull(filter, "filter");
        List<T> result = new ArrayList<>();
        for (T entity : findAll()) {
            if (filter.test(entity)) {
                result.add(entity);
            }
        }
        return result;
    }

    @Override
    public Optional<T> findFirst(Predicate<T> filter) {
        Objects.requireNonNull(filter, "filter");
        for (T entity : findAll()) {
            if (filter.test(entity)) {
                return Optional.of(entity);
            }
        }
        return Optional.empty();
    }

    public int count() {
        return queryInt("SELECT COUNT(*) FROM " + tableName);
    }

    /**
     * 仅供 {@link DerbySeedImporter} 在空库初始化时按显式主键写入种子记录。
     */
    public void insertWithExplicitId(T entity) {
        Objects.requireNonNull(entity, "entity");
        if (entity.getId() <= 0) {
            throw new IllegalArgumentException("显式导入种子记录的 ID 必须为正整数");
        }
        executeUpdate(insertWithIdSql(), ps -> bindForInsertWithId(ps, entity));
    }

    protected abstract String insertSql();

    protected abstract String insertWithIdSql();

    protected abstract String updateSql();

    protected abstract void bindForInsert(PreparedStatement ps, T entity) throws SQLException;

    protected abstract void bindForInsertWithId(PreparedStatement ps, T entity) throws SQLException;

    protected abstract void bindForUpdate(PreparedStatement ps, T entity) throws SQLException;

    protected abstract T mapRow(ResultSet rs) throws SQLException;

    protected abstract T withId(T entity, long id);

    protected List<T> queryList(String sql, RowMapper<T> mapper, Object... params) {
        Connection conn = dbManager.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bindParams(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> results = new ArrayList<>();
                while (rs.next()) {
                    results.add(mapper.map(rs));
                }
                return results;
            }
        } catch (SQLException e) {
            throw JdbcExceptionTranslator.translate("查询表 " + tableName + " 失败", e);
        } finally {
            dbManager.closeIfNotInTransaction(conn);
        }
    }

    protected Optional<T> queryOne(String sql, RowMapper<T> mapper, Object... params) {
        Connection conn = dbManager.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bindParams(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapper.map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw JdbcExceptionTranslator.translate("查询表 " + tableName + " 单条记录失败", e);
        } finally {
            dbManager.closeIfNotInTransaction(conn);
        }
    }

    protected int queryInt(String sql, Object... params) {
        Connection conn = dbManager.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bindParams(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw JdbcExceptionTranslator.translate("统计表 " + tableName + " 失败", e);
        } finally {
            dbManager.closeIfNotInTransaction(conn);
        }
    }

    protected int executeUpdate(String sql, StatementBinder binder) {
        Connection conn = dbManager.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            binder.bind(ps);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw JdbcExceptionTranslator.translate("写入表 " + tableName + " 失败", e);
        } finally {
            dbManager.closeIfNotInTransaction(conn);
        }
    }

    protected long insertAndReturnKey(String sql, StatementBinder binder) {
        Connection conn = dbManager.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            binder.bind(ps);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
                throw new DataAccessException("新增表 " + tableName + " 记录后未返回生成主键");
            }
        } catch (SQLException e) {
            throw JdbcExceptionTranslator.translate("新增表 " + tableName + " 记录失败", e);
        } finally {
            dbManager.closeIfNotInTransaction(conn);
        }
    }

    protected static void setNullableLong(PreparedStatement ps, int index, Long value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.BIGINT);
        } else {
            ps.setLong(index, value);
        }
    }

    protected static Long getNullableLong(ResultSet rs, String column) throws SQLException {
        long value = rs.getLong(column);
        return rs.wasNull() ? null : value;
    }

    protected static Date toSqlDate(LocalDate date) {
        return date == null ? null : Date.valueOf(date);
    }

    protected static LocalDate fromSqlDate(ResultSet rs, String column) throws SQLException {
        Date date = rs.getDate(column);
        return date == null ? null : date.toLocalDate();
    }

    protected static Timestamp toSqlTimestamp(LocalDateTime dateTime) {
        return dateTime == null ? null : Timestamp.valueOf(dateTime);
    }

    protected static LocalDateTime fromSqlTimestamp(ResultSet rs, String column) throws SQLException {
        Timestamp timestamp = rs.getTimestamp(column);
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }

    private void bindParams(PreparedStatement ps, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            ps.setObject(i + 1, params[i]);
        }
    }

    @FunctionalInterface
    protected interface RowMapper<R> {
        R map(ResultSet rs) throws SQLException;
    }

    @FunctionalInterface
    protected interface StatementBinder {
        void bind(PreparedStatement ps) throws SQLException;
    }
}
