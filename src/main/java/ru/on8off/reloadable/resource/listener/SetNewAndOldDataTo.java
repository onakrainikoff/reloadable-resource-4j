/*
 * SPDX-FileCopyrightText: 2026 onakrainikoff
 * SPDX-License-Identifier: Apache-2.0
 */

package ru.on8off.reloadable.resource.listener;

import org.apache.commons.lang3.Validate;
import ru.on8off.reloadable.resource.ReloadableData;
import ru.on8off.reloadable.resource.loader.DataLoader;

import java.util.function.BiConsumer;

public class SetNewAndOldDataTo<T> implements ReloadableListener<T> {
    private final BiConsumer<ReloadableData<? extends T>, ReloadableData<? extends T>> consumer;

    public SetNewAndOldDataTo(BiConsumer<ReloadableData<? extends T>, ReloadableData<? extends T>> consumer) {
        this.consumer = Validate.notNull(consumer, "Param 'consumer' must not be null");
    }

    @Override
    public void onReload(String name, DataLoader<? extends T> dataLoader, ReloadableData<? extends T> oldData, ReloadableData<? extends T> newData, Exception ex, long totalTimeMs) {
        if (ex == null && newData != null) {
            consumer.accept(newData, oldData);
        }
    }
}
