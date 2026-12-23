/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Many who are sent away together. One by one each would take itself out of the views of all the others, so first they stop seeing each other,
 * each in one pass over its own viewers and its own view, and then go in turn.
 */
public final class Parting {
    // By the number of a view, while it has one.
    private final BitSet numbers = new BitSet();
    private final List<Player> players = new ArrayList<>();

    private Parting() {}

    /**
     * As {@link MassWork#forEach}.
     *
     * @param stillDue asked at the beginning and when its turn comes; who stays after all is shown the others who stay
     * @param piece takes the player away from here
     */
    public static void sendAway(Iterable<Player> players, Predicate<Player> stillDue, Consumer<Player> piece) {
        WorldPartition.assertOwner();
        final Parting parting = new Parting();
        for (Player player : players) {
            if (player.isOnline() && !player.isTeleporting() && stillDue.test(player)) {
                parting.join(player);
            }
        }
        parting.players.forEach(player -> MassWork.run(Kind.CROWD, () -> parting.leaveTheirViews(player)));
        parting.players.forEach(
                player -> MassWork.run(Kind.CROWD, () -> player.clientView().part()));
        MassWork.forEach(players, stillDue, player -> {
            player.clientView().endParting(parting);
            piece.accept(player);
        });
        parting.players.forEach(player -> MassWork.run(Kind.CROWD, () -> parting.stay(player)));
    }

    /** Both are being sent away together and do not see each other any more: no blow lands from nowhere. A cast that has begun does. */
    public static boolean haveParted(Creature one, WorldObject other) {
        WorldPartition.assertOwner();
        final Player viewer = one.controller();
        return viewer != null
                && other.controller() != null
                && viewer.clientView().partsFrom(other);
    }

    private void join(Player player) {
        if (player.clientView().join(this)) {
            players.add(player);
        }
    }

    void counts(int number) {
        numbers.set(number);
    }

    void countsNoMore(int number) {
        numbers.clear(number);
    }

    BitSet numbersWithout(Player player) {
        final BitSet others = (BitSet) numbers.clone();
        final int number = player.clientView().number();
        if (number >= 0) {
            others.clear(number);
        }
        return others;
    }

    boolean includes(Player player) {
        return player.clientView().isParting(this);
    }

    private void leaveTheirViews(Player player) {
        if (!includes(player)) {
            return;
        }
        leaveTheirViews((Playable) player);
        if (player.hasSummon()) {
            leaveTheirViews(player.getSummon());
        }
    }

    private void leaveTheirViews(Playable shown) {
        final WorldObject seen = shown;
        final Viewers gone = seen.takeOutViewers(this);
        if (gone != null) {
            seen.sendDespawn(gone::forEachPort);
        }
        final WorldObject target = shown.getTarget();
        if (isOfAnother(target, shown)) {
            World.forget(shown, target);
        }
        if (shown.hasAI()) {
            shown.getAI().forgetTargets(aimedAt -> isOfAnother(aimedAt, shown));
        }
    }

    private boolean isOfAnother(WorldObject target, Creature shown) {
        final Player other = target == null ? null : target.controller();
        return other != null && other != shown.controller() && includes(other);
    }

    private void stay(Player player) {
        player.clientView().endParting(this);
        // Also whose teleport has failed. Who is on its way sees everybody when it arrives.
        if (player.isOnline() && player.isSpawned()) {
            player.clientView().waitForTurn();
        }
    }
}
