/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reflection.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.reflection.Reentries;
import java.time.Duration;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Which reflections the player may not enter again yet.
 *
 * @param currentTemplateId of the reflection the player belongs to, {@code null} for none
 */
public record ReentryLocksShown(
        boolean openWindow, @Nullable Integer currentTemplateId, List<Lock> locks) implements ViewEvent {
    public ReentryLocksShown {
        locks = List.copyOf(locks);
    }

    public static ReentryLocksShown of(Player player, boolean openWindow) {
        final InstanceWorld world = InstanceManager.getInstance().getPlayerWorld(player);
        final long now = ClockBridge.wallMillis();
        return new ReentryLocksShown(
                openWindow,
                world == null ? null : world.getTemplateId(),
                Reentries.locksOf(player).entrySet().stream()
                        .filter(lock -> lock.getValue() > now)
                        .map(lock -> new Lock(lock.getKey(), Duration.ofMillis(lock.getValue() - now)))
                        .toList());
    }

    public record Lock(int templateId, Duration left) {}
}
