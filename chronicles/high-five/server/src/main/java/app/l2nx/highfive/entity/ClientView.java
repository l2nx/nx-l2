/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.network.GameClientGroup;
import app.l2nx.highfive.network.GameClientGroup.Lane;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.world.combat.Relations;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import java.time.Duration;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Set;

/**
 * The objects spawned on one player's client. Every object keeps the reverse side, its viewers, and both change only
 * here. Compared by identity, since an object's id can change; linked, so the order does not depend on it.
 */
@SingleWriter
public final class ClientView {
    /** Characters new to a client in one {@link #INTERVAL}; more of them come in turns, the nearest first. */
    public static final int MOST_AT_ONCE = 100;

    public static final Duration INTERVAL = Duration.ofMillis(50);

    /** Found in one search for several turns. */
    private static final int NEAREST = 400;

    // Small and given out again, so that a set of viewers can be a row of bits.
    private static final BitSet TAKEN_NUMBERS = new BitSet();
    private static final int NO_NUMBER = -1;
    /** So many lists of viewers one player leaves at a turn: each lies somewhere else in memory, thousands take longer than a pass may. */
    private static final int LEFT_AT_ONCE = 500;
    /** To take so many out of a list costs as much as to read it. */
    private static final int LEAVERS_FOR_A_READ = 8;

    private static final int NOTHING_TOLD = -1;

    private final Player viewer;
    private final ViewTables.Seen objects;
    // By the handle of a player or a summon in view: what the client was last told it is to its own player.
    private final ViewTables.Told relations;
    // Of the one client a player has in its life: it loses that client before its view is emptied.
    private Lane lane;
    private ClientPort address;
    // Only while the client has something in view.
    private int number = NO_NUMBER;
    private long countedUntil = Long.MIN_VALUE;
    private int countedInTurns;
    private boolean waiting;
    private boolean trimDue;
    // Null unless the viewer is being sent away with others.
    private Parting parting;
    // The instance the viewer waits outside of meanwhile.
    private int cameFrom;
    // Of the last search, the nearest last.
    private final List<WorldObject> next = new ArrayList<>();
    // In view, and still to be sent once more, the nearest last.
    private final List<WorldObject> again = new ArrayList<>();
    // Of a view that is closed: whose viewers its player still stands among. Null for any other.
    private List<WorldObject> toLeave;
    private final List<Runnable> whenLeft = new ArrayList<>();

    public ClientView(Player viewer, int viewerId) {
        this.viewer = viewer;
        objects = new ViewTables.Seen(viewerId);
        relations = new ViewTables.Told(viewerId);
        relations.defaultReturnValue(NOTHING_TOLD);
    }

    public boolean contains(WorldObject object) {
        WorldPartition.assertOwner();
        return objects.contains(object);
    }

    public boolean isEmpty() {
        WorldPartition.assertOwner();
        return objects.isEmpty();
    }

    /** Returns true only when this call put the object on the client; a player without a client sees nothing. */
    boolean show(WorldObject object) {
        if (!take(object)) {
            return false;
        }
        send(object, List.of(viewer));
        return true;
    }

    /** {@link #show} without the send, which the caller owes the client before anything else about the object. */
    boolean take(WorldObject object) {
        WorldPartition.assertOwner();
        // An earlier send of the same walk may have taken either of them out of the world.
        if (viewer.isInOfflineMode()
                || !viewer.isSpawned()
                || !object.isSpawned()
                || !object.isVisibleFor(viewer)
                || !objects.add(object)) {
            return false;
        }

        if (lane == null) {
            lane = GameClientGroup.laneOf(address());
        }
        if (number == NO_NUMBER) {
            number = TAKEN_NUMBERS.nextClearBit(0);
            TAKEN_NUMBERS.set(number);
            if (parting != null) {
                parting.counts(number);
            }
        }
        object.addViewer(viewer, lane);
        if (comesInTurn(object)) {
            countedInTurns++;
        }
        return true;
    }

