/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.event;

import app.l2nx.highfive.mechanics.script.LongTimeEvent;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.ScriptRegistration;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/** What the script of an event reacts to while the event runs. */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class EventRegistration {
    private final ScriptRegistration on;
    private final LongTimeEvent event;

    public NpcHooks npc(int... npcIds) {
        return on.npcWhen(_ -> event.isEventPeriod(), npcIds);
    }

    public Instant begin() {
        return event.getStartDate().toInstant();
    }
}
