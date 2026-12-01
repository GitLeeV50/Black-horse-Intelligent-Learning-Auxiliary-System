package com.pdc.learning.ui.gui.event;

import javax.swing.SwingUtilities;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;

/**
 * 观察者模式事件调度器：GUI 面板/对话框在写操作成功后发布主题，
 * 订阅该主题的统计、预警、列表面板自动刷新。
 */
public class DataChangeNotifier {

    private final Executor dispatcher;
    private final Map<DataChangeTopic, CopyOnWriteArrayList<DataChangeListener>> listeners =
            new ConcurrentHashMap<>();

    public DataChangeNotifier(Executor dispatcher) {
        this.dispatcher = Objects.requireNonNull(dispatcher, "dispatcher");
    }

    /**
     * 生产环境调度器：若当前不在 Swing EDT，则通过 {@link SwingUtilities#invokeLater(Runnable)} 派发。
     */
    public static DataChangeNotifier forSwingEdt() {
        return new DataChangeNotifier(task -> {
            if (SwingUtilities.isEventDispatchThread()) {
                task.run();
            } else {
                SwingUtilities.invokeLater(task);
            }
        });
    }

    /**
     * 无头单元测试用同步调度器。
     */
    public static DataChangeNotifier synchronous() {
        return new DataChangeNotifier(Runnable::run);
    }

    public AutoCloseable subscribe(DataChangeTopic topic, DataChangeListener listener) {
        Objects.requireNonNull(topic, "topic");
        Objects.requireNonNull(listener, "listener");
        listeners.computeIfAbsent(topic, ignored -> new CopyOnWriteArrayList<>()).add(listener);
        return () -> unsubscribe(topic, listener);
    }

    public void unsubscribe(DataChangeTopic topic, DataChangeListener listener) {
        if (topic == null || listener == null) {
            return;
        }
        CopyOnWriteArrayList<DataChangeListener> list = listeners.get(topic);
        if (list != null) {
            list.remove(listener);
        }
    }

    public void publish(DataChangeTopic topic) {
        Objects.requireNonNull(topic, "topic");
        CopyOnWriteArrayList<DataChangeListener> targets = listeners.get(topic);
        if (targets == null || targets.isEmpty()) {
            return;
        }
        for (DataChangeListener listener : targets) {
            dispatcher.execute(() -> listener.onDataChanged(topic));
        }
    }

    /**
     * 登出或销毁工作台时统一注销全部订阅者，防止旧面板泄漏或越权刷新。
     */
    public void clearAll() {
        listeners.clear();
    }
}
