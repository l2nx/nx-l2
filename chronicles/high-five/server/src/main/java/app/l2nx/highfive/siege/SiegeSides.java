/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.mechanics.siege.Siegable;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.world.view.StandingView.SiegeSide;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.util.Collection;
import java.util.List;

/**
 * On which side a player stands, from the registration of the siege. A player keeps only the siege zone it is in: a clan may
 * take part in several sieges at once, and its members come and go.
 */
public final class SiegeSides {
    private static final ComponentKey<SiegePlace> PLACE = ComponentKey.of(SiegePlace.class);
    // By residence. Empty for most of the week, and asked for every pair of players in sight.
    private static final Int2ObjectMap<Siegable> RUNNING = new Int2ObjectLinkedOpenHashMap<>();
    // Null between two wars. It takes the place of every other siege.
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
        PLACE.attach(player, new SiegePlace(residenceId));
        giveFame(player);
    }

    /** It has joined a clan or left one, perhaps in the middle of a siege. */
    public static void clanChanged(Player player) {
        player.stopFameTask();
        giveFame(player);
        RelationUpdates.changed(List.of(player));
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
        final Siegable siege = territoryWar == null ? siegeAt(player) : territoryWar;
        if (siege.giveFame() && (siege.getFameFrequency() > 0)) {
            player.startFameTask(siege.getFameFrequency() * 1000, siege.getFameAmount());
        }
    }

    public static void left(Player player, int residenceId) {
        final SiegePlace place = PLACE.get(player);
        if ((place != null) && (place.residenceId() == residenceId)) {
            PLACE.detach(player);
        }
    }

    /** @return {@code null} for who takes no part in it; in a territory war all castles and forts are one battlefield */
    public static SiegeSide of(Player player, int residenceId) {
        WorldPartition.assertOwner();
        return territoryWar == null ? sideIn(RUNNING.get(residenceId), player) : sideInTheTerritoryWar(player);
    }

    /** What others see wherever the player is. @return {@code null} for who takes part in nothing */
    public static SiegeSide shown(Player player) {
        WorldPartition.assertOwner();
        return territoryWar == null ? sideIn(shownSiege(player), player) : sideInTheTerritoryWar(player);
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

    /** The siege one of the two stands in, the first before the second. */
    public static Siegable around(Player player, Player other) {
        final Siegable siege = siegeAt(player);
        return siege != null ? siege : siegeAt(other);
    }

    /**
     * The one the player stands in and takes part in, else a castle before a fort before a clan hall: the client has room for one.
     *
     * @return {@code null} for who takes part in none, and in a territory war
     */
    public static Siegable shownSiege(Player player) {
        WorldPartition.assertOwner();
        if (RUNNING.isEmpty() || (territoryWar != null) || (player.getClan() == null)) {
            return null;
        }
        final Siegable here = siegeAt(player);
        if (sideIn(here, player) != null) {
            return here;
        }
        Siegable shown = null;
        for (Siegable siege : RUNNING.values()) {
            if ((sideIn(siege, player) != null) && ((shown == null) || (rank(siege) < rank(shown)))) {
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

    private static Siegable siegeAt(Player player) {
        final SiegePlace place = PLACE.get(player);
        return place == null ? null : RUNNING.get(place.residenceId());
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
        return territoryWar.getRegisteredTerritoryId(player) == 0 ? null : SiegeSide.TERRITORY_ATTACKER;
    }

    private static int rank(Siegable siege) {
        return switch (siege) {
            case Siege _ -> 0;
            case FortSiege _ -> 1;
            default -> 2;
        };
    }
}
