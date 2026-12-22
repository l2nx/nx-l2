/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.Gauge;
import java.time.Duration;
import lombok.Builder;

/** A bar that runs out by itself, for the player alone. One without time left takes it away. */
@Builder(toBuilder = true)
public record GaugeShown(int handle, Gauge gauge, Duration remaining, Duration whole) implements ViewEvent {
    public static GaugeShown full(Player player, Gauge gauge, int millis) {
        return partly(player, gauge, millis, millis);
    }

    public static GaugeShown partly(Player player, Gauge gauge, int remainingMillis, int wholeMillis) {
        return new GaugeShown(
                player.getObjectId(), gauge, Duration.ofMillis(remainingMillis), Duration.ofMillis(wholeMillis));
    }

    public static GaugeShown gone(Player player, Gauge gauge) {
        return full(player, gauge, 0);
    }
}
