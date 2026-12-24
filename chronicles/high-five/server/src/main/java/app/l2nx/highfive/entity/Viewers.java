/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.GameClientGroup;
import app.l2nx.highfive.network.GameClientGroup.Lane;
import app.l2nx.network.channel.outbound.Members;
import it.unimi.dsi.fastutil.ints.IntArrays;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import org.apache.commons.lang3.ArrayUtils;

/**
 * The players that have one object in view, by the event loop of their clients: a broadcast hands its frame over once per
 * group. A walk goes over those it started with, whoever comes or goes meanwhile. World loop only.
 */
final class Viewers {
    private static final Group[] NONE = {};
    /**
     * So few are read one by one. An object seen by thousands has a row of bits, as thousands of these are asked at once, and keeps it
     * down to half of a few: who comes and goes at the limit makes none.
     */
    static final int FEW = 16;

    private Group[] groups = NONE;
    // Of all groups: whoever leaves a crowd leaves thousands of lists, and to add up would read every group of each.
    private int size;
    // Of the views of all viewers. Null for a few.
    private BitSet numbers;
    // Null while everybody sees the object whole.
    private Crowd crowd;
    // While one runs, a change leaves the groups it reads alone and puts others in their place.
    private int walks;

    static Viewers of(Iterable<Player> players) {
        final Viewers viewers = new Viewers();
        for (Player viewer : players) {
            viewers.add(viewer, viewer.clientView().lane());
        }
        return viewers;
    }

    boolean isEmpty() {
        return groups.length == 0;
    }

    /** @param lane {@code null} for a client that joins no group */
    void add(Player viewer, Lane lane) {
        if (crowd != null) {
            crowd.add(viewer);
        }
        final int at = groupOf(lane);
        if (at < 0) {
            groups = ArrayUtils.add(groups, new Group(lane, viewer));
        } else {
            changeable(at).add(viewer);
        }
        size++;
        if (numbers != null) {
            numbers.set(numberOf(viewer));
        } else if (size > FEW) {
            final BitSet all = new BitSet();
            collectNumbers(all);
            numbers = all;
        }
    }

    /**
     * Those chosen and nobody else. Only who comes and who goes is changed: from one choice of a crowd to the next that is a
     * few of hundreds, and a list made anew makes the ports of all its groups anew, for the next broadcast.
     *
     * @param chosen each once
     * @return how many came or went
     */
    int become(Iterable<Player> chosen) {
        final BitSet now = new BitSet();
        collectNumbers(now);
        final BitSet next = new BitSet();
        for (Player viewer : chosen) {
            next.set(numberOf(viewer));
        }
        final BitSet changed = (BitSet) now.clone();
        changed.xor(next);
        if (changed.isEmpty()) {
            return 0;
        }
        // First who comes: a group that nobody is left in loses its port.
        for (Player viewer : chosen) {
            if (!now.get(numberOf(viewer))) {
                add(viewer, viewer.clientView().lane());
            }
        }
        final List<Player> gone = new ArrayList<>();
        forEach(viewer -> {
            if (!next.get(numberOf(viewer))) {
                gone.add(viewer);
            }
        });
        gone.forEach(viewer -> remove(viewer, viewer.clientView().lane()));
        return changed.cardinality();
    }

    /** @param lane the one the viewer was added with: a player that leaves has no client to ask any more */
    void remove(Player viewer, Lane lane) {
        if (crowd != null) {
            crowd.remove(viewer);
        }
        removeFromGroups(viewer, lane);
        if (numbers != null) {
            numbers.clear(numberOf(viewer));
            dropNumbersOfAFew();
        }
    }

    private void removeFromGroups(Player viewer, Lane lane) {
        final int known = groupOf(lane);
        if (known >= 0) {
            removeFrom(known, viewer);
            return;
        }
        for (int at = 0; at < groups.length; at++) {
            if (removeFrom(at, viewer)) {
                return;
            }
        }
    }

    private void dropNumbersOfAFew() {
        if (size <= FEW / 2) {
            numbers = null;
        }
    }

    /** @return those who are leaving, {@code null} for nobody */
    Viewers takeOut(Parting parting) {
        final List<Group> left = new ArrayList<>(groups.length);
        final Viewers gone = new Viewers();
        for (Group group : groups) {
            final Group parted = new Group(group.lane, parting::includes, group);
            gone.size += parted.size();
            if (parted.isEmpty()) {
                left.add(group);
            } else if (parted.size() == group.size()) {
                // With the port it has.
                gone.groups = ArrayUtils.add(gone.groups, group);
            } else {
                gone.groups = ArrayUtils.add(gone.groups, parted);
                left.add(new Group(group.lane, viewer -> !parting.includes(viewer), group));
            }
        }
        if (gone.isEmpty()) {
            return null;
        }
        groups = left.toArray(NONE);
        size -= gone.size;
        if (numbers != null) {
            gone.numbers = (BitSet) numbers.clone();
            gone.numbers.and(parting.numbers());
            numbers.andNot(parting.numbers());
            dropNumbersOfAFew();
        }
        if (crowd != null) {
            crowd.takeOut(parting);
        }
        return gone;
    }

