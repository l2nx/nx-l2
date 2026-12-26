/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.loot;

import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.script.Monsters;
import org.springframework.stereotype.Component;

@Component
public class Drops {
    /** @param looter has it for itself and its party a while, {@code null} for everybody at once */
    public void drop(Npc npc, Creature looter, int itemId, long count) {
        GroundItems.drop(npc, looter, itemId, count);
    }

    /** What an NPC of the other kind drops when it is killed, with its chances and the rates of the server. */
    public void dropAs(Npc npc, Player looter, int npcId) {
        Monsters.needed(npc, npc.asAttackable())
                .doItemDrop(NpcData.getInstance().getTemplate(npcId), looter);
    }

    /** @return the nearest one of the kind in the reflection of the NPC, {@code null} for none */
    public GroundItem nearest(Npc npc, int radius, int itemId) {
        return World.getNearestVisibleObjectInRange(npc, GroundItem.class, radius, item -> item.getId() == itemId);
    }

    public void takeAway(GroundItem item) {
        item.decayMe();
    }
}
