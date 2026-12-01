package com.pdc.learning.ui.gui.event;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;

/**
 * {@link DataChangeNotifier} 观察者模式单元测试（Normal）。
 */
public class DataChangeNotifierTest {

    /**
     * Normal：订阅后仅接收匹配主题的通知；调用注销或 clearAll 后不再触发回调。
     */
    @Test
    public void notifiesSubscribedListenersAndStopsAfterUnsubscribe() throws Exception {
        DataChangeNotifier notifier = DataChangeNotifier.synchronous();
        List<DataChangeTopic> scoreEvents = new ArrayList<>();
        List<DataChangeTopic> studentEvents = new ArrayList<>();

        AutoCloseable scoreSubscription = notifier.subscribe(DataChangeTopic.SCORE, scoreEvents::add);
        notifier.subscribe(DataChangeTopic.STUDENT, studentEvents::add);

        notifier.publish(DataChangeTopic.SCORE);
        assertEquals(List.of(DataChangeTopic.SCORE), scoreEvents);
        assertEquals(0, studentEvents.size());

        scoreSubscription.close();
        notifier.publish(DataChangeTopic.SCORE);
        assertEquals(1, scoreEvents.size());

        notifier.publish(DataChangeTopic.STUDENT);
        assertEquals(List.of(DataChangeTopic.STUDENT), studentEvents);

        notifier.clearAll();
        notifier.publish(DataChangeTopic.STUDENT);
        assertEquals(1, studentEvents.size());
    }
}
