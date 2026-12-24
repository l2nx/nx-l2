/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication;

import app.l2nx.highfive.entity.Crowd;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.view.RelationShown;
import app.l2nx.highfive.replication.view.RelationsShown;
import app.l2nx.highfive.world.combat.Hostility;
import app.l2nx.highfive.world.combat.Relations;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/** Tells a client what the players and summons it sees are to its own player. */
public final class RelationUpdates {
    /** 20 bytes each: a packet of 8 KB, half of a full bag, which the client is known to take. */
    static final int MOST_IN_A_PACKET = 400;

    private RelationUpdates() {}

    /**
     * For a change of many at once, the start of a siege: each client that may see something else now is told in its turn, the members
     * first. One member at a time belongs to {@link #tellViewers}.
     */
    public static void changed(Collection<Player> members) {
        WorldPartition.assertOwner();
        final Set<Player> told = new ReferenceLinkedOpenHashSet<>(members);
        told.addAll(World.viewersOf(members));
        changedFor(told);
    }

    /** As {@link #changed}, for what only these players can see changed: the enemies of a clan are nothing to others. */
    public static void changedFor(Collection<Player> viewers) {
        WorldPartition.assertOwner();
        viewers.forEach(viewer -> Replication.markChanged(viewer, StateChange.RELATIONS));
        // Not in this pass: the siege is still about to change its zones. Whoever attacks its target by an old answer
        // gets karma for it.
        WorldPartition.loop().execute(() -> viewers.forEach(RelationUpdates::tellOfItsTarget));
    }

    /**
     * What the player is to others has changed, and each of its viewers may see it. It is told in its turn, those whose answer is
     * another one now. What the player itself sees changed belongs to {@link #changedFor}.
     */
    public static void changedToViewers(Player shown) {
        WorldPartition.assertOwner();
        Replication.markChanged(shown, StateChange.RELATION_TO_VIEWERS);
    }

    /** What the player is to others has changed, and what they are to it: it has joined a clan or left one. */
    public static void changedBothWays(Player player) {
        changedToViewers(player);
        changedFor(List.of(player));
    }

    /**
     * Only these players are something else to each other now, and to nobody else: a party, a duel. They are told at the end of the
     * pass, when all have come or gone, so thousands belong to {@link #changedFor}.
     */
    public static void changedAmong(Collection<Player> players) {
        changedBetween(players, players);
    }

    /** As {@link #changedAmong}, for each of the ones and each of the others: a party that joins a command channel. */
    public static void changedBetween(Collection<Player> ones, Collection<Player> others) {
        WorldPartition.assertOwner();
        final List<Player> here = List.copyOf(ones);
        final List<Player> there = List.copyOf(others);
        WorldPartition.loop().defer(() -> {
            here.forEach(shown -> tellIfChanged(shown, whoSee(shown, there)));
            if (!there.equals(here)) {
                there.forEach(shown -> tellIfChanged(shown, whoSee(shown, here)));
            }
        });
    }

    private static List<Player> whoSee(Player shown, List<Player> players) {
        return players.stream()
                .filter(viewer -> viewer.clientView().contains(shown))
                .toList();
    }

    /** The zones of {@link Hostility#attacksOnClick}; the others change nothing between players. */
    public static void crossed(Player player, ZoneId zone) {
        WorldPartition.assertOwner();
        switch (zone) {
            case PVP, SIEGE, PEACE, NO_PVP -> placeChanged(player);
            default -> {}
        }
    }

    /**
     * The player stands where others may attack it or not, and it them, by another rule than before: a border, a siege around it that
     * begins or ends, a boat. Whoever has selected the other is told in the next pass, everybody else in turn.
     */
    public static void placeChanged(Player player) {
        WorldPartition.assertOwner();
        // On the way into the world or through a teleport: who sees whom afterwards is told at first sight.
        if ((player.viewerCount() == 0) && player.clientView().isEmpty()) {
            return;
        }
        changedBothWays(player);
        WorldPartition.loop().execute(() -> tellWhoSelected(player));
    }

    private static void tellWhoSelected(Player shown) {
        shown.getStatus().forEachStatusListener(selecting -> {
            if ((selecting instanceof Player viewer) && viewer.clientView().contains(shown)) {
                tellIfChanged(shown, viewer);
            }
        });
    }

    /** The answer may still wait for its turn since a siege began, and a click is about to use it. */
    public static void tellOfItsTarget(Player viewer) {
        WorldPartition.assertOwner();
        final Player judged =
                viewer.getTarget() == null ? null : viewer.getTarget().controller();
        if (judged != null && viewer.clientView().contains(judged)) {
            tellIfChanged(judged, viewer);
        }
    }

    /** What the client was not told yet of all players in its view. */
    public static void tellChanged(Player viewer) {
        WorldPartition.assertOwner();
        final List<RelationShown> told = new ArrayList<>();
        for (WorldObject seen : viewer.clientView().objects()) {
            if (seen instanceof Player shown) {
                final Relations relations = Relations.of(shown, viewer);
                final boolean attackable = Hostility.attacksOnClick(viewer, shown);
                if (viewer.clientView().learnRelation(shown, relations, attackable)) {
                    told.add(shownAs(shown, relations, attackable));
                    if (shown.hasSummon()) {
                        told.add(shownAs(shown.getSummon(), relations, attackable));
                    }
                }
            }
        }
        for (int from = 0; from < told.size(); from += MOST_IN_A_PACKET) {
            viewer.tell(new RelationsShown(told.subList(from, Math.min(told.size(), from + MOST_IN_A_PACKET))));
        }
    }

