/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267;

import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.instance.Decoy;
import app.l2nx.highfive.entity.actor.instance.Door;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.managers.DuelManager;
import app.l2nx.highfive.mechanics.olympiad.OlympiadGameManager;
import app.l2nx.highfive.mechanics.olympiad.OlympiadGameTask;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AbstractNpcInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.CharInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.DoorStatusUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExBrExtraUserInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExDuelUpdateUserInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.FakePlayerInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.OnEventTrigger;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PartySmallWindowUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerObjectInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StaticObjectInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StatusUpdate;
import app.l2nx.highfive.network.protocol.p267.serverpackets.UserInfo;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.StateChange;
import app.l2nx.highfive.replication.StateSender;
import java.util.Set;
import org.springframework.stereotype.Component;

/** What clients get for the changed state of a creature, by its kind. */
@Component
public final class P267StatePackets implements StateSender {
    @Override
    public void send(Creature creature, Set<StateChange> changes) {
        WorldPartition.assertOwner();
        if (changes.contains(StateChange.OWN_STATE)) {
            final Player player = creature.controller();
            player.sendPacket(new UserInfo(player));
            player.sendPacket(new ExBrExtraUserInfo(player));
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
            case Door door -> sendAppearance(door);
            case Decoy decoy -> new CharInfo(decoy, false).sendTo(decoy::forEachViewer);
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
        new CharInfo(player, player.isInvisible())
                .<Player>sendTo(info -> new ExBrExtraUserInfo(player)
                        .<Player>sendTo(extra -> player.forEachViewer(viewer -> {
                            info.accept(viewer);
                            extra.accept(viewer);
                            player.sendRelationIfChanged(viewer);
                        })));
    }

    private static void sendSpeed(Creature creature) {
        final StatusUpdate su = new StatusUpdate(creature);
        su.addAttribute(StatusUpdate.ATK_SPD, (int) creature.getPAtkSpd());
        su.addAttribute(StatusUpdate.CAST_SPD, creature.getMAtkSpd());
        su.sendTo(creature::forEachViewer);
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
        final StatusUpdate su = new StatusUpdate(player);
        su.addAttribute(StatusUpdate.MAX_HP, player.getMaxHp());
        su.addAttribute(StatusUpdate.CUR_HP, (int) player.getCurrentHp());
        su.addAttribute(StatusUpdate.MAX_MP, player.getMaxMp());
        su.addAttribute(StatusUpdate.CUR_MP, (int) player.getCurrentMp());
        su.addAttribute(StatusUpdate.MAX_CP, player.getMaxCp());
        su.addAttribute(StatusUpdate.CUR_CP, (int) player.getCurrentCp());
        player.sendPacket(su);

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

    private static void sendAppearance(Door door) {
        final boolean targetableByAll =
                ((door.getCastle() != null) && (door.getCastle().getResidenceId() > 0))
                        || ((door.getFort() != null) && (door.getFort().getResidenceId() > 0));
        new StaticObjectInfo(door, true)
                .<Player>sendTo(targetable -> new StaticObjectInfo(door, false)
                        .<Player>sendTo(untargetable -> new DoorStatusUpdate(door)
                                .<Player>sendTo(status -> door.forEachViewer(viewer -> {
                                    (targetableByAll || viewer.isGM() ? targetable : untargetable).accept(viewer);
                                    status.accept(viewer);
                                }))));
        if (door.getEmitter() > 0) {
            new OnEventTrigger(door, !door.isOpen()).sendTo(door::forEachViewer);
        }
    }
}