    /**
     * Where the lists send what their viewers are told. The first one for good: the player leaves the last list some passes after its
     * client is gone, and until then it is a receiver like the others.
     */
    ClientPort address() {
        if (address == null) {
            address = viewer.getPort();
        }
        return address;
    }

    /** Of these there may be thousands around somebody who arrives: it is shown them the nearest first, a part in each interval. */
    static boolean comesInTurn(WorldObject object) {
        return object instanceof Playable || object instanceof GroundItem;
    }

    boolean hasRoomFor(int objects) {
        final long now = WorldPartition.loop().gameNow();
        if (now >= countedUntil) {
            countedUntil = now + INTERVAL.toMillis();
            countedInTurns = 0;
        }
        return !waiting && countedInTurns + objects <= MOST_AT_ONCE;
    }

    void waitForTurn() {
        if (!waiting) {
            waiting = true;
            Replication.fillView(viewer);
        }
    }

    public boolean isWaiting() {
        WorldPartition.assertOwner();
        return waiting;
    }

    /** Its own and its party are not kept waiting. */
    boolean isClose(WorldObject shown) {
        final Player other = shown instanceof Playable character ? character.controller() : null;
        return other == viewer || (other != null && viewer.getParty() != null && viewer.getParty() == other.getParty());
    }

    /** Who acts on the viewer is seen, whoever stands nearer. */
    public void showOutOfTurn(Creature shown) {
        WorldPartition.assertOwner();
        if (waiting && mayShow(shown) && World.areNeighbours(viewer, shown)) {
            show(shown);
        }
    }

    /**
     * Into the view without the send, as {@link #take}. Whoever came or left since the last search is found by the next one: the view is
     * whole when all whom a search finds have their turn at once.
     */
    public List<WorldObject> takeNearest(int most) {
        WorldPartition.assertOwner();
        final List<WorldObject> taken = new ArrayList<>(most);
        if (parting != null) {
            // It is about to leave; whoever stays is given its turn again.
            waiting = false;
            return taken;
        }
        takeFound(most, taken);
        takeAgain(most, taken);
        if (taken.size() < most) {
            // Once in a turn, whatever becomes of those it finds. Who has no client is shown nobody.
            World.findUnseen(viewer, NEAREST, next);
            final boolean moreThanAsked = next.size() == NEAREST;
            takeFound(most, taken);
            waiting = (moreThanAsked || !next.isEmpty()) && !viewer.isInOfflineMode();
        }
        return taken;
    }

    private void takeFound(int most, List<WorldObject> taken) {
        while (!next.isEmpty() && taken.size() < most) {
            final WorldObject nearest = next.removeLast();
            if (mayShow(nearest) && World.areNeighbours(viewer, nearest) && take(nearest)) {
                taken.add(nearest);
            }
        }
    }

    /** @return whether the client has not been told this yet; one that is not in view is always told */
    public boolean learnRelation(Playable shown, Relations told, boolean attackable) {
        WorldPartition.assertOwner();
        final int answer = (told.bits() << 1) | (attackable ? 1 : 0);
        if (relations.get(shown.getObjectId()) == answer) {
            return false;
        }
        if (objects.contains(shown)) {
            relations.put(shown.getObjectId(), answer);
        }
        return true;
    }

    int number() {
        return number;
    }

    Lane lane() {
        return lane;
    }

    public List<WorldObject> objects() {
        WorldPartition.assertOwner();
        return List.copyOf(objects);
    }

    /**
     * Everything the client has already, once more: what may be there by the thousand in turns as for somebody who arrives, the nearest
     * in this pass. All of it stays in view meanwhile.
     */
    public void resend() {
        WorldPartition.assertOwner();
        again.clear();
        try (ScratchBuffers.Snapshot<WorldObject> shown = ScratchBuffers.snapshot(objects)) {
            for (int i = 0; i < shown.size(); i++) {
                final WorldObject object = shown.get(i);
                if (comesInTurn(object)) {
                    again.add(object);
                } else if (objects.contains(object) && mayShow(object)) {
                    send(object, List.of(viewer));
                }
            }
        }
        if (!again.isEmpty()) {
            World.nearestLast(viewer, again);
            waitForTurn();
        }
    }

