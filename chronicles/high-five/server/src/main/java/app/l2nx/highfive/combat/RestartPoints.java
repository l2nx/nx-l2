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
package app.l2nx.highfive.combat;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.combat.view.DeathShown;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.actor.instance.SiegeFlag;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.residences.ClanHall;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.listeners.AbstractEventListener;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.mechanics.script.Event;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.Siegable;
import app.l2nx.highfive.mechanics.siege.SiegeClan;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.minigame.UndergroundColiseum;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.sevensigns.SevenSignsDungeon;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Where the dead get up. A player goes only to a point that its death has offered and that is still open: what a client
 * asks for decides nothing.
 */
public final class RestartPoints {
    private static final ComponentKey<Offer> OFFER = ComponentKey.of(Offer.class);
    private static final ComponentKey<Choice> CHOICE = ComponentKey.of(Choice.class);
    private static final ComponentKey<Closed> CLOSED = ComponentKey.of(Closed.class);
    private static final Location JAIL = new Location(-114356, -249645, -2984);
    /** Feathers of blessing and the like, in the order they are spent. */
    private static final int[] REVIVING_ITEMS = {10_649, 13_300, 13_128};

    private RestartPoints() {}

    /** What the last death of a player has offered. */
    private record Offer(Set<RestartPoint> points) {}

    /** What an attacker of a castle has chosen last. It waits for the delay of the siege, once for a death. */
    private static final class Choice {
        private RestartPoint point;

        private Choice(RestartPoint point) {
            this.point = point;
        }
    }

    private record Closed() {}

    /** For who takes part in a match that raises its fallen itself: no way leads out of it. */
    public static void close(Player player) {
        CLOSED.attach(player, new Closed());
    }

    /** Offered are the points at the next death or arrival. */
    public static void reopen(Player player) {
        CLOSED.detach(player);
    }

    private static boolean areOpen(Creature dead) {
        return CLOSED.get(dead) == null;
    }

    /** The death as it is shown now. A player may choose among the points in it. */
    public static DeathShown offer(Creature dead) {
        if (dead instanceof Player player) {
            CHOICE.detach(player);
        }
        return show(dead);
    }

    private static DeathShown show(Creature dead) {
        final Set<RestartPoint> points = openTo(dead);
        if (dead instanceof Player player) {
            OFFER.attach(player, new Offer(points));
        }
        return DeathShown.builder()
                .handle(dead.getObjectId())
                .restartPoints(points)
                .sweepable(dead.isSweepActive())
                .build();
    }

    public static void choose(Player player, RestartPoint point) {
        if (!areOpen(player)) {
            return;
        }
        if (FakeDeaths.isLying(player)) {
            FakeDeaths.getUp(player);
            return;
        }
        if (!waits(player)) {
            return;
        }
        // The match decides who has lost by who lies dead, and raises the fallen itself.
        if (OlympiadMatches.isInArena(player)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }
        if (EventPlayers.isOn(player) && (EventPlayers.raise(player) || isRevivedByItsEvent(player))) {
            return;
        }

        final Castle castle = CastleManager.getInstance().getCastle(player);
        // Who may not go there learns it at once and not after the delay.
        if (!isAttacked(castle, player.getClan()) || !mayGo(player, point)) {
            goInTurn(player, point);
            return;
        }
        final Choice earlier = CHOICE.get(player);
        if (earlier != null) {
            earlier.point = point;
            return;
        }
        final Choice choice = new Choice(point);
        CHOICE.attach(player, choice);
        final long delay = castle.getSiege().getAttackerRespawnDelay().toMillis();
        WorldPartition.loop().schedule(() -> goAfterTheDelay(player, choice), delay, TimeUnit.MILLISECONDS);
        if (delay > 0) {
            player.tell(ServerTextShown.builder(ServerText.RESPAWN_IN_SECONDS)
                    .number((int) (delay / 1000))
                    .build());
        }
    }

    private static void goAfterTheDelay(Player player, Choice choice) {
        // Another death, or a new place, has begun a choice of its own.
        if (CHOICE.get(player) != choice) {
            return;
        }
        CHOICE.detach(player);
        goInTurn(player, choice.point);
    }

    /** After a lost fight hundreds choose at the same moment. */
    private static void goInTurn(Player player, RestartPoint point) {
        MassWork.run(Kind.PLAYER, () -> {
            // Resurrected, gone already or out of the game before its turn.
            if (player.isOnline() && waits(player)) {
                go(player, point);
            }
        });
    }

