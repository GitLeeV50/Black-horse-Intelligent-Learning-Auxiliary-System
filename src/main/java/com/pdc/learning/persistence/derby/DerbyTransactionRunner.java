package com.pdc.learning.persistence.derby;

import com.pdc.learning.persistence.TransactionRunner;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * 基于 {@link DerbyDatabaseManager} 的事务执行器实现。
 */
public class DerbyTransactionRunner implements TransactionRunner {

    private final DerbyDatabaseManager dbManager;

    public DerbyTransactionRunner(DerbyDatabaseManager dbManager) {
        this.dbManager = Objects.requireNonNull(dbManager, "dbManager");
    }

    @Override
    public <T> T runInTransaction(Supplier<T> work) {
        return dbManager.executeInTransaction(work);
    }
}
