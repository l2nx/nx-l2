/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.GameClientGroup.Lane;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Many who are sent away together. One by one each would take itself out of the views of all the others. So each waits for its turn in an
 * instance of its own, where nothing reaches it and it reaches nobody, and everybody who was near forgets all of them in one piece.
 */
public final class Parting {
    // Below every instance there is; -1 stands for all of them.
    private static final int FIRST_ROOM = -2;

    // By the number of a view, while it has one.
    private final BitSet numbers = new BitSet();
    private final List<Leaver> leavers = new ArrayList<>();
    private boolean forgotten;

    private Parting() {}

    /**
     * As {@link #sendAway}, and who is loading meanwhile is asked when it arrives, whoever it is and wherever it comes from.
     *
     * @param occasion what they are sent away for, such as the zone or the siege
     * @param stillDue true for nobody but who has to go: the whole condition, asked of any player, on arrival too, when the occasion may
     *     be over
     */
    public static void sendAwayWithLateOnes(
            Object occasion, Iterable<Player> players, Predicate<Player> stillDue, Consumer<Player> piece) {
        LateLeavers.expect(occasion, stillDue, piece);
        sendAway(players, stillDue, piece);
    }

    /**
     * Moves each player by a piece of {@link Kind#CROWD}.
     *
     * @param stillDue asked at the beginning and when its turn comes; who stays after all is shown to the others again, and they to it
     * @param piece takes the player away from here
     */
    public static void sendAway(Iterable<Player> players, Predicate<Player> stillDue, Consumer<Player> piece) {
        WorldPartition.assertOwner();
        final Parting parting = new Parting();
        final Set<Player> staying = new LinkedHashSet<>();
        final Runnable gathering = () -> parting.gather(players, stillDue, staying);
        // Before the first piece, and counted with the pieces that follow.
        if (!MassWork.runNow(Kind.CROWD, gathering)) {
            gathering.run();
        }
        if (parting.leavers.isEmpty()) {
            return;
        }
        parting.leavers.forEach(leaver -> MassWork.run(Kind.CROWD, () -> parting.vanish(leaver)));
        staying.forEach(player -> MassWork.run(Kind.CROWD, () -> parting.forgetThem(player)));
        MassWork.run(Kind.CROWD, () -> parting.forgotten = true);
        parting.leavers.forEach(
                leaver -> MassWork.run(Kind.CROWD, leaver.player, () -> parting.go(leaver, stillDue, piece)));
    }

    private void gather(Iterable<Player> players, Predicate<Player> stillDue, Set<Player> staying) {
        for (Player player : players) {
            if (player.isOnline() && !player.isTeleporting() && stillDue.test(player)) {
                join(player);
            }
        }
        findOthers(staying);
    }

    /** It waits to be sent away. What it would put into the world meanwhile, a trap or a servitor, would not wait with it. */
    public static boolean isInRoom(WorldObject object) {
        return object.getInstanceId() <= FIRST_ROOM;
    }

    /** @return where the others see what falls from the creature: for one that waits, the instance it came from */
    public static int instanceAround(Creature creature) {
        WorldPartition.assertOwner();
        return isInRoom(creature) ? creature.controller().clientView().cameFrom() : creature.getInstanceId();
    }

    private static final class Leaver {
        private final Player player;
        // Null for a player without one. The player loses it before it leaves the game.
        private final GameClient client;
        private final List<Vanished> vanished = new ArrayList<>(2);

        private Leaver(Player player) {
            this.player = player;
            client = player.getClient();
        }

        private int room() {
            return FIRST_ROOM - player.getObjectId();
        }

        private void comeBack(WorldObject own) {
            if (own.getInstanceId() == room()) {
                own.moveToInstance(player.clientView().cameFrom());
            }
        }
    }

    /** @param viewers those who still have it in their views, until everybody has forgotten */
    private record Vanished(WorldObject shown, Viewers viewers) {}

    private void join(Player player) {
        if (!player.clientView().join(this)) {
            return;
        }
        final Leaver leaver = new Leaver(player);
        leavers.add(leaver);
        if (leaver.client != null) {
            // What the player asks for waits with it: a step, a thing it drops, a shop, a letter.
            leaver.client.session().hold();
        }
        // At once for all of them, so that nobody begins to see one who is about to go.
        for (WorldObject own : ownOf(player)) {
            own.moveToInstance(leaver.room());
        }
    }