    /** The server moves the dead too, out of a siege or an instance. Who was raised on the way gets up now. */
    public static void arrive(Player player) {
        if (PendingRevivals.isPending(player)) {
            player.doRevive();
        } else if (player.isDead() && areOpen(player)) {
            player.getPort().emit(offer(player));
        }
    }

    // Whom the server moves right now chooses after its arrival.
    private static boolean waits(Player player) {
        return player.isDead() && !player.isTeleporting();
    }

    private static boolean isRevivedByItsEvent(Player player) {
        for (AbstractEventListener listener : player.getListeners(EventType.ON_CREATURE_DEATH)) {
            if (listener.getOwner() instanceof Event event) {
                event.notifyEvent("ResurrectPlayer", null, player);
                return true;
            }
        }
        return false;
    }

    private static Set<RestartPoint> openTo(Creature dead) {
        final Set<RestartPoint> points = EnumSet.noneOf(RestartPoint.class);
        final boolean mayLeave = areOpen(dead) && !PendingRevivals.isPending(dead);
        if (mayLeave) {
            points.add(RestartPoint.TOWN);
        }
        if (dead instanceof Player player) {
            if (mayReviveInPlace(player)) {
                points.add(RestartPoint.IN_PLACE);
            }
            if (mayLeave && (player.getClan() != null) && !player.isJailed()) {
                addPointsOfTheClan(points, player, player.getClan());
            }
        }
        return points;
    }

    private static boolean mayReviveInPlace(Player player) {
        return player.getAccessLevel().allowFixedRes()
                || (!OlympiadManager.getInstance().isRegistered(player)
                        && !EventPlayers.isOn(player)
                        && player.getInventory().haveItemForSelfResurrection());
    }

    private static void addPointsOfTheClan(Set<RestartPoint> points, Player player, Clan clan) {
        final Siegable siege = siegeOf(CastleManager.getInstance().getCastle(player));
        if (clan.getHideoutId() > 0) {
            points.add(RestartPoint.CLAN_HALL);
        }
        if ((clan.getCastleId() > 0) || isDefendedBy(siege, clan)) {
            points.add(RestartPoint.CASTLE);
        }
        if (clan.getFortId() > 0) {
            points.add(RestartPoint.FORTRESS);
        }
        if (headquartersOf(player, clan) != null) {
            points.add(RestartPoint.SIEGE_HQ);
        }
    }

    private static Siegable siegeOf(Castle castle) {
        return (castle != null) && castle.getSiege().isInProgress() ? castle.getSiege() : null;
    }

    private static Siegable siegeOf(Fort fort) {
        return (fort != null) && fort.getSiege().isInProgress() ? fort.getSiege() : null;
    }

    private static boolean isDefendedBy(Siegable siege, Clan clan) {
        return (siege != null) && (siege.getAttackerClan(clan) == null) && siege.checkIsDefender(clan);
    }

    private static boolean isAttacked(Castle castle, Clan clan) {
        final Siegable siege = siegeOf(castle);
        return (siege != null) && (clan != null) && siege.checkIsAttacker(clan);
    }

    /** Those of its clan, or the place a battle for a clan hall has for its dead. */
    public static boolean hasHeadquarters(Player player) {
        return headquartersOf(player, player.getClan()) != null;
    }

    /** @return {@code null} when the clan has none near the player, or the player flies: nobody leaves Gracia this way */
    private static Location headquartersOf(Player player, Clan clan) {
        if (player.isFlying() || player.isFlyingMounted()) {
            return null;
        }
        final Siegable castleSiege = siegeOf(CastleManager.getInstance().getCastle(player));
        final Siegable siege = castleSiege != null
                ? castleSiege
                : siegeOf(FortManager.getInstance().getFort(player));
        if ((siege != null) && hasFlag(siege, clan)) {
            return siege.getAttackerClan(clan).getFirstFlag().getLocation();
        }
        final SiegeFlag ofTheTerritory = TerritoryWarManager.getInstance().getHQForClan(clan);
        if (ofTheTerritory != null) {
            return ofTheTerritory.getLocation();
        }
        final SiegableHall hall = CHSiegeManager.getInstance().getNearbyClanHall(player);
        if ((hall == null) || !hall.isInSiege() || !hall.getSiege().checkIsAttacker(clan)) {
            return null;
        }
        return hasFlag(hall.getSiege(), clan)
                ? hall.getSiege().getAttackerClan(clan).getFirstFlag().getLocation()
                : hall.getSiege().getInnerSpawnLoc(player);
    }

