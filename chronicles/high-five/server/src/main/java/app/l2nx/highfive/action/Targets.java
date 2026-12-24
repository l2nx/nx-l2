/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.action;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.action.view.OwnTargetSelected;
import app.l2nx.highfive.action.view.TargetCleared;
import app.l2nx.highfive.action.view.TargetSelected;
import app.l2nx.highfive.entity.ObjectPlace;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.actor.view.PlayerHealth;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.CrowdEvent;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.world.combat.Hostility;
import app.l2nx.highfive.world.combat.KnownHealth;

/** What clients get when a player selects a creature. */
public final class Targets {
    /** The number of a click among the actions the penalty of a reported player may forbid. */
    private static final int CLICKING = -4;
    /** A stranger's HP goes out as a share, as fine as the bar the client draws of it, and never as a number. */
    private static final int WHOLE = 100;

    private Targets() {}

    public static void show(Player player, Damageable target) {
        WorldPartition.assertOwner();
        // The answer may still wait for its turn since a siege began.
        RelationUpdates.tellOfASelected(target, player);
        final boolean isStranger = (target instanceof Player other) && !KnownHealth.isKnownTo(player, other);
        player.getPort()
                .emit(OwnTargetSelected.builder()
                        .handle(target.getObjectId())
                        .levelDifference(
                                Hostility.attacksOnClick(player, target) ? player.getLevel() - target.getLevel() : 0)
                        .hp(isStranger ? percentOfHealth((Player) target) : (int) target.getCurrentHp())
                        .maxHp(isStranger ? WHOLE : target.getMaxHp())
                        .build());

        if (target instanceof Player selected) {
            Replication.showWhole(selected, player);
        }
        // Whoever is selected learns it at once, the others when the interval of the player is over.
        // Not a far one: the next target would not reach it.
        final Player owner = target.controller();
        if (owner != null
                && owner != player
                && owner.clientView().contains(player)
                && Replication.reaches(player, CrowdEvent.Kind.TARGET, owner)) {
            owner.getPort().emit(selection(player, target));
        }
        Replication.targetChanged(player);
    }

    /** Rounded up, so that nobody alive looks dead. Who feigns death does. */
    private static int percentOfHealth(Player other) {
        return (int) Math.ceil(new PlayerHealth(other).hpShare() * WHOLE);
    }

    /** A sign, a ship or another thing without HP. */
    public static void show(Player player, WorldObject target) {
        WorldPartition.assertOwner();
        player.getPort()
                .emit(OwnTargetSelected.builder()
                        .handle(clickedHandleOf(target))
                        .build());
        Replication.targetChanged(player);
    }

    /** Nothing is selected any more. */
    public static void clear(Player player) {
        WorldPartition.assertOwner();
        player.getPort().emit(TargetCleared.of(player));
        Replication.targetChanged(player);
    }

    /** For the sender of {@link app.l2nx.highfive.replication.StateChange#TARGET}: whom the player has selected by now. */
    public static void showToViewers(Player player) {
        WorldPartition.assertOwner();
        Replication.targetIsSent(player);
        final WorldObject target = player.getTarget();
        if (target == null) {
            Replication.emitToViewers(player, TargetCleared.of(player));
        } else {
            Replication.emitToViewers(player, selection(player, target));
        }
    }

    private static TargetSelected selection(Player player, WorldObject target) {
        return TargetSelected.builder()
                .handle(player.getObjectId())
                .targetHandle(target.getObjectId())
                .place(new ObjectPlace(player))
                .build();
    }

    /** An airship is selected by its helm; the others see the ship as the target. */
    private static int clickedHandleOf(WorldObject target) {
        return (target instanceof Vehicle ship) && (ship.helm() != null)
                ? ship.helm().handle()
                : target.getObjectId();
    }

    /** What a client may name in a click or an attack: nothing hidden from it, nothing of another instance. */
    public static boolean mayName(Player player, WorldObject object) {
        return (object.isTargetable() || player.isGM())
                && (object.getInstanceId() == player.getInstanceId())
                && object.isVisibleFor(player);
    }

    /** @return {@code null} when the player may not click it, which the player has been told */
    public static WorldObject clickable(Player player, int handle) {
        if (Observers.isObserver(player)) {
            refuse(player, MessageKey.OBSERVERS_CANNOT_PARTICIPATE);
            return null;
        }
        if (isForbidden(player, CLICKING)) {
            refuse(player, MessageKey.REPORTED_AS_ILLEGAL_PROGRAM);
            return null;
        }

        final WorldObject object = find(player, handle);
        if ((object == null) || !mayName(player, object)) {
            player.getPort().emit(ActionCancelled.INSTANCE);
            return null;
        }
        return object;
    }

    private static void refuse(Player player, MessageKey reason) {
        player.getPort().emit(MessageShown.of(reason));
        player.getPort().emit(ActionCancelled.INSTANCE);
    }

    /** {@code null} for a handle that names nothing any more, as after several quick clicks on one item. */
    private static WorldObject find(Player player, int handle) {
        if (player.getTargetId() == handle) {
            return player.getTarget();
        }
        final Vehicle vehicle = Vehicle.of(player);
        if ((vehicle != null) && (vehicle.helm() != null) && (vehicle.helm().handle() == handle)) {
            return vehicle;
        }
        return World.findObject(handle);
    }

    /** @param action its number among those the penalty of a reported player may forbid */
    public static boolean isForbidden(Player player, int action) {
        final BuffInfo penalty = player.getEffectList().getBuffInfoByAbnormalType(AbnormalType.BOT_PENALTY);
        return (penalty != null) && penalty.getEffects().stream().anyMatch(effect -> !effect.checkCondition(action));
    }
}
