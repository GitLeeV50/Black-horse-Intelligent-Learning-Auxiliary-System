package com.pdc.learning.persistence;

import java.util.function.Supplier;

/**
 * 持久化事务边界抽象。Service 层通过此接口发起原子操作，不直接依赖具体数据库或 JDBC API。
 */
public interface TransactionRunner {

    <T> T runInTransaction(Supplier<T> work);

    default void runInTransaction(Runnable work) {
        runInTransaction(() -> {
            work.run();
            return null;
        });
    }

    /**
     * 无事务上下文时的直接执行实现（用于内存 CSV 仓储或无事务测试替身）。
     */
    static TransactionRunner direct() {
        return new TransactionRunner() {
            @Override
            public <T> T runInTransaction(Supplier<T> work) {
                return work.get();
            }
        };
    }
}
