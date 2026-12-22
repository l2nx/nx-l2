/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.GameClientGroup;
import app.l2nx.highfive.network.GameClientGroup.Lane;
import java.util.Arrays;
import java.util.Objects;
import java.util.function.Consumer;
import org.apache.commons.lang3.ArrayUtils;

/**
 * The players that have one object in view, by the event loop of their clients: a broadcast hands its frame over once per
 * group. A walk goes over those it started with, whoever comes or goes meanwhile. World loop only.
 */
final class Viewers {
    private static final Group[] NONE = {};

    private Group[] groups = NONE;
    // Of the lane of each group. A server has twice as many event loops as threads, and every pair of a crowd that
    // comes or goes looks for its own:
    // to visit the groups for it was a third of the time (JFR).
    private int[] hashes = ArrayUtils.EMPTY_INT_ARRAY;
    // Null while everybody sees the object whole.
    private Crowd crowd;
    // While one runs, a change leaves the groups it reads alone and puts others in their place.
    private int walks;

    /** Fills each group in place: nobody walks over them yet. */
    static Viewers of(Iterable<Player> players) {
        final Viewers viewers = new Viewers();
        for (Player viewer : players) {
            final Lane lane = viewer.clientView().lane();
            final int at = viewers.groupOf(lane);
            if (at < 0) {
                viewers.add(viewer, lane);
            } else {
                viewers.groups[at].append(viewer);
            }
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
            groups = ArrayUtils.add(groups, new Group(lane, new Player[] {viewer}, 1));
            hashes = ArrayUtils.add(hashes, Objects.hashCode(lane));
        } else {
            groups[at] = groups[at].with(viewer);
        }
    }

    /** @param lane the one the viewer was added with: a player that leaves has no client to ask any more */
    void remove(Player viewer, Lane lane) {
        if (crowd != null) {
            crowd.remove(viewer);
        }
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

    int size() {
        int size = 0;
        for (Group group : groups) {
            size += group.size;
        }
        return size;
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
                for (int i = 0; i < group.size; i++) {
                    action.accept(group.players[i]);
                }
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
        if (lane == null) {
            return -1;
        }
        final int hash = lane.hashCode();
        for (int at = 0; at < hashes.length; at++) {
            if (hashes[at] == hash && lane.equals(groups[at].lane)) {
                return at;
            }
        }
        return -1;
    }

    private boolean removeFrom(int at, Player viewer) {
        final Group group = groups[at];
        final int index = group.indexOf(viewer);
        if (index < 0) {
            return false;
        }
        if (group.size == 1) {
            groups = ArrayUtils.remove(groups, at);
            hashes = ArrayUtils.remove(hashes, at);
        } else {
            groups[at] = group.without(index);
        }
        return true;
    }

    private final class Group {
        private final Lane lane;
        private Player[] players;
        private int size;
        // Made for the first broadcast: in a mass arrival most groups change again before one.
        private ClientPort port;

        private Group(Lane lane, Player[] players, int size) {
            this.lane = lane;
            this.players = players;
            this.size = size;
        }

        private ClientPort port() {
            if (port == null) {
                port = size == 1 ? players[0].getPort() : GameClientGroup.of(lane, ports());
            }
            return port;
        }

        private ClientPort[] ports() {
            final ClientPort[] ports = new ClientPort[size];
            for (int i = 0; i < size; i++) {
                ports[i] = players[i].getPort();
            }
            return ports;
        }

        private void append(Player viewer) {
            if (size == players.length) {
                players = Arrays.copyOf(players, size * 2);
            }
            players[size++] = viewer;
        }

        // Into the spare part of the array, behind what a walk reads.
        private Group with(Player viewer) {
            final Player[] grown = size == players.length ? Arrays.copyOf(players, size * 2) : players;
            grown[size] = viewer;
            return new Group(lane, grown, size + 1);
        }

        private Group without(int index) {
            final Group rest = walks == 0 ? this : new Group(lane, players.clone(), size);
            System.arraycopy(rest.players, index + 1, rest.players, index, size - index - 1);
            rest.size--;
            rest.players[rest.size] = null;
            rest.port = null;
            return rest;
        }

        private int indexOf(Player viewer) {
            for (int i = 0; i < size; i++) {
                if (players[i] == viewer) {
                    return i;
                }
            }
            return -1;
        }
    }
}