    private void takeAgain(int most, List<WorldObject> taken) {
        while (!again.isEmpty() && taken.size() < most) {
            final WorldObject object = again.removeLast();
            if (objects.contains(object) && mayShow(object)) {
                taken.add(object);
            }
        }
    }

    /** What the client is owed after {@link #take}. */
    public static void send(WorldObject object, List<Player> viewers) {
        WorldPartition.assertOwner();
        if (viewers.size() == 1) {
            object.sendInfo(viewers.getFirst());
        } else {
            object.showTo(viewers);
        }
        if (object.isCreature()) {
            object.asCreature().getStats().shownMeanwhile();
            final CreatureAI ai = object.asCreature().getAI();
            if (ai != null) {
                ai.describeStateTo(viewers);
            }
        }
    }

    void hide(WorldObject object) {
        WorldPartition.assertOwner();
        if (forget(object)) {
            object.sendDespawn(send -> send.accept(viewer.getPort()));
        }
    }

    /** Without telling the client; false when the object was not in the view. */
    boolean forget(WorldObject object) {
        WorldPartition.assertOwner();
        if (!objects.remove(object)) {
            return false;
        }

        object.removeViewer(viewer, lane);
        relations.remove(object.getObjectId());
        if (isTooLarge() && !trimDue) {
            // Behind those who leave, a piece for each view: a crowd leaves all of them too large at once.
            trimDue = true;
            MassWork.run(Kind.CROWD, this::trim);
        }
        return true;
    }

    boolean isTooLarge() {
        return objects.isTooLarge();
    }

    private void trim() {
        trimDue = false;
        objects.trim();
        relations.trim();
    }

    void hideUnseen() {
        WorldPartition.assertOwner();
        try (ScratchBuffers.Snapshot<WorldObject> shown = ScratchBuffers.snapshot(objects)) {
            for (int i = 0; i < shown.size(); i++) {
                final WorldObject object = shown.get(i);
                if (!mayShow(object)) {
                    hide(object);
                }
            }
        }
    }

    boolean mayShow(WorldObject object) {
        WorldPartition.assertOwner();
        return (object.getInstanceId() == viewer.getInstanceId()) && object.isVisibleFor(viewer);
    }

    public void clear() {
        WorldPartition.assertOwner();
        // At the end, once.
        trimDue = true;
        next.clear();
        waiting = false;
        try (ScratchBuffers.Snapshot<WorldObject> shown = ScratchBuffers.snapshot(objects)) {
            for (int i = 0; i < shown.size(); i++) {
                hide(shown.get(i));
            }
        }
        trim();
        giveNumberBack();
    }

    /**
     * For good: the client goes. At once nothing is in view any more, so no walk over viewers finds the player. The lists of viewers it
     * leaves in turns, and until the last one its number stays its own and its connection an address for what the others are told.
     * Never opened again: a player gets a client only when it is built, so whoever comes back is another player with a view of its own.
     */
    public void close() {
        WorldPartition.assertOwner();
        if (toLeave != null) {
            return;
        }
        next.clear();
        again.clear();
        waiting = false;
        toLeave = new ArrayList<>(objects);
        objects.clear();
        relations.clear();
        trim();
        if (toLeave.isEmpty()) {
            // It stands in no list and has no number to be taken out of one by.
            end();
        } else {
            MassWork.leaveLists(this);
        }
    }

    /** For {@link MassWork}: views that were closed right after each other. */
    public static void leaveTogether(List<ClientView> leaving) {
        WorldPartition.assertOwner();
        if (leaving.size() == 1) {
            leaveNext(leaving, leaving.getFirst().toLeave);
            return;
        }
        // Those of one crowd stand in nearly the same lists.
        final Set<WorldObject> lists = new ReferenceLinkedOpenHashSet<>();
        leaving.forEach(view -> lists.addAll(view.toLeave));
        leaveNext(leaving, new ArrayList<>(lists));
    }

