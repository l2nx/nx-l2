/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.events;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.event.EventRegistration;
import app.l2nx.highfive.event.Events;
import app.l2nx.highfive.script.ScriptRegistration;
import java.time.Instant;

/** For the test of a script with dates: it is always on, without the configuration of the datapack. */
public final class RunningEvent {
    private RunningEvent() {}

    public static Events since(Instant begin) {
        final Events events = mock(Events.class);
        when(events.define(any())).thenAnswer(call -> {
            final ScriptRegistration on = call.getArgument(0);
            final EventRegistration event = mock(EventRegistration.class);
            when(event.npc(any(int[].class))).thenAnswer(npcs -> on.npc(npcIdsOf(npcs.getArguments())));
            when(event.begin()).thenReturn(begin);
            return event;
        });
        return events;
    }

    private static int[] npcIdsOf(Object[] arguments) {
        final int[] npcIds = new int[arguments.length];
        for (int i = 0; i < npcIds.length; i++) {
            npcIds[i] = (int) arguments[i];
        }
        return npcIds;
    }
}
