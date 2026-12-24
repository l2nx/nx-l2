/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.GameClientGroup;
import app.l2nx.highfive.network.GameClientGroup.Lane;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import org.apache.commons.lang3.ArrayUtils;

/**
 * The players that have one object in view, by the event loop of their clients: a broadcast hands its frame over once per
 * group. A walk goes over those it started with, whoever comes or goes meanwhile. World loop only.
 */
final class Viewers {
    // Temporary: 0 as it is, 1 ids and the last one takes the place, 2 also a new port instead of a copied one.
    public static final int FORM = Integer.parseInt(System.getenv().getOrDefault("FORM", "0"));
    private static final Group[] NONE = {};

    private Group[] groups = NONE;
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

    /** @return those who are leaving, {@code null} for nobody */
    Viewers takeOut(Parting parting) {
        final List<Group> left = new ArrayList<>(groups.length);
        final Viewers gone = new Viewers();
        for (Group group : groups) {
            int going = 0;
            for (int i = 0; i < group.size; i++) {
                if (parting.includes(group.players[i])) {
                    going++;
                }
            }
            if (going == 0) {
                left.add(group);
                continue;
            }
            if (going == group.size) {
                // With the port it has.
                gone.groups = ArrayUtils.add(gone.groups, group);
                continue;
            }
            final Player[] parted = new Player[going];
            final Player[] rest = new Player[group.size - going];
            int partedSize = 0;
            int restSize = 0;
            for (int i = 0; i < group.size; i++) {
                final Player viewer = group.players[i];
                if (parting.includes(viewer)) {
                    parted[partedSize++] = viewer;
                } else {
                    rest[restSize++] = viewer;
                }
            }
            gone.groups = ArrayUtils.add(gone.groups, gone.new Group(group.lane, parted, partedSize));
            left.add(new Group(group.lane, rest, restSize));
        }
        if (gone.isEmpty()) {
            return null;
        }
        groups = left.toArray(NONE);
        if (crowd != null) {
            crowd.takeOut(parting);
        }
        return gone;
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
        for (int at = 0; (lane != null) && (at < groups.length); at++) {
            if (lane.equals(groups[at].lane)) {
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
        } else {
            groups[at] = group.without(index);
        }
        return true;
    }

    private final class Group {
        private final Lane lane;
        private Player[] players;
        private int[] ids;
        private int size;
        // Made for the first broadcast to more than one, and kept up to date from then on.
        private GameClientGroup clients;

        private Group(Lane lane, Player[] players, int size) {
            this.lane = lane;
            this.players = players;
            this.size = size;
            ids = new int[FORM == 0 ? 0 : players.length];
            for (int i = 0; FORM != 0 && i < size; i++) {
                ids[i] = players[i].getObjectId();
            }
        }

        private ClientPort port() {
            if (size == 1) {
                return players[0].getPort();
            }
            if (clients == null) {
                clients = new GameClientGroup(ports());
            }
            return clients;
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
                ids = FORM == 0 ? ids : Arrays.copyOf(ids, size * 2);
            }
            if (FORM != 0) {
                ids[size] = viewer.getObjectId();
            }
            players[size++] = viewer;
            if (clients != null) {
                clients.add(viewer.getPort());
            }
        }

        // Into the spare part of the array, behind what a walk reads.
        private Group with(Player viewer) {
            final Player[] grown = size == players.length ? Arrays.copyOf(players, size * 2) : players;
            grown[size] = viewer;
            final Group more;
            if (FORM == 0) {
                more = new Group(lane, grown, size + 1);
            } else {
                final int[] grownIds = grown == players ? ids : Arrays.copyOf(ids, grown.length);
                grownIds[size] = viewer.getObjectId();
                more = new Group(lane, grown, 0);
                more.ids = grownIds;
                more.size = size + 1;
            }
            more.clients = clients;
            if (clients != null) {
                clients.add(viewer.getPort());
            }
            return more;
        }

        private Group without(int index) {
            if (FORM != 0) {
                final Group rest = walks == 0 ? this : new Group(lane, players.clone(), size);
                final int last = rest.size - 1;
                rest.players[index] = rest.players[last];
                rest.players[last] = null;
                rest.ids[index] = rest.ids[last];
                rest.size = last;
                if (FORM == 1) {
                    rest.clients = clients;
                    if (clients != null) {
                        clients.remove(index);
                    }
                } else {
                    rest.clients = null;
                }
                return rest;
            }
            final Group rest = walks == 0 ? this : new Group(lane, players.clone(), size);
            rest.clients = clients;
            System.arraycopy(rest.players, index + 1, rest.players, index, size - index - 1);
            rest.size--;
            rest.players[rest.size] = null;
            if (clients != null) {
                clients.remove(index);
            }
            return rest;
        }

        private int indexOf(Player viewer) {
            if (FORM != 0) {
                final int id = viewer.getObjectId();
                for (int i = 0; i < size; i++) {
                    if (ids[i] == id) {
                        return i;
                    }
                }
                return -1;
            }
            for (int i = 0; i < size; i++) {
                if (players[i] == viewer) {
                    return i;
                }
            }
            return -1;
        }
    }
}
