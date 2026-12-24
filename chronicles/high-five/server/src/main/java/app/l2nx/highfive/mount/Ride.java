/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mount;

import app.l2nx.highfive.entity.actor.enums.player.MountType;
import java.util.concurrent.ScheduledFuture;
import lombok.RequiredArgsConstructor;

/** From the mounting to the dismounting. */
@RequiredArgsConstructor
final class Ride {
    final MountType type;
    final int npcId;
    /** Of the pet that is ridden, or of the rider when there was none. */
    final int level;
    /** The handle of the item the pet was called with, 0 without one. */
    final int collar;

    boolean eats;
    int food;
    /** Each is {@code null} unless it runs. */
    ScheduledFuture<?> meals;

    ScheduledFuture<?> rent;
    ScheduledFuture<?> landing;
}
