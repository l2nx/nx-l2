/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.script;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.List;

@SingleWriter
public class QuestNpcs {
    private final List<Npc> npcs = new ArrayList<>();

    public void add(Npc npc) {
        WorldPartition.assertOwner();
        npcs.removeIf(Npc::isDecayed);
        npcs.add(npc);
    }

    public void deleteAll() {
        WorldPartition.assertOwner();
        final List<Npc> deleted = List.copyOf(npcs);
        npcs.clear();
        deleted.forEach(Npc::deleteMe);
    }
}
