package com.client.mystore.utils.concurrent;

import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Handle representing a submitted background task, supporting cooperative cancellation.
 */
public final class TaskHandle {
    private final AtomicBoolean cancelled = new AtomicBoolean(false);
    private volatile Future<?> future;

    public void attachFuture(Future<?> future) {
        this.future = future;
        if (cancelled.get() && future != null) {
            future.cancel(false);
        }
    }

    public void cancel() {
        cancelled.set(true);
        Future<?> f = this.future;
        if (f != null) {
            f.cancel(false);
        }
    }

    public boolean isCancelled() {
        return cancelled.get();
    }
}
