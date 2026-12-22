package com.client.mystore.utils.concurrent;

import androidx.annotation.NonNull;

/**
 * Callback interface for background tasks delivering results or errors on the Main Thread.
 *
 * @param <T> Result type returned by the background task.
 */
public interface TaskCallback<T> {
    void onSuccess(T result);

    void onError(@NonNull Exception error);
}
