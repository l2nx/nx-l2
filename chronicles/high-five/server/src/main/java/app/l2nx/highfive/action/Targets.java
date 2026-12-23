/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.action;

import app.l2nx.highfive.action.view.OwnTargetSelected;
import app.l2nx.highfive.action.view.TargetSelected;
import app.l2nx.highfive.entity.ObjectPlace;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.ControllableAirShip;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.world.combat.Hostility;

/** What clients get when a player selects a creature. */
public final class Targets {
    private Targets() {}

    public static void show(Player player, Creature target) {
        WorldPartition.assertOwner();
        // The answer may still wait for its turn since a siege began.
        final Player judged = target.controller();
        if (judged != null && player.clientView().contains(judged)) {
            RelationUpdates.tellIfChanged(judged, player);
        }
        player.getPort()
                .emit(OwnTargetSelected.builder()
                        .handle(clickedHandleOf(target))
                        .levelDifference(
                                Hostility.attacksOnClick(player, target) ? player.getLevel() - target.getLevel() : 0)
                        .hp((int) target.getCurrentHp())
                        .maxHp(target.getMaxHp())
                        .build());

        if (target instanceof Player selected) {
            Replication.showWhole(selected, player);
        }

        showToViewers(player, target);
    }

    /** A sign or another thing without HP. */
    public static void show(Player player, WorldObject target) {
        WorldPartition.assertOwner();
        player.getPort()
                .emit(OwnTargetSelected.builder().handle(target.getObjectId()).build());
        showToViewers(player, target);
    }

    private static void showToViewers(Player player, WorldObject target) {
        Replication.emitToViewers(
                player,
                TargetSelected.builder()
                        .handle(player.getObjectId())
                        .targetHandle(target.getObjectId())
                        .place(new ObjectPlace(player))
                        .build());
    }

    /** An airship is selected by its helm; the others see the ship as the target. */
    private static int clickedHandleOf(Creature target) {
        return (target instanceof ControllableAirShip ship) ? ship.getHelmObjectId() : target.getObjectId();
    }

    /** What a client may name in a click or an attack: nothing hidden from it, nothing of another instance. */
    public static boolean mayName(Player player, WorldObject object) {
        return (object.isTargetable() || player.isGM())
                && ((object.getInstanceId() == player.getInstanceId()) || (player.getInstanceId() == -1))
                && object.isVisibleFor(player);
    }

    /** @param action its number among those the penalty of a reported player may forbid */
    public static boolean isForbidden(Player player, int action) {
        final BuffInfo penalty = player.getEffectList().getBuffInfoByAbnormalType(AbnormalType.BOT_PENALTY);
        return (penalty != null) && penalty.getEffects().stream().anyMatch(effect -> !effect.checkCondition(action));
    }
}
