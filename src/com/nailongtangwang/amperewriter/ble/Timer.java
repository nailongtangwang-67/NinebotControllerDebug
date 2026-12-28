package com.nailongtangwang.amperewriter.ble;

public interface Timer {
    void schedule(long delayMillis, Runnable action);
    void clear();
}
