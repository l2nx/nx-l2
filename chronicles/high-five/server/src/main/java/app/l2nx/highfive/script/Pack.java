/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.actor.Npc;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.List;

/**
 * NPCs that all have to fall before a script goes on. It counts the kills it is told, not the living: a kill is told
 * seconds after the death, when the others may be dead as well.
 */
public final class Pack {
    private final IntOpenHashSet standing = new IntOpenHashSet();

    public void add(List<Npc> npcs) {
        npcs.forEach(npc -> standing.add(npc.getObjectId()));
    }

    /** @return whether it was the last of the pack */
    public boolean fell(Npc npc) {
        return standing.remove(npc.getObjectId()) && standing.isEmpty();
    }

    /** The handles of those whose kill has not been told yet, as a copy. */
    public List<Integer> standing() {
        return List.copyOf(standing);
    }
}
