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
package app.l2nx.highfive.siege;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.fame.Fame;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.mechanics.siege.Siegable;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.siege.clanhalls.ClanHallSiege;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.world.view.StandingView.SiegeSide;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.util.Collection;

/**
 * On which side a player stands, from the registration of the siege. A player keeps only the siege zone it is in: a clan may
 * take part in several sieges at once, and its members come and go.
 */
public final class SiegeSides {
    private static final ComponentKey<SiegePlace> PLACE = ComponentKey.of(SiegePlace.class);
    // By residence. Empty for most of the week, and asked for every pair of players in sight.
    private static final Int2ObjectMap<Siegable> RUNNING = new Int2ObjectLinkedOpenHashMap<>();
    // Null between two wars. All castles and forts are its battlefield, a clan hall keeps a siege of its own.
    private static TerritoryWarManager territoryWar;

    private SiegeSides() {}

    private record SiegePlace(int residenceId) {}

    /** From the call to the siege, before its zone is active. */
    public static void begun(int residenceId, Siegable siege) {
        WorldPartition.assertOwner();
        RUNNING.put(residenceId, siege);
    }

    public static void ended(int residenceId) {
        WorldPartition.assertOwner();
        RUNNING.remove(residenceId);
    }

    public static void territoryWarBegun(TerritoryWarManager war) {
        WorldPartition.assertOwner();
        territoryWar = war;
    }

    public static void territoryWarEnded() {
        WorldPartition.assertOwner();
        territoryWar = null;
    }

    /** Into the active siege zone of the residence. */
    public static void entered(Player player, int residenceId) {
        final Siegable before = shownSiege(player);
        PLACE.attach(player, new SiegePlace(residenceId));
        giveFame(player);
        tellWhenItShowsAnother(player, before);
    }

    /** By a clan it has joined or left, or by the end of a territory war over the siege it stands in. */
    public static void sideChanged(Player player) {
        if (RUNNING.isEmpty() && (territoryWar == null)) {
            return;
        }
        Fame.stopGaining(player);
        giveFame(player);
    }

    /** Their sides have changed: each learns its own, and everybody in sight what they are to it now. */
    public static void tell(Collection<Player> members) {
        members.forEach(Player::updateUserInfo);
        RelationUpdates.changed(members);
    }

    /** From its zone on, to who takes part. The zone ends it. */
    private static void giveFame(Player player) {
        if (!takesPartHere(player)) {
            return;
        }
        final Siegable own = siegeAt(player);
        final Siegable siege = own == null ? territoryWar : own;
        if (siege.giveFame() && siege.getFameInterval().isPositive()) {
            Fame.gainEach(player, siege.getFameInterval(), siege.getFameAmount());
        }
    }

    public static void left(Player player, int residenceId) {
        final SiegePlace place = PLACE.get(player);
        if ((place != null) && (place.residenceId() == residenceId)) {
            final Siegable before = shownSiege(player);
            PLACE.detach(player);
            tellWhenItShowsAnother(player, before);
        }
    }

    /** Only who takes part in several sieges changes its side with the place. */
    private static void tellWhenItShowsAnother(Player player, Siegable before) {
        if (shownSiege(player) != before) {
            player.updateUserInfo();
            RelationUpdates.placeChanged(player);
        }
    }

    /** @return {@code null} for who takes no part in it; in a territory war all castles and forts are one battlefield */
    public static SiegeSide of(Player player, int residenceId) {
        WorldPartition.assertOwner();
        final Siegable siege = siegeOf(residenceId);
        return siege == null ? sideInTheTerritoryWar(player) : sideIn(siege, player);
    }

    /** What others see wherever the player is. @return {@code null} for who takes part in nothing */
    public static SiegeSide shown(Player player) {
        WorldPartition.assertOwner();
        final Siegable siege = shownSiege(player);
        return siege == null ? sideInTheTerritoryWar(player) : sideIn(siege, player);
    }

    /** The player stands in the zone of a siege it takes part in. */
    public static boolean takesPartHere(Player player) {
        return here(player) != null;
    }

    /** @return {@code null} outside every siege zone too */
    public static SiegeSide here(Player player) {
        final SiegePlace place = PLACE.get(player);
        return place == null ? null : of(player, place.residenceId());
    }

    /**
     * The siege one of the two stands in, the first before the second.
     *
     * @return {@code null} at a castle or a fort in a territory war
     */
    public static Siegable around(Player player, Player other) {
        final Siegable siege = siegeAt(player);
        return siege != null ? siege : siegeAt(other);
    }

    /**
     * The one the player stands in and takes part in, else a castle before a fort before a clan hall: the client has room for one.
     *
     * @return {@code null} for who takes part in none, and for who shows its side in a territory war, which stands for the castles
     */
    public static Siegable shownSiege(Player player) {
        WorldPartition.assertOwner();
        if (RUNNING.isEmpty() || (player.getClan() == null)) {
            return null;
        }
        final Siegable here = siegeAt(player);
        if (sideIn(here, player) != null) {
            return here;
        }
        if (sideInTheTerritoryWar(player) != null) {
            return null;
        }
        Siegable shown = null;
        for (Siegable siege : RUNNING.values()) {
            if (!isOfTheTerritoryWar(siege)
                    && (sideIn(siege, player) != null)
                    && ((shown == null) || (rank(siege) < rank(shown)))) {
                shown = siege;
            }
        }
        return shown;
    }

    /** Attackers of a castle are allies until it changes hands for the first time. */
    public static boolean areAllies(Siegable siege, Player player, Player other) {
        final SiegeSide side = sideIn(siege, player);
        if ((side == null) || (side != sideIn(siege, other))) {
            return false;
        }
        return (side == SiegeSide.DEFENDER)
                || !(siege instanceof Siege castle)
                || !castle.getCastle().isFirstMidVictory()
                || (castle.getCastle().getOwner() == null);
    }

    /** In a territory war, wherever the two are. */
    public static boolean fightForOneTerritory(Player player, Player other) {
        if (territoryWar == null) {
            return false;
        }
        final int territory = territoryWar.getRegisteredTerritoryId(player);
        return (territory > 0) && (territory == territoryWar.getRegisteredTerritoryId(other));
    }

    private static Siegable siegeAt(Player player) {
        final SiegePlace place = PLACE.get(player);
        return place == null ? null : siegeOf(place.residenceId());
    }

    /** @return {@code null} without a siege, and at a castle or a fort in a territory war */
    private static Siegable siegeOf(int residenceId) {
        final Siegable siege = RUNNING.get(residenceId);
        return isOfTheTerritoryWar(siege) ? null : siege;
    }

    private static boolean isOfTheTerritoryWar(Siegable siege) {
        return (territoryWar != null) && !(siege instanceof ClanHallSiege);
    }

    private static SiegeSide sideIn(Siegable siege, Player player) {
        final Clan clan = player.getClan();
        if ((siege == null) || (clan == null)) {
            return null;
        }
        if (siege.checkIsAttacker(clan)) {
            return SiegeSide.ATTACKER;
        }
        return siege.checkIsDefender(clan) ? SiegeSide.DEFENDER : null;
    }

    private static SiegeSide sideInTheTerritoryWar(Player player) {
        return (territoryWar == null) || (territoryWar.getRegisteredTerritoryId(player) == 0)
                ? null
                : SiegeSide.TERRITORY_ATTACKER;
    }

    private static int rank(Siegable siege) {
        return switch (siege) {
            case Siege _ -> 0;
            case FortSiege _ -> 1;
            default -> 2;
        };
    }
}
