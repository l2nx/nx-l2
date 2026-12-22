/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.loop.timer;

import app.l2nx.engine.core.loop.Loop;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Records each fired entry as {@code "<key>@<deadline>"}; a key that was called off drops its entries. */
public final class RecordingTimerHandler implements TimerHandler {
    public final List<String> fired = new ArrayList<>();
    private final Set<Integer> calledOff = new HashSet<>();

    public void callOff(int key) {
        calledOff.add(key);
    }

    public TimerSpec spec(int key) {
        return TimerSpec.builder().handler(this).key(key).build();
    }

    public TimerSpec periodic(int key, long period) {
        return TimerSpec.builder().handler(this).key(key).period(period).build();
    }

    @Override
    public boolean isCurrent(Loop loop, TimerEntry entry) {
        return !calledOff.contains(entry.getSpec().key());
    }

    @Override
    public void onTimer(Loop loop, TimerEntry entry) {
        fired.add(entry.getSpec().key() + "@" + entry.getDeadline());
    }
}