    /** What one is to several viewers. */
    private record Answer(Relations relations, boolean attackable) {
        private static Answer of(Playable shown, Player viewer) {
            return new Answer(Relations.of(shown.controller(), viewer), Hostility.attacksOnClick(viewer, shown));
        }
    }

    /** Whoever waits for its own turn after {@link #changed} is told then, of everybody at once. */
    public static void tellViewersIfChanged(Player shown) {
        WorldPartition.assertOwner();
        final List<Player> viewers = new ArrayList<>();
        shown.forEachViewer(viewer -> {
            if (viewer.changedState(ReplicationLane.RELATIONS).isEmpty()) {
                viewers.add(viewer);
            }
        });
        tellIfChanged(shown, viewers);
    }

    public static void tellIfChanged(Player shown, Collection<Player> viewers) {
        WorldPartition.assertOwner();
        final Map<Answer, List<Player>> told = new LinkedHashMap<>();
        for (Player viewer : viewers) {
            final Answer answer = Answer.of(shown, viewer);
            if (viewer.clientView().learnRelation(shown, answer.relations(), answer.attackable())) {
                told.computeIfAbsent(answer, _ -> new ArrayList<>()).add(viewer);
            }
        }
        tellWithSummon(shown, told);
    }

    /** Karma and the PvP flag are not compared: who changes them calls {@link #tellViewers}. */
    public static void tellIfChanged(Player shown, Player viewer) {
        WorldPartition.assertOwner();
        final Relations relations = Relations.of(shown, viewer);
        final boolean attackable = Hostility.attacksOnClick(viewer, shown);
        if (viewer.clientView().learnRelation(shown, relations, attackable)) {
            tell(shown, viewer, relations, attackable);
        }
    }

    /**
     * Karma or the PvP flag has changed. Who sees the player whole is told first; when the flags of a crowd end together the others
     * wait for all of these.
     */
    public static void tellViewers(Player shown) {
        WorldPartition.assertOwner();
        // One that is only being loaded has karma too. Whoever sees it later is told at first sight.
        if (shown.viewerCount() == 0) {
            return;
        }
        MassWork.run(Kind.FLAG, () -> {
            final Crowd crowd = shown.crowd();
            if (crowd == null) {
                tellViewers(shown, _ -> true);
                return;
            }
            // Who sees it whole changes until the turn of the others.
            final Set<Player> told = new ReferenceOpenHashSet<>();
            tellViewers(shown, viewer -> !crowd.isFar(viewer) && told.add(viewer));
            MassWork.run(Kind.FLAG, () -> tellViewers(shown, viewer -> !told.contains(viewer)));
        });
    }

    private static void tellViewers(Player shown, Predicate<Player> which) {
        final Map<Answer, List<Player>> told = new LinkedHashMap<>();
        shown.forEachViewer(viewer -> {
            if (which.test(viewer)) {
                final Answer answer = Answer.of(shown, viewer);
                viewer.clientView().learnRelation(shown, answer.relations(), answer.attackable());
                told.computeIfAbsent(answer, _ -> new ArrayList<>()).add(viewer);
            }
        });
        tellWithSummon(shown, told);
    }

    public static void tell(Player shown, Player viewer) {
        WorldPartition.assertOwner();
        final Relations relations = Relations.of(shown, viewer);
        final boolean attackable = Hostility.attacksOnClick(viewer, shown);
        viewer.clientView().learnRelation(shown, relations, attackable);
        tell(shown, viewer, relations, attackable);
    }

    public static void tell(Summon shown, Player viewer) {
        WorldPartition.assertOwner();
        send(shown, viewer, Relations.of(shown.getOwner(), viewer), Hostility.attacksOnClick(viewer, shown));
    }

    /** After each look of it: the 557 client takes the relation of a summon from there, and a look for all has none. */
    public static void tell(Summon shown, Collection<Player> viewers) {
        WorldPartition.assertOwner();
        if (shown.getOwner() == null) {
            return;
        }
        final Map<Answer, List<Player>> told = new LinkedHashMap<>();
        viewers.forEach(viewer -> told.computeIfAbsent(Answer.of(shown, viewer), _ -> new ArrayList<>())
                .add(viewer));
        told.forEach((answer, to) -> Replication.tell(to, shownAs(shown, answer.relations(), answer.attackable())));
    }

    /** One frame for all who get the same answer: thousands of viewers are a handful of friends, enemies and strangers. */
    private static void tellWithSummon(Player shown, Map<Answer, List<Player>> told) {
        told.forEach((answer, to) -> {
            Replication.tell(to, shownAs(shown, answer.relations(), answer.attackable()));
            if (shown.hasSummon()) {
                Replication.tell(to, shownAs(shown.getSummon(), answer.relations(), answer.attackable()));
            }
        });
    }

    private static void tell(Player shown, Player viewer, Relations relations, boolean attackable) {
        send(shown, viewer, relations, attackable);
        if (shown.hasSummon()) {
            send(shown.getSummon(), viewer, relations, attackable);
        }
    }

    private static void send(Playable shown, Player viewer, Relations relations, boolean attackable) {
        viewer.tell(shownAs(shown, relations, attackable));
    }

    private static RelationShown shownAs(Playable shown, Relations relations, boolean attackable) {
        return RelationShown.builder()
                .handle(shown.getObjectId())
                .relations(relations)
                .attackable(attackable)
                .karma(shown.getKarma())
                .pvpFlag(shown.getPvpFlag())
                .build();
    }
}
