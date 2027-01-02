/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.event;

import app.l2nx.highfive.mechanics.script.LongTimeEvent;
import app.l2nx.highfive.script.Life;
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

    /**
     * Each time the event begins, also when the server starts within its period. Its drops are on by then; its NPCs come in turns and may
     * not all stand there yet.
     */
    public void begun(Runnable handler) {
        on.happened(LongTimeEvent.Begun.class, begun -> {
            if (begun.event() == event) {
                handler.run();
            }
        });
    }

    /** For timers and state that end with the event as it runs now; outside of its period one that is over. */
    public Life life() {
        return event.getLife();
    }

    public Instant begin() {
        return event.getStartDate().toInstant();
    }
}