    private static boolean hasFlag(Siegable siege, Clan clan) {
        final SiegeClan attacker = siege.getAttackerClan(clan);
        return (attacker != null) && (attacker.getFirstFlag() != null);
    }

    private static boolean mayGo(Player player, RestartPoint point) {
        final Offer offer = OFFER.get(player);
        return hasOnePlaceOnly(player, point)
                || ((offer != null)
                        && offer.points().contains(point)
                        && openTo(player).contains(point));
    }

    /** Whatever a prisoner chooses, and a participant of the festival who does not use an item. */
    private static boolean hasOnePlaceOnly(Player player, RestartPoint point) {
        return player.isJailed() || (player.isFestivalParticipant() && (point != RestartPoint.IN_PLACE));
    }

    private static void go(Player player, RestartPoint point) {
        if (!mayGo(player, point)) {
            // The window has closed with the choice.
            player.getPort().emit(show(player));
        } else if (player.isJailed()) {
            leaveFor(JAIL, 0, player);
        } else if (hasOnePlaceOnly(player, point)) {
            leaveFor(new Location(player), player.getInstanceId(), player);
        } else if (point == RestartPoint.IN_PLACE) {
            if (player.getAccessLevel().allowFixedRes() || spendsItem(player)) {
                player.doRevive(100);
            }
        } else if (!UndergroundColiseum.isFighting(player)) {
            // Else its arena raises it.
            restoreExp(player, point);
            leaveFor(placeOf(point, player), 0, player);
        }
    }

    private static boolean spendsItem(Player player) {
        return Arrays.stream(REVIVING_ITEMS)
                .anyMatch(item -> ItemTransfers.take(ItemProcessType.FEE, player, item, 1, player));
    }

    private static Location placeOf(RestartPoint point, Player player) {
        final MapRegionData regions = MapRegionData.getInstance();
        return switch (point) {
            case CLAN_HALL -> regions.getTeleToLocation(player, TeleportWhereType.CLANHALL);
            case CASTLE ->
                regions.getTeleToLocation(
                        player, attacksTheCastleHere(player) ? TeleportWhereType.TOWN : TeleportWhereType.CASTLE);
            case FORTRESS -> regions.getTeleToLocation(player, TeleportWhereType.FORTRESS);
            case SIEGE_HQ -> headquartersOf(player, player.getClan());
            default -> regions.getTeleToLocation(player, TeleportWhereType.TOWN);
        };
    }

    /** What the owner has paid for: an improvement of the hall, the castle or the fortress. */
    private static void restoreExp(Player player, RestartPoint point) {
        final Clan clan = player.getClan();
        switch (point) {
            case CLAN_HALL -> {
                final ClanHall hall = ClanHallTable.getInstance().getClanHallByOwner(clan);
                if ((hall != null) && (hall.getFunction(ClanHall.FUNC_RESTORE_EXP) != null)) {
                    LostExp.giveBack(
                            player, hall.getFunction(ClanHall.FUNC_RESTORE_EXP).getLevel());
                }
            }
            case CASTLE -> {
                final Castle castle = CastleManager.getInstance().getCastleByOwner(clan);
                if ((castle != null)
                        && (castle.getFunction(Castle.FUNC_RESTORE_EXP) != null)
                        && !attacksTheCastleHere(player)) {
                    LostExp.giveBack(
                            player, castle.getFunction(Castle.FUNC_RESTORE_EXP).getLevel());
                }
            }
            case FORTRESS -> {
                final Fort fort = FortManager.getInstance().getFortByOwner(clan);
                if ((fort != null) && (fort.getFunction(Fort.FUNC_RESTORE_EXP) != null)) {
                    LostExp.giveBack(
                            player, fort.getFunction(Fort.FUNC_RESTORE_EXP).getLevel());
                }
            }
            default -> {}
        }
    }

    // Who attacks another castle does not leave the siege for its own.
    private static boolean attacksTheCastleHere(Player player) {
        return isAttacked(CastleManager.getInstance().getCastle(player), player.getClan());
    }

    private static void leaveFor(Location place, int instance, Player player) {
        player.setInstanceId(instance);
        SevenSignsDungeon.setInside(player, false);
        PendingRevivals.begin(player);
        player.teleToLocation(place, true);
    }
}
