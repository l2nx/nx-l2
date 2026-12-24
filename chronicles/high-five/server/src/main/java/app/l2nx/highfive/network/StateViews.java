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
package app.l2nx.highfive.network;

import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.highfive.action.Targets;
import app.l2nx.highfive.character.view.OwnStateShown;
import app.l2nx.highfive.character.view.OwnVitalsShown;
import app.l2nx.highfive.combat.Vitals;
import app.l2nx.highfive.combat.view.AttackSpeedShown;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.duel.view.OpponentShown;
import app.l2nx.highfive.entity.Crowd;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.instance.Decoy;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.actor.view.CreatureVitals;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.managers.DuelManager;
import app.l2nx.highfive.mechanics.olympiad.OlympiadGameManager;
import app.l2nx.highfive.mechanics.olympiad.OlympiadGameTask;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.party.PartyWindows;
import app.l2nx.highfive.replication.AppearanceSender;
import app.l2nx.highfive.replication.CrowdEvent;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.StateChange;
import app.l2nx.highfive.replication.StateSender;
import app.l2nx.highfive.replication.view.HealthShown;
import app.l2nx.highfive.replication.view.PlayerShown;
import app.l2nx.highfive.skill.AbnormalIcons;
import java.util.Collection;
import java.util.Set;
import java.util.function.BooleanSupplier;
import org.springframework.stereotype.Component;

/** What clients get for the changed state of a creature, by its kind. */
@Component
public final class StateViews implements StateSender, AppearanceSender {
    @Override
    public void send(Creature shown, Collection<Player> viewers) {
        WorldPartition.assertOwner();
        if (shown instanceof Player player) {
            Replication.tell(viewers, PlayerShown.of(player));
        } else {
            shown.showTo(viewers);
        }
    }

    @Override
    public void send(Damageable shown, Set<StateChange> changes) {
        WorldPartition.assertOwner();
        switch (shown) {
            // It has nothing but an appearance.
            case Door door -> door.showToViewers();
            case Creature creature -> send(creature, changes);
        }
    }

    @Override
    public BooleanSupplier relationsOf(Damageable viewer) {
        return RelationUpdates.changesInParts(viewer.controller());
    }

    private static void send(Creature creature, Set<StateChange> changes) {
        if (changes.contains(StateChange.OWN_STATE)) {
            final Player player = creature.controller();
            player.getPort().emit(OwnStateShown.of(player));
        }
        if (changes.contains(StateChange.INVENTORY)) {
            if (creature instanceof Pet pet) {
                pet.getInventory().tellClient();
            } else {
                creature.controller().getInventory().tellClient();
            }
        }
        if (changes.contains(StateChange.MOVEMENT)) {
            Replication.emitWaitingMovement(creature);
        }
        if (changes.contains(StateChange.TARGET)) {
            Targets.showToViewers(creature.controller());
        }
        if (changes.contains(StateChange.APPEARANCE)) {
            sendAppearance(creature);
        } else if (changes.contains(StateChange.SPEED)) {
            sendSpeed(creature);
        }
        if (changes.contains(StateChange.RELATION_TO_VIEWERS)) {
            RelationUpdates.tellViewersIfChanged(creature.asPlayable());
        }
        if (changes.contains(StateChange.STATUS)) {
            sendStatus(creature);
        }
        // After the status: the PetInfo packet of a summon wipes its icons.
        if (changes.contains(StateChange.EFFECTS)) {
            AbnormalIcons.show(creature);
        } else if (changes.contains(StateChange.PARTY_EFFECTS)) {
            AbnormalIcons.showToOthers(creature);
        }
    }

    private static void sendAppearance(Creature creature) {
        switch (creature) {
            case Player player -> sendAppearance(player);
            case Decoy decoy -> Audience.emit(PlayerShown.of(decoy), decoy::forEachViewerPort);
            case Summon summon -> summon.showChanged();
            case Npc npc -> npc.broadcastInfo();
            default -> {}
        }
    }

    private static void sendAppearance(Player player) {
        // An invisible character is in the view of GMs only.
        final Crowd crowd = player.crowd();
        final boolean newShape = crowd != null && crowd.changeShape(player);
        final CrowdEvent.Kind kind = newShape ? CrowdEvent.Kind.SHAPE : CrowdEvent.Kind.APPEARANCE;
        Audience.emit(PlayerShown.of(player), send -> Replication.toViewers(player, kind, send));
    }

    private static void sendSpeed(Creature creature) {
        final AttackSpeedShown event =
                new AttackSpeedShown(creature.getObjectId(), (int) creature.getPAtkSpd(), creature.getMAtkSpd());
        Audience.emit(event, send -> Replication.toViewers(creature, CrowdEvent.Kind.APPEARANCE, send));
    }

    private static void sendStatus(Creature creature) {
        switch (creature) {
            case Player player -> sendStatus(player);
            case Summon summon -> {
                sendHp(summon);
                summon.showToOwner(false);
            }
            default -> sendHp(creature);
        }
    }

    // To those who target the creature.
    private static void sendHp(Creature creature) {
        if (!creature.getStatus().hasStatusListeners() || !creature.vitals().hasHpBarMoved(creature.getMaxHp())) {
            return;
        }

        final HealthShown health = HealthShown.builder()
                .handle(creature.getObjectId())
                .hp((int) creature.getCurrentHp())
                .maxHp(creature.getMaxHp())
                .build();
        Audience.emit(
                health,
                send -> creature.getStatus().forEachStatusListener(selecting -> {
                    if (selecting instanceof Player player) {
                        send.accept(player.getPort());
                    }
                }));
    }

    // Each has* call moves the threshold it checks, so their order and number matter.
    private static void sendStatus(Player player) {
        player.getPort()
                .emit(OwnVitalsShown.builder()
                        .handle(player.getObjectId())
                        .vitals(new CreatureVitals(player))
                        .build());

        final Vitals vitals = player.vitals();
        final boolean cpMoved = vitals.hasCpBarMoved(player.getMaxCp());
        final boolean hpMoved = vitals.hasHpBarMoved(player.getMaxHp());
        final Party party = player.getParty();

        if ((party != null) && (cpMoved || hpMoved || vitals.hasMpBarMoved(player.getMaxMp()))) {
            PartyWindows.tellOthersOfAChange(player);
        }

        if (OlympiadMatches.isInArena(player) && OlympiadMatches.hasBegun(player) && (cpMoved || hpMoved)) {
            final OlympiadGameTask game =
                    OlympiadGameManager.getInstance().getOlympiadTask(OlympiadMatches.idOf(player));
            if ((game != null) && game.isBattleStarted()) {
                game.getZone().broadcastStatusUpdate(player);
            }
        }

        // In duel MP updated only with CP or HP.
        if (Duels.isInDuel(player) && (cpMoved || hpMoved)) {
            DuelManager.getInstance().broadcastToOppositTeam(player, OpponentShown.of(player));
        }
    }
}