    private static List<Playable> ownOf(Player player) {
        return player.hasSummon() ? List.of(player, player.getSummon()) : List.of(player);
    }

    /** The players who may have one of the leavers in view, or are in the view of one. */
    private void findOthers(Set<Player> others) {
        final Set<WorldRegion> own = new LinkedHashSet<>();
        for (Leaver leaver : leavers) {
            for (WorldObject shown : ownOf(leaver.player)) {
                if (shown.getWorldRegion() != null) {
                    own.add(shown.getWorldRegion());
                }
            }
        }
        final Set<WorldRegion> near = new LinkedHashSet<>();
        own.forEach(region -> near.addAll(region.getSurroundingRegions()));
        for (WorldRegion region : near) {
            for (WorldObject object : region.visibleObjectsView()) {
                final Player player = object instanceof Playable ? object.controller() : null;
                if (player != null && !includes(player)) {
                    others.add(player);
                }
            }
        }
    }

    void counts(int number) {
        numbers.set(number);
    }

    void countsNoMore(int number) {
        numbers.clear(number);
    }

    BitSet numbers() {
        return numbers;
    }

    boolean includes(Player player) {
        return player.clientView().isParting(this);
    }

    private void vanish(Leaver leaver) {
        if (!includes(leaver.player)) {
            return;
        }
        for (Playable own : ownOf(leaver.player)) {
            // First, so that nobody is told of the rest.
            vanish(own, leaver);
            own.stopMove(null);
            own.abortAttack();
            own.abortCast();
            own.setTarget(null);
            if (own.hasAI()) {
                own.getAI().setIntentionActive();
            }
        }
    }

    private static void vanish(WorldObject shown, Leaver leaver) {
        final Player owner = leaver.player;
        final Lane lane = owner.clientView().lane();
        final boolean isSeenByOwner = owner.clientView().contains(shown);
        final Viewers viewers = shown.dropViewers();
        if (viewers == null) {
            return;
        }
        if (isSeenByOwner) {
            viewers.remove(owner, lane);
            shown.addViewer(owner, lane);
        }
        shown.sendDespawn(viewers::forEachPort);
        leaver.vanished.add(new Vanished(shown, viewers));
    }

    private void forgetThem(Player player) {
        for (Playable own : ownOf(player)) {
            leaveTheirViews(own);
            final WorldObject target = own.getTarget();
            if (isWaiting(target)) {
                World.forget(own, target);
            }
            if (own.hasAI()) {
                own.getAI().forgetTargets(Parting::isWaiting);
            }
        }
        player.clientView().part(this);
    }

    private void leaveTheirViews(WorldObject shown) {
        final Viewers gone = shown.takeOutViewers(this);
        if (gone != null) {
            shown.sendDespawn(gone::forEachPort);
        }
    }

    private static boolean isWaiting(WorldObject target) {
        return target instanceof Playable && isInRoom(target);
    }

    private void go(Leaver leaver, Predicate<Player> stillDue, Consumer<Player> piece) {
        final Player player = leaver.player;
        if (forgotten) {
            player.clientView().part(this);
        } else {
            // It dies or leaves the game before its turn: whoever has not forgotten it does so now.
            leaver.vanished.forEach(vanished ->
                    vanished.viewers.forEach(viewer -> viewer.clientView().forget(vanished.shown)));
        }
        // Its summon waits on, where nothing reaches it: it follows when the player has arrived.
        leaver.comeBack(player);
        player.clientView().endParting(this);
        if (leaver.client != null) {
            leaver.client.session().release();
        }
        try {
            if (player.isOnline() && !player.isTeleporting() && stillDue.test(player)) {
                piece.accept(player);
            }
        } finally {
            // Whose teleport has failed too. Who is on its way sees everybody when it arrives.
            if (player.isOnline() && player.isSpawned()) {
                for (Playable own : ownOf(player)) {
                    leaver.comeBack(own);
                    World.updateVisibility(own);
                    if (own.hasAI()) {
                        // A summon could not follow its owner.
                        own.getAI().setIntentionActive();
                    }
                }
            }
        }
    }
}
