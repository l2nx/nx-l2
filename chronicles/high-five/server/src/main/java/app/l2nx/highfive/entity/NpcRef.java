/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.highfive.entity.actor.Npc;
import lombok.Builder;

/**
 * An NPC a player deals with, kept without holding the NPC itself.
 *
 * @param npcId its template: the handle is given out again after the NPC is gone
 */
@Builder(toBuilder = true)
public record NpcRef(int handle, int npcId) {
    public static NpcRef of(Npc npc) {
        return builder().handle(npc.getObjectId()).npcId(npc.getId()).build();
    }

    /** @return {@code null} when it left the world */
    public Npc find() {
        return (World.findObject(handle) instanceof Npc npc) && (npc.getId() == npcId) ? npc : null;
    }
}