    int size() {
        return size;
    }

    /** Adds the numbers of their views. */
    void collectNumbers(BitSet target) {
        if (numbers != null) {
            target.or(numbers);
        } else {
            forEach(viewer -> target.set(numberOf(viewer)));
        }
    }

    boolean includes(Player viewer) {
        if (numbers != null) {
            final int number = numberOf(viewer);
            return number >= 0 && numbers.get(number);
        }
        for (Group group : groups) {
            if (group.indexOf(viewer) >= 0) {
                return true;
            }
        }
        return false;
    }

    // Who is in a list has one: a view takes it before its first object and gives it back after its last.
    private static int numberOf(Player viewer) {
        return viewer.clientView().number();
    }

    Crowd crowd() {
        return crowd;
    }

    void becomeCrowd(WorldObject shown) {
        crowd = new Crowd(this, shown);
    }

    void endCrowd() {
        crowd = null;
    }

    void forEach(Consumer<Player> action) {
        final Group[] started = groups.clone();
        walks++;
        try {
            for (Group group : started) {
                group.forEach(action);
            }
        } finally {
            walks--;
        }
    }

    /** @param action sends only, so it changes no viewer */
    void forEachPort(Consumer<ClientPort> action) {
        for (Group group : groups) {
            action.accept(group.port());
        }
    }

    private int groupOf(Lane lane) {
        for (int at = 0; (lane != null) && (at < groups.length); at++) {
            if (lane.equals(groups[at].lane)) {
                return at;
            }
        }
        return -1;
    }

    private boolean removeFrom(int at, Player viewer) {
        final int index = groups[at].indexOf(viewer);
        if (index < 0) {
            return false;
        }
        if (groups[at].size() == 1) {
            groups = ArrayUtils.remove(groups, at);
        } else {
            changeable(at).remove(index);
        }
        size--;
        return true;
    }

    private Group changeable(int at) {
        if (walks > 0) {
            groups[at] = new Group(groups[at]);
        }
        return groups[at];
    }

    /** A viewer is searched for by its handle: to compare references would read each of them, see {@link Members}. */
    private static final class Group {
        private final Lane lane;
        private final Members<Player> players;
        // Of the player at the same index.
        private int[] handles;
        // Made for the first broadcast to more than one, and kept up to date from then on.
        private GameClientGroup clients;

        private Group(Lane lane, Player first) {
            this.lane = lane;
            players = new Members<>(new Player[] {first}, 1);
            handles = new int[] {first.getObjectId()};
        }

        /** Some of another group, which stays as it is. */
        private Group(Lane lane, Predicate<Player> chosen, Group from) {
            this.lane = lane;
            final Player[] some = new Player[from.size()];
            final int[] theirs = new int[some.length];
            int count = 0;
            for (int i = 0; i < some.length; i++) {
                final Player viewer = from.players.get(i);
                if (chosen.test(viewer)) {
                    some[count] = viewer;
                    theirs[count++] = from.handles[i];
                }
            }
            players = new Members<>(Arrays.copyOf(some, count), count);
            handles = Arrays.copyOf(theirs, count);
        }

        /** Takes the place of the other one, and its port with it. */
        private Group(Group other) {
            lane = other.lane;
            players = new Members<>(other.players.copy(), other.size());
            handles = Arrays.copyOf(other.handles, other.size());
            clients = other.clients;
        }

        private boolean isEmpty() {
            return size() == 0;
        }

        private int size() {
            return players.size();
        }

        private void forEach(Consumer<Player> action) {
            for (int i = 0; i < players.size(); i++) {
                action.accept(players.get(i));
            }
        }

        private void add(Player viewer) {
            final int at = players.size();
            players.add(viewer);
            handles = IntArrays.grow(handles, at + 1);
            handles[at] = viewer.getObjectId();
            if (clients != null) {
                clients.add(viewer.clientView().address());
            }
        }

        private void remove(int index) {
            players.remove(index);
            handles[index] = handles[players.size()];
            if (clients != null) {
                clients.remove(index);
            }
        }

        private int indexOf(Player viewer) {
            final int handle = viewer.getObjectId();
            for (int i = 0; i < players.size(); i++) {
                if (handles[i] == handle && players.get(i) == viewer) {
                    return i;
                }
            }
            return -1;
        }

        private ClientPort port() {
            if (players.size() == 1) {
                return players.get(0).clientView().address();
            }
            if (clients == null) {
                clients = new GameClientGroup(Arrays.stream(players.copy())
                        .map(viewer -> viewer.clientView().address())
                        .toArray(ClientPort[]::new));
            }
            return clients;
        }
    }
}
