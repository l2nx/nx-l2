/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.loop.timer;

import app.l2nx.engine.core.loop.Loop;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Records each fired entry as {@code "<key>@<deadline>"}; a key with a set generation drops others. */
public final class RecordingTimerHandler implements TimerHandler {
    public final List<String> fired = new ArrayList<>();
    private final Map<Integer, Integer> generations = new HashMap<>();

    public void setGeneration(int key, int generation) {
        generations.put(key, generation);
    }

    public TimerSpec spec(int key) {
        return TimerSpec.builder().handler(this).key(key).build();
    }

    public TimerSpec periodic(int key, long period) {
        return TimerSpec.builder().handler(this).key(key).period(period).build();
    }

    @Override
    public boolean isCurrent(Loop loop, TimerEntry entry) {
        final Integer generation = generations.get(entry.getSpec().key());
        return generation == null || generation == entry.getSpec().generation();
    }

    @Override
    public void onTimer(Loop loop, TimerEntry entry) {
        fired.add(entry.getSpec().key() + "@" + entry.getDeadline());
    }
}
