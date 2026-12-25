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
package app.l2nx.highfive.death;

import app.l2nx.highfive.combat.DeathPenalty;
import app.l2nx.highfive.combat.FakeDeaths;
import app.l2nx.highfive.combat.LostExp;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.custom.FakePlayersConfig;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.loot.DeathDrops;
import app.l2nx.highfive.managers.AntiFeedManager;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.movement.Breath;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pet.Agathions;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.siege.CombatFlags;
import app.l2nx.highfive.siege.FortSiegeManager;
import app.l2nx.highfive.siege.SiegeSides;
import app.l2nx.highfive.skill.Cubics;
import app.l2nx.highfive.taskmanagers.DecayTaskManager;
import app.l2nx.highfive.vitality.Nevit;

/**
 * The death of a player, once it lies there: what it costs and what ends with it. The steps keep their order, and all of them are one step
 * of the world: what falls out of the bag and the penalty are reckoned from the karma the player had, so the karma goes last.
 */
public final class Death {
    private static final int COMBAT_FLAG = 9_819;
    private static final int KARMA_OF_A_FAKE_MURDERER = 150;

    private Death() {}

    /** @param killer {@code null} when nobody killed it */
    public static void of(Player dead, Creature killer) {
        // Also when nobody killed it: a resurrection gives back what this death has cost, not an earlier one.
        LostExp.forget(dead);
        Mounts.stopEating(dead);
        if (FakeDeaths.isLying(dead)) {
            FakeDeaths.getUp(dead);
        }

        if (killer != null) {
            honour(killer, dead);
            dead.broadcastStatusUpdate();
            takeThePrice(dead, killer);
        }
        endWhatServedIt(dead);
        if (killer != null) {
            DeathPenalty.risk(dead, killer);
        }
        leaveTheSummonWithoutOrders(dead);
        Mounts.endRent(dead);
        Breath.release(dead);

        AntiFeedManager.getInstance().setLastDeathTime(dead.getObjectId());
        Karma.takeForADeath(dead);
        if (GameSettings.DEATH.get().disconnectsAfterAnHour()) {
            DecayTaskManager.getInstance().add(dead);
        }
    }

    private static void honour(Creature killer, Player dead) {
        final Player player = killer.controller();
        final boolean murder = PvpFlag.of(dead) == 0;
        if (player != null) {
            KillRewards.give(player, dead, murder);
        }
        if (GameSettings.PVP.get().announcements().enabled()
                && (killer.isFakePlayer() || ((player != null) && !player.isGM()))) {
            announce(
                    murder
                            ? GameSettings.PVP
                                    .get()
                                    .announcements()
                                    .murder()
                                    .replace("$killer", player == null ? killer.getName() : player.getName())
                                    .replace("$target", dead.getName())
                            : GameSettings.PVP
                                    .get()
                                    .announcements()
                                    .victory()
                                    .replace("$killer", killer.getName())
                                    .replace("$target", dead.getName()));
        }
        if (killer.isFakePlayer() && FakePlayersConfig.FAKE_PLAYER_KILL_KARMA && murder && (Karma.of(dead) <= 0)) {
            Karma.set(killer, Karma.of(killer) + KARMA_OF_A_FAKE_MURDERER);
            killer.broadcastInfo();
        }
    }

    private static void announce(String text) {
        if (GameSettings.PVP.get().announcements().asSystemMessage()) {
            World.broadcastToAllOnlinePlayers(
                    MessageShown.builder(MessageKey.S1).text(text).build());
        } else {
            World.broadcastToAllOnlinePlayers(text, false);
        }
    }

    /** Who holds a cursed weapon or a flag loses that one and nothing else. */
    private static void takeThePrice(Player dead, Creature killer) {
        if (CursedHolders.isHolder(dead)) {
            CursedWeaponsManager.getInstance().drop(CursedHolders.weaponOf(dead), killer);
            return;
        }
        if (CombatFlags.isHeldBy(dead)) {
            dropTheFlag(dead);
            return;
        }
        final Player player = killer.controller();
        if ((player != null) && CursedHolders.isHolder(player)) {
            return;
        }

        final boolean inArena = dead.isInsideZone(ZoneId.PVP);
        final boolean inSiege = dead.isInsideZone(ZoneId.SIEGE);
        DeathDrops.takeFrom(dead, killer);
        if (!inArena && !inSiege && (player != null)) {
            moveReputation(dead, killer, player);
        }
        if (PlayerConfig.PLAYER_DELEVEL
                && !dead.isLucky()
                && (inSiege || !inArena)
                && !Nevit.isBlessed(dead)
                && !EventPlayers.isOn(dead)) {
            LostExp.take(dead, killer, dead.isAtWarWith(player));
        }
    }

    private static void dropTheFlag(Player dead) {
        if (TerritoryWarManager.getInstance().isTWInProgress()) {
            TerritoryWarManager.getInstance().dropCombatFlag(dead, true, false);
            return;
        }
        final Fort fort = FortManager.getInstance().getFort(dead);
        if (fort != null) {
            FortSiegeManager.getInstance().dropCombatFlag(dead, fort.getResidenceId());
        } else {
            Items.charge(ItemProcessType.DESTROY, dead, COMBAT_FLAG, 1, null);
        }
    }

    /** Between clans at war with each other. A clan with none left has none to lose and brings none to the other. */
    private static void moveReputation(Player dead, Creature killer, Player player) {
        final Clan loser = dead.getClan();
        final Clan winner = player.getClan();
        if ((loser == null) || (winner == null) || dead.isAcademyMember() || player.isAcademyMember()) {
            return;
        }
        final boolean atWar = loser.isAtWarWith(winner.getId()) && winner.isAtWarWith(loser.getId());
        if ((!atWar && !(SiegeSides.takesPartHere(dead) && SiegeSides.takesPartHere(player)))
                || !AntiFeedManager.getInstance().check(killer, dead)) {
            return;
        }
        // Stored for both clans or for none. Only these two are in it: the players have saves of their own.
        WorldPartition.writeBehind().move(() -> {
            if (loser.getReputationScore() > 0) {
                winner.addReputationScore(GameSettings.CLAN.get().reputation().kill());
            }
            if (winner.getReputationScore() > 0) {
                loser.takeReputationScore(GameSettings.CLAN.get().reputation().kill());
            }
        });
    }

    private static void endWhatServedIt(Player dead) {
        Cubics.dismissAll(dead);
        if (dead.isChannelized()) {
            dead.getSkillChannelized().abortChannelization();
        }
        if (dead.isInParty() && dead.getParty().isInDimensionalRift()) {
            dead.getParty().getDimensionalRift().memberDead(dead);
        }
        Agathions.dismiss(dead);
    }

    private static void leaveTheSummonWithoutOrders(Player dead) {
        if (!dead.hasSummon()) {
            return;
        }
        if (dead.getSummon().isBetrayed()) {
            dead.tell(MessageKey.YOUR_PET_SERVITOR_IS_UNRESPONSIVE_AND_WILL_NOT_OBEY_ANY_ORDERS);
        }
        dead.getSummon().cancelAction();
    }
}
