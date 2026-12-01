package com.pdc.learning.ui.gui.event;

/**
 * 数据变更观察者接口。由关心特定业务主题的 GUI 面板实现。
 */
@FunctionalInterface
public interface DataChangeListener {

    void onDataChanged(DataChangeTopic topic);
}
