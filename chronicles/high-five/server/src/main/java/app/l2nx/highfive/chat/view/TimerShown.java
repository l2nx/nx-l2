/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.actor.Player;
import lombok.Builder;

/**
 * A clock on the screen. The client takes it away ten seconds before its end by itself.
 *
 * @param from in seconds, as {@code to}
 * @param line above the clock, {@code null} for none
 */
@Builder(toBuilder = true)
public record TimerShown(int handle, boolean gone, boolean countsUp, int from, int to, NpcLine line)
        implements ViewEvent {
    /** Counts down. */
    public static TimerShown down(Player viewer, int from, int to, NpcStringId line) {
        return builder()
                .handle(viewer.getObjectId())
                .from(from)
                .to(to)
                .line(NpcLine.localized(line))
                .build();
    }
}