    // Before the next player goes: thousands may be thrown out at once, and each keeps a list of
    // thousands until it is done. A piece of nobody: those of the player are finished when it leaves
    // the world.
    private static void leaveNext(List<ClientView> leaving, List<WorldObject> lists) {
        MassWork.goOnLeaving(() -> leaveSome(leaving, lists));
    }

    private static void leaveSome(List<ClientView> leaving, List<WorldObject> lists) {
        final int count = LEFT_AT_ONCE / (1 + leaving.size() / LEAVERS_FOR_A_READ);
        final List<WorldObject> last = lists.subList(Math.max(0, lists.size() - count), lists.size());
        final List<WorldObject> some = List.copyOf(last);
        last.clear();
        // Whatever goes wrong with one of them, the others leave, and somebody waits for the end.
        for (WorldObject object : some) {
            for (ClientView view : leaving) {
                PlayerLifecycles.guarded(
                        "a list of viewers", view.viewer, () -> object.removeViewer(view.viewer, view.lane));
            }
        }
        if (lists.isEmpty()) {
            leaving.forEach(ClientView::end);
        } else {
            leaveNext(leaving, lists);
        }
    }

    private void end() {
        toLeave = null;
        giveNumberBack();
        whenLeft.forEach(work -> PlayerLifecycles.guarded("end of the exit", viewer, work));
        whenLeft.clear();
    }

    /** Its player still stands among viewers, but sees nothing any more. */
    boolean isClosing() {
        return toLeave != null;
    }

    /** Runs the work when nobody has the player among its viewers any more: at once, unless a close is under way. */
    public void whenLeft(Runnable work) {
        WorldPartition.assertOwner();
        if (isClosing()) {
            whenLeft.add(work);
        } else {
            work.run();
        }
    }

    private void giveNumberBack() {
        if (objects.isEmpty() && !isClosing() && number != NO_NUMBER) {
            TAKEN_NUMBERS.clear(number);
            if (parting != null) {
                parting.countsNoMore(number);
            }
            number = NO_NUMBER;
        }
    }

    boolean join(Parting joined) {
        if (parting != null) {
            return false;
        }
        parting = joined;
        cameFrom = viewer.getInstanceId();
        if (number != NO_NUMBER) {
            joined.counts(number);
        }
        return true;
    }

    int cameFrom() {
        return cameFrom;
    }

    boolean isParting(Parting from) {
        return parting == from;
    }

    void endParting(Parting ended) {
        if (parting == ended) {
            parting = null;
        }
    }

    /**
     * Without the characters it is parted from. Only those: who is about to leave with another crowd is still a viewer of the rest, and its
     * number has to stay its own until that is over.
     */
    void part(Parting from) {
        final boolean leaves = isParting(from);
        final List<WorldObject> kept = new ArrayList<>();
        for (WorldObject object : objects) {
            // Who leaves loses everybody. Parting has taken it out of their viewers and told its client:
            // vanish for its own crowd, forgetThem for all others near, also for who waits to leave with
            // another crowd. Things and NPCs stay, and go as at any other time.
            final boolean gone = object instanceof Playable playable
                    && (leaves
                            ? object.getInstanceId() != viewer.getInstanceId()
                            : from.includes(playable.controller()));
            if (!gone) {
                kept.add(object);
            }
        }
        if (kept.size() == objects.size()) {
            return;
        }
        final Int2IntOpenHashMap known = new Int2IntOpenHashMap();
        for (WorldObject object : kept) {
            final int relation = relations.get(object.getObjectId());
            if (relation != NOTHING_TOLD) {
                known.put(object.getObjectId(), relation);
            }
        }
        objects.clear();
        objects.addAll(kept);
        relations.clear();
        relations.putAll(known);
        // A few are left of thousands.
        trim();
        giveNumberBack();
    }
}
