/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.event;

import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.spawn.Spawns;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The scope of an event: its handlers run only within the period its {@code config.xml} names. */
@Component
@RequiredArgsConstructor
public class Events {
    private final Spawns spawns;

    /** The configuration, with the period, the spawns and the drops, lies in the folder of the script's pages. */
    public EventRegistration define(ScriptRegistration on) {
        final WorldEvent event = new WorldEvent(on.script().name(), spawns);
        on.whenLoaded(event::start);
        return new EventRegistration(on, event);
    }
}
