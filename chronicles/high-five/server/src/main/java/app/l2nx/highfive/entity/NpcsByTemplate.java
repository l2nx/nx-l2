/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.highfive.entity.actor.Npc;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import java.util.List;

/** The NPCs of the world, those of its instances included, in the order they have come. */
final class NpcsByTemplate {
    private final Int2ObjectOpenHashMap<ReferenceLinkedOpenHashSet<Npc>> npcs = new Int2ObjectOpenHashMap<>();

    void add(Npc npc) {
        npcs.computeIfAbsent(npc.getId(), _ -> new ReferenceLinkedOpenHashSet<>(1))
                .add(npc);
    }

    void remove(Npc npc) {
        final ReferenceLinkedOpenHashSet<Npc> alike = npcs.get(npc.getId());
        if (alike != null && alike.remove(npc) && alike.isEmpty()) {
            npcs.remove(npc.getId());
        }
    }

    /** @return {@code null} when there is none */
    Npc first(int npcId) {
        final ReferenceLinkedOpenHashSet<Npc> alike = npcs.get(npcId);
        return alike == null ? null : alike.getFirst();
    }

    List<Npc> all(int npcId) {
        final ReferenceLinkedOpenHashSet<Npc> alike = npcs.get(npcId);
        return alike == null ? List.of() : List.copyOf(alike);
    }

    Int2IntMap counts() {
        final Int2IntMap counts = new Int2IntOpenHashMap(npcs.size());
        npcs.int2ObjectEntrySet()
                .fastForEach(
                        alike -> counts.put(alike.getIntKey(), alike.getValue().size()));
        return counts;
    }
}
