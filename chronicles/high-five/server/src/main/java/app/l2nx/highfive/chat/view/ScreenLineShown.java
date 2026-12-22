/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.chat.NpcStringId;
import java.time.Duration;
import lombok.Builder;

/** A line in the upper middle of the screen, of the size and style of an NPC's. */
@Builder(toBuilder = true)
public record ScreenLineShown(NpcLine.Localized line, Duration duration) implements ViewEvent {
    public static ScreenLineShown of(NpcStringId string, Duration duration, String... parameters) {
        return new ScreenLineShown(NpcLine.localized(string, parameters), duration);
    }
}
