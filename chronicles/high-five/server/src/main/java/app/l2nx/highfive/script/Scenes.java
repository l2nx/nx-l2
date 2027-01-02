/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.combat.view.AttackStanceChanged;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.SummonAnimation;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import java.util.Collection;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class Scenes {
    /** The audience is whoever is inside at each showing, not at the making of the scene. */
    public Scene in(ZoneType zone) {
        return new Scene(zone::getPlayersInside);
    }

    public Scene forPlayers(Collection<Player> players) {
        final List<Player> audience = List.copyOf(players);
        return new Scene(() -> audience);
    }

    public Scene forPlayer(Player player) {
        return forPlayers(List.of(player));
    }

    public Scene everywhere() {
        return new Scene(World::getPlayers);
    }

    public void select(Player player, Npc npc) {
        player.setTarget(npc);
    }

    /** The player and the summon break off what they are at and stand still. */
    public void loseTarget(Player player) {
        breakOff(player);
        final Summon summon = player.getSummon();
        if (summon != null) {
            breakOff(summon);
        }
    }

    private static void breakOff(Creature creature) {
        creature.setTarget(null);
        creature.abortAttack();
        creature.abortCast();
        creature.breakAttack();
        creature.breakCast();
        creature.getAI().setIntentionIdle();
    }

    /** @param weaponId 0 for an empty hand */
    public void arm(Npc npc, int weaponId) {
        npc.setRHandId(weaponId);
    }

    /** How tall the client takes the NPC to be, so that a camera on it looks from above. */
    public void changeHeight(Npc npc, int height) {
        npc.setCollisionHeight(height);
    }

    /** @param look a number the model of the NPC knows; also who comes into view later sees the NPC like that */
    public void changeLook(Npc npc, int look) {
        npc.setDisplayEffect(look);
    }

    /** The line over its name, also for who sees it already. */
    public void changeTitle(Npc npc, String title) {
        npc.setTitle(title);
        npc.broadcastInfo();
    }

    /** Who sees the NPC from now on sees it appear like a summoned one. */
    public void showAsSummoned(Npc npc) {
        SummonAnimation.show(npc);
    }

    public void hide(Npc npc) {
        npc.setInvisible(true);
    }

    public void show(Npc npc) {
        npc.setInvisible(false);
    }

    /** The pose ends by itself after 15 seconds. */
    public void takeFightingPose(Npc npc) {
        AttackStanceTaskManager.getInstance().addAttackStanceTask(npc);
        Replication.emit(npc, AttackStanceChanged.begun(npc));
    }
}
