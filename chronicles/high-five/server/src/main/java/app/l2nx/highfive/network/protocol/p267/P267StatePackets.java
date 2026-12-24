/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267;

import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.highfive.action.Targets;
import app.l2nx.highfive.character.view.OwnStateShown;
import app.l2nx.highfive.character.view.OwnVitalsShown;
import app.l2nx.highfive.duel.Duels;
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
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExDuelUpdateUserInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StatusUpdate;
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
import org.springframework.stereotype.Component;

/** What clients get for the changed state of a creature, by its kind. */
@Component
public final class P267StatePackets implements StateSender, AppearanceSender {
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
        if (changes.contains(StateChange.RELATIONS)) {
            RelationUpdates.tellChanged(creature.controller());
        }
        if (changes.contains(StateChange.MOVEMENT)) {
            Replication.emitWaitingMovement(creature);
        }
        if (changes.contains(StateChange.TARGET)) {
            Targets.showToViewers(creature.controller());
        }
        if (changes.contains(StateChange.APPEARANCE)) {
            sendAppearance(creature);
        } else {
            if (changes.contains(StateChange.SPEED)) {
                sendSpeed(creature);
            }
            // An appearance brings it along.
            if (changes.contains(StateChange.RELATION_TO_VIEWERS)) {
                RelationUpdates.tellViewersIfChanged(creature.controller());
            }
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
        RelationUpdates.tellViewersIfChanged(player);
    }

    private static void sendSpeed(Creature creature) {
        final StatusUpdate su = new StatusUpdate(creature);
        su.addAttribute(StatusUpdate.ATK_SPD, (int) creature.getPAtkSpd());
        su.addAttribute(StatusUpdate.CAST_SPD, creature.getMAtkSpd());
        su.sendToPorts(send -> Replication.toViewers(creature, CrowdEvent.Kind.APPEARANCE, send));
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
        if (!creature.getStatus().hasStatusListeners() || !creature.needHpUpdate()) {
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

    // Each need* call moves the threshold it checks, so their order and number matter.
    private static void sendStatus(Player player) {
        player.getPort()
                .emit(OwnVitalsShown.builder()
                        .handle(player.getObjectId())
                        .vitals(new CreatureVitals(player))
                        .build());

        final boolean needCpUpdate = player.needCpUpdate();
        final boolean needHpUpdate = player.needHpUpdate();
        final Party party = player.getParty();

        if ((party != null) && (needCpUpdate || needHpUpdate || player.needMpUpdate())) {
            PartyWindows.tellOthersOfAChange(player);
        }

        if (player.isInOlympiadMode() && player.isOlympiadStart() && (needCpUpdate || needHpUpdate)) {
            final OlympiadGameTask game = OlympiadGameManager.getInstance().getOlympiadTask(player.getOlympiadGameId());
            if ((game != null) && game.isBattleStarted()) {
                game.getZone().broadcastStatusUpdate(player);
            }
        }

        // In duel MP updated only with CP or HP.
        if (Duels.isInDuel(player) && (needCpUpdate || needHpUpdate)) {
            DuelManager.getInstance().broadcastToOppositTeam(player, new ExDuelUpdateUserInfo(player));
        }
    }
}
