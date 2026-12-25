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
package app.l2nx.highfive.pvp;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.custom.FactionSystemConfig;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.faction.FactionSides;
import app.l2nx.highfive.fame.Fame;
import app.l2nx.highfive.managers.AntiFeedManager;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.world.combat.Hostility;

/** Whom a player has killed: in a fight, or somebody without a flag, which is murder and brings karma. */
public final class Kills {
    private static final ComponentKey<Count> COUNT = ComponentKey.of(Count.class);

    private Kills() {}

    /** @param won the PvP kills of the client, its PK kills are the murders */
    private record Count(int won, int murders) {
        private static final Count NONE = new Count(0, 0);
    }

    public static int won(Player player) {
        return countOf(player).won();
    }

    public static int murders(Player player) {
        return countOf(player).murders();
    }

    public static void setWon(Player player, int won) {
        set(player, won, murders(player));
    }

    public static void setMurders(Player player, int murders) {
        set(player, won(player), murders);
    }

    /** One murder less for that much fame, of a player who has both. */
    public static void buyOffMurder(Player player, int fame) {
        Fame.set(player, Fame.of(player) - fame);
        setMurders(player, murders(player) - 1);
        player.updateUserInfo();
    }

    private static void set(Player player, int won, int murders) {
        COUNT.attach(player, new Count(Math.max(0, won), Math.max(0, murders)));
    }

    private static Count countOf(Player player) {
        final Count count = COUNT.get(player);
        return count == null ? Count.NONE : count;
    }

    /** A pet or a servitor counts for its owner. */
    public static void count(Player killer, Creature dead) {
        final Player victim = dead.isPlayable() ? dead.controller() : null;
        if ((victim == null) || (victim == killer)) {
            return;
        }
        if (CursedHolders.isHolder(killer) && dead.isPlayer()) {
            CursedWeaponsManager.getInstance().increaseKills(CursedHolders.weaponOf(killer));
            return;
        }
        if (OlympiadMatches.isInArena(killer)
                || OlympiadMatches.isInArena(victim)
                || Duels.areInOneDuel(killer, victim)) {
            return;
        }
        if (dead.isPlayer() && killer.isInsideZone(ZoneId.SIEGE) && victim.isInsideZone(ZoneId.SIEGE)) {
            countInTheSiege(killer, victim);
            return;
        }
        if (killer.isInsideZone(ZoneId.PVP) || dead.isInsideZone(ZoneId.PVP)) {
            return;
        }

        if (PvpFlag.isFairFight(killer, victim) || areAtWar(killer, victim)) {
            win(killer, dead);
        } else if (Karma.of(victim) > 0) {
            if (GameSettings.PVP.get().murdererCounts()) {
                win(killer, dead);
            }
        } else if (PvpFlag.of(victim) == 0) {
            if (!FactionSystemConfig.FACTION_SYSTEM_ENABLED || FactionSides.areOnOneSide(killer, victim)) {
                murder(killer, dead);
            }
            killer.checkItemRestriction();
        }
    }

    /** For who is no player but dies like one: nobody murders in an arena, in a siege or by the will of a cursed weapon. */
    public static boolean canBeMurder(Player killer, Creature dead) {
        return !CursedHolders.isHolder(killer)
                && !killer.isInsideZone(ZoneId.PVP)
                && !dead.isInsideZone(ZoneId.PVP)
                && !(killer.isInsideZone(ZoneId.SIEGE) && dead.isInsideZone(ZoneId.SIEGE));
    }

    private static void countInTheSiege(Player killer, Player victim) {
        final Clan clan = killer.getClan();
        final Clan clanOfTheVictim = victim.getClan();
        if ((clan != null) && (clanOfTheVictim != null) && !Hostility.areSiegeAllies(killer, victim)) {
            clan.addSiegeKill();
            clanOfTheVictim.addSiegeDeath();
        }
    }

    /** Both clans have declared it, and neither of the two is in an academy. */
    private static boolean areAtWar(Player killer, Player victim) {
        final Clan clan = killer.getClan();
        final Clan clanOfTheVictim = victim.getClan();
        return (clan != null)
                && (clanOfTheVictim != null)
                && clan.isAtWarWith(victim.getClanId())
                && clanOfTheVictim.isAtWarWith(killer.getClanId())
                && !isInTheAcademy(clanOfTheVictim, victim)
                && !isInTheAcademy(clan, killer);
    }

    private static boolean isInTheAcademy(Clan clan, Player player) {
        final ClanMember member = clan.getClanMember(player.getObjectId());
        return (member != null) && (member.getPledgeType() == Clan.SUBUNIT_ACADEMY);
    }

    private static void win(Player killer, Creature dead) {
        if (dead.isPlayer() && AntiFeedManager.getInstance().check(killer, dead)) {
            setWon(killer, won(killer) + 1);
            PvpTitles.follow(killer, true);
            killer.updateUserInfo();
        }
    }

    private static void murder(Player killer, Creature dead) {
        // What it brings depends on the murders before this one.
        Karma.addForAMurder(killer, dead.isSummon());
        if (dead.isPlayer()) {
            setMurders(killer, murders(killer) + 1);
        }
        killer.updateUserInfo();
    }
}
