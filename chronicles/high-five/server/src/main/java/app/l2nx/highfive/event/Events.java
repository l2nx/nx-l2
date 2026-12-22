/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.event;

import app.l2nx.highfive.mechanics.script.LongTimeEvent;
import app.l2nx.highfive.script.ScriptRegistration;
import org.springframework.stereotype.Component;

/** The scope of an event: its handlers run only within the period its {@code config.xml} names. */
@Component
public class Events {
    /** The configuration, with the period, the spawns and the drops, lies in the folder of the script's pages. */
    public EventRegistration define(ScriptRegistration on) {
        final LongTimeEvent event = new LongTimeEvent(on.script().name());
        on.whenLoaded(event::onActivate);
        return new EventRegistration(on, event);
    }
}
