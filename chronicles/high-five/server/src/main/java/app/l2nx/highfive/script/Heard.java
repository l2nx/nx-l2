/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import java.util.Optional;

/** @param npc the one that hears */
public record Heard<E extends ScriptEvent>(Npc npc, int senderHandle, E event) {
    /** @return empty when it is gone by now, as one that has told of its own death */
    public Optional<Npc> sender() {
        return (World.findObject(senderHandle) instanceof Npc sender) && sender.isSpawned()
                ? Optional.of(sender)
                : Optional.empty();
    }
}
