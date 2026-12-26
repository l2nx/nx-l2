/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.movement;

import app.l2nx.highfive.data.xml.TeleporterData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.teleporter.TeleportHolder;
import org.springframework.stereotype.Component;

/** The places a gatekeeper has in the datapack. */
@Component
public class TeleportLists {
    /** The player chooses and pays on the page that opens. */
    public void open(Npc gatekeeper, Player player, String name) {
        listOf(gatekeeper, name).showTeleportList(player, gatekeeper);
    }

    /**
     * A siege, karma, a ward or a short fee is told to the player; other refusals are silent.
     *
     * @param place in the order of the list, from 0
     */
    public void send(Npc gatekeeper, Player player, String name, int place) {
        listOf(gatekeeper, name).doTeleport(player, gatekeeper, place);
    }

    private static TeleportHolder listOf(Npc gatekeeper, String name) {
        final TeleportHolder list = TeleporterData.getInstance().getHolder(gatekeeper.getId(), name);
        if (list == null) {
            throw new IllegalArgumentException("The gatekeeper " + gatekeeper.getId() + " has no list " + name);
        }
        return list;
    }
}
