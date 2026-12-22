/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267;

import app.l2nx.highfive.character.view.OwnStateShown;
import app.l2nx.highfive.character.view.OwnVitalsShown;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.Crowd;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.instance.Decoy;
import app.l2nx.highfive.entity.actor.instance.Door;
import app.l2nx.highfive.entity.actor.view.CreatureVitals;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.managers.DuelManager;
import app.l2nx.highfive.mechanics.olympiad.OlympiadGameManager;
import app.l2nx.highfive.mechanics.olympiad.OlympiadGameTask;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AbstractNpcInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.CharInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExBrExtraUserInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExDuelUpdateUserInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.FakePlayerInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PartySmallWindowUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerObjectInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StatusUpdate;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.AppearanceSender;
import app.l2nx.highfive.replication.CrowdEvent;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.StateChange;
import app.l2nx.highfive.replication.StateSender;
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
            new CharInfo(player, player.isInvisible()).sendToAll(viewers);
            new ExBrExtraUserInfo(player).sendToAll(viewers);
        } else {
            viewers.forEach(shown::sendInfo);
        }
    }

    @Override
    public void send(Creature creature, Set<StateChange> changes) {
        WorldPartition.assertOwner();
        if (changes.contains(StateChange.OWN_STATE)) {
            final Player player = creature.controller();
            player.getPort().emit(OwnStateShown.of(player));
        }
        if (changes.contains(StateChange.INVENTORY)) {
            creature.controller().getInventory().tellClient();
        }
        if (changes.contains(StateChange.APPEARANCE)) {
            sendAppearance(creature);
        } else if (changes.contains(StateChange.SPEED)) {
            sendSpeed(creature);
        }
        if (changes.contains(StateChange.STATUS)) {
            sendStatus(creature);
        }
        // After the status: the PetInfo packet of a summon wipes its icons.
        if (changes.contains(StateChange.EFFECTS)) {
            creature.getEffectList().sendIcons(false);
        } else if (changes.contains(StateChange.PARTY_EFFECTS)) {
            creature.getEffectList().sendIcons(true);
        }
    }

    private static void sendAppearance(Creature creature) {
        switch (creature) {
            case Player player -> sendAppearance(player);
            case Door door -> door.showToViewers();
            case Decoy decoy -> new CharInfo(decoy, false).sendToPorts(decoy::forEachViewerPort);
            case Summon summon -> summon.broadcastNpcInfo(Summon.UPDATED);
            case Npc npc -> npc.forEachViewer(viewer -> viewer.sendPacket(info(npc, viewer)));
            default -> {}
        }
    }

    private static ServerPacket info(Npc npc, Player viewer) {
        if (npc.isFakePlayer()) {
            return new FakePlayerInfo(npc);
        }
        return npc.getRunSpeed() == 0 ? new ServerObjectInfo(npc, viewer) : new AbstractNpcInfo.NpcInfo(npc, viewer);
    }

    private static void sendAppearance(Player player) {
        // An invisible character is in the view of GMs only.
        final Crowd crowd = player.crowd();
        final boolean newShape = crowd != null && crowd.changeShape(player);
        final CrowdEvent.Kind kind = newShape ? CrowdEvent.Kind.SHAPE : CrowdEvent.Kind.APPEARANCE;
        new CharInfo(player, player.isInvisible()).sendToPorts(send -> Replication.toViewers(player, kind, send));
        new ExBrExtraUserInfo(player).sendToPorts(send -> Replication.toViewers(player, kind, send));
        player.forEachViewer(player::sendRelationIfChanged);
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
                summon.sendToOwner(Summon.UPDATED);
            }
            default -> sendHp(creature);
        }
    }

    // To those who target the creature.
    private static void sendHp(Creature creature) {
        if (!creature.getStatus().hasStatusListeners() || !creature.needHpUpdate()) {
            return;
        }

        final StatusUpdate su = new StatusUpdate(creature);
        su.addAttribute(StatusUpdate.MAX_HP, creature.getMaxHp());
        su.addAttribute(StatusUpdate.CUR_HP, (int) creature.getCurrentHp());
        su.sendTo(creature.getStatus()::forEachStatusListener);
    }

    // The party gets HP, MP and level only; the status listeners get no HP or MP from here.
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
            party.broadcastToPartyMembers(player, new PartySmallWindowUpdate(player));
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
