package com.client.mystore.utils.concurrent;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import java.lang.ref.WeakReference;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Centralized, bounded background execution pools and lifecycle-safe main-thread dispatchers.
 * Prevents unbounded thread/executor creation and keeps SQLite, file I/O, and PDF work off the UI thread.
 */
public final class AppExecutors {

    private static final String TAG = "AppExecutors";
    private static volatile AppExecutors instance;

    private final ExecutorService ioExecutor;
    private final ExecutorService dbWriteExecutor;
    private final ExecutorService pdfExecutor;
    private final Handler mainHandler;

    private AppExecutors() {
        this.mainHandler = new Handler(Looper.getMainLooper());

        this.ioExecutor = new ThreadPoolExecutor(
                2,
                4,
                30L,
                TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(64),
                new NamedThreadFactory("MyStore-IO"),
                new ThreadPoolExecutor.CallerRunsPolicy()
        );

        this.dbWriteExecutor = new ThreadPoolExecutor(
                1,
                1,
                0L,
                TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<>(64),
                new NamedThreadFactory("MyStore-DBWrite"),
                new ThreadPoolExecutor.CallerRunsPolicy()
        );

        this.pdfExecutor = new ThreadPoolExecutor(
                1,
                1,
                30L,
                TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(16),
                new NamedThreadFactory("MyStore-PDF"),
                new ThreadPoolExecutor.DiscardOldestPolicy()
        );
    }

    public static AppExecutors getInstance() {
        if (instance == null) {
            synchronized (AppExecutors.class) {
                if (instance == null) {
                    instance = new AppExecutors();
                }
            }
        }
        return instance;
    }

    public ExecutorService io() {
        return ioExecutor;
    }

    public ExecutorService dbWrite() {
        return dbWriteExecutor;
    }

    public ExecutorService pdf() {
        return pdfExecutor;
    }

    public void postToMain(@NonNull Runnable runnable) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            runnable.run();
        } else {
            mainHandler.post(runnable);
        }
    }

    public <T> TaskHandle executeIo(@NonNull Callable<T> task, @Nullable TaskCallback<T> callback) {
        return submit(ioExecutor, task, callback, null, null);
    }

    public <T> TaskHandle executeDbWrite(@NonNull Callable<T> task, @Nullable TaskCallback<T> callback) {
        return submit(dbWriteExecutor, task, callback, null, null);
    }

    public <T> TaskHandle executeForFragment(@NonNull Fragment fragment,
                                             @NonNull Callable<T> task,
                                             @NonNull TaskCallback<T> callback) {
        return submit(ioExecutor, task, callback, new WeakReference<>(fragment), null);
    }

    public <T> TaskHandle executeForActivity(@NonNull Activity activity,
                                             @NonNull Callable<T> task,
                                             @NonNull TaskCallback<T> callback) {
        return submit(ioExecutor, task, callback, null, new WeakReference<>(activity));
    }

    private <T> TaskHandle submit(@NonNull ExecutorService pool,
                                  @NonNull Callable<T> task,
                                  @Nullable TaskCallback<T> callback,
                                  @Nullable WeakReference<Fragment> fragmentRef,
                                  @Nullable WeakReference<Activity> activityRef) {
        TaskHandle handle = new TaskHandle();
        Future<?> future = pool.submit(() -> {
            if (handle.isCancelled()) return;
            try {
                T result = task.call();
                if (handle.isCancelled()) return;
                if (callback != null) {
                    mainHandler.post(() -> {
                        if (handle.isCancelled() || !isTargetAlive(fragmentRef, activityRef)) {
                            return;
                        }
                        callback.onSuccess(result);
                    });
                }
            } catch (Exception e) {
                Log.e(TAG, "Background task failed", e);
                if (handle.isCancelled()) return;
                if (callback != null) {
                    mainHandler.post(() -> {
                        if (handle.isCancelled() || !isTargetAlive(fragmentRef, activityRef)) {
                            return;
                        }
                        callback.onError(e);
                    });
                }
            }
        });
        handle.attachFuture(future);
        return handle;
    }

    private boolean isTargetAlive(@Nullable WeakReference<Fragment> fragmentRef,
                                  @Nullable WeakReference<Activity> activityRef) {
        if (fragmentRef != null) {
            Fragment f = fragmentRef.get();
            if (f == null || !f.isAdded() || f.isDetached() || f.getContext() == null) {
                return false;
            }
            Activity host = f.getActivity();
            return host != null && !host.isFinishing() && !host.isDestroyed();
        }
        if (activityRef != null) {
            Activity a = activityRef.get();
            return a != null && !a.isFinishing() && !a.isDestroyed();
        }
        return true;
    }

    private static final class NamedThreadFactory implements ThreadFactory {
        private final String prefix;
        private final AtomicInteger counter = new AtomicInteger(1);

        NamedThreadFactory(String prefix) {
            this.prefix = prefix;
        }

        @Override
        public Thread newThread(@NonNull Runnable r) {
            Thread t = new Thread(r, prefix + "-" + counter.getAndIncrement());
            if (t.isDaemon()) {
                t.setDaemon(false);
            }
            t.setPriority(Thread.NORM_PRIORITY);
            return t;
        }
    }
}
