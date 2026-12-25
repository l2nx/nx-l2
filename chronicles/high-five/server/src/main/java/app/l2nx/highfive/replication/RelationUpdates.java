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
import java.util.function.BooleanSupplier;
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
     * What the player or the summon is to others has changed, and each of its viewers may see it. It is told in its turn, those whose
     * answer is another one now; a player with its summon. What the player itself sees changed belongs to {@link #changedFor}.
     */
    public static void changedToViewers(Playable shown) {
        WorldPartition.assertOwner();
        Replication.markChanged(shown, StateChange.RELATION_TO_VIEWERS);
    }

    /** What the player is to others has changed, and what they are to it: it has joined a clan or a command channel, or left one. */
    public static void changedBothWays(Player player) {
        changedToViewers(player);
        changedFor(List.of(player));
    }

    /**
     * Only these players are something else to each other now, and to nobody else: a party, a duel. They are told at the end of the
     * pass, when all have come or gone. For a few: a command channel has no limit and belongs to {@link #changedBothWays}.
     */
    public static void changedAmong(Collection<Player> players) {
        WorldPartition.assertOwner();
        final List<Player> few = List.copyOf(players);
        WorldPartition.loop().defer(() -> few.forEach(shown -> tellThoseWhoSee(shown, few)));
    }

    private static void tellThoseWhoSee(Player shown, List<Player> players) {
        tell(shown, whoSee(shown, players), true);
        if (shown.hasSummon()) {
            tell(shown.getSummon(), whoSee(shown.getSummon(), players), true);
        }
    }

    private static List<Player> whoSee(Playable shown, Collection<Player> players) {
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

    /** Its own place counts for peace only, the other zones are asked of its owner. */
    public static void crossed(Summon summon, ZoneId zone) {
        WorldPartition.assertOwner();
        if ((zone == ZoneId.PEACE || zone == ZoneId.NO_PVP) && summon.viewerCount() > 0) {
            changedToViewers(summon);
            WorldPartition.loop().execute(() -> tellWhoSelected(summon));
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

    private static void tellWhoSelected(Playable shown) {
        shown.getStatus().forEachStatusListener(selecting -> {
            if ((selecting instanceof Player viewer) && viewer.clientView().contains(shown)) {
                tellIfChanged(shown, viewer);
            }
        });
    }

    /** The answer may still wait for its turn since a siege began, and a click is about to use it. */
    public static void tellOfItsTarget(Player viewer) {
        WorldPartition.assertOwner();
        if (viewer.getTarget() != null) {
            tellOfASelected(viewer.getTarget(), viewer);
        }
    }

    /** Who answers for the target; a summon answers for itself, since its own place counts. */
    public static void tellOfASelected(WorldObject target, Player viewer) {
        WorldPartition.assertOwner();
        final Playable judged = target instanceof Summon summon ? summon : target.controller();
        if (judged != null && viewer.clientView().contains(judged)) {
            tellIfChanged(judged, viewer);
        }
    }

    /**
     * What the client was not told yet of all players and summons in its view, up to {@link #MOST_IN_A_PACKET} of them at a call: at the
     * begin of a siege of thousands the loop is held by one client longer than by a whole pass.
     *
     * @return says whether there are more
     */
    public static BooleanSupplier changesInParts(Player viewer) {
        WorldPartition.assertOwner();
        final List<WorldObject> seen = viewer.clientView().objects();
        final int[] next = {0};
        return () -> {
            final int from = next[0];
            next[0] = Math.min(seen.size(), from + MOST_IN_A_PACKET);
            tellChanged(viewer, seen.subList(from, next[0]));
            return next[0] < seen.size();
        };
    }

    /** All of {@link #changesInParts} at once. */
    public static void tellChanged(Player viewer) {
        final BooleanSupplier parts = changesInParts(viewer);
        while (parts.getAsBoolean()) {}
    }

    private static void tellChanged(Player viewer, List<WorldObject> part) {
        final List<RelationShown> told = new ArrayList<>();
        for (WorldObject seen : part) {
            if (seen instanceof Playable shown
                    && shown.controller() != null
                    // It may have gone since the part before.
                    && viewer.clientView().contains(shown)) {
                final Answer answer = Answer.of(shown, viewer);
                if (answer.isNewTo(viewer, shown)) {
                    told.add(shownAs(shown, answer));
                }
            }
        }
        if (!told.isEmpty()) {
            viewer.tell(new RelationsShown(told));
        }
    }

    /** What one is to several viewers. */
    private record Answer(Relations relations, boolean attackable) {
        private static Answer of(Playable shown, Player viewer) {
            return new Answer(Relations.of(shown.controller(), viewer), Hostility.attacksOnClick(viewer, shown));
        }

        private boolean isNewTo(Player viewer, Playable shown) {
            return viewer.clientView().learnRelation(shown, relations, attackable);
        }
    }

    /** Whoever waits for its own turn after {@link #changed} is told then, of everybody at once. */
    public static void tellViewersIfChanged(Playable shown) {
        WorldPartition.assertOwner();
        final List<Player> viewers = new ArrayList<>();
        shown.forEachViewer(viewer -> {
            if (viewer.changedState(ReplicationLane.RELATIONS).isEmpty()) {
                viewers.add(viewer);
            }
        });
        tell(shown, viewers, true);
        if (shown instanceof Player player && player.hasSummon()) {
            tellViewersIfChanged(player.getSummon());
        }
    }

    /** Karma and the PvP flag are not compared: who changes them calls {@link #tellViewers}. */
    public static void tellIfChanged(Playable shown, Collection<Player> viewers) {
        WorldPartition.assertOwner();
        tellWithSummon(shown, viewers, true);
    }

    public static void tellIfChanged(Playable shown, Player viewer) {
        tellIfChanged(shown, List.of(viewer));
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
        if (shown.hasSummon()) {
            changedToViewers(shown.getSummon());
        }
    }

    private static void tellViewers(Player shown, Predicate<Player> which) {
        final List<Player> viewers = new ArrayList<>();
        shown.forEachViewer(viewer -> {
            if (which.test(viewer)) {
                viewers.add(viewer);
            }
        });
        tellWithSummon(shown, viewers, false);
    }

    public static void tell(Player shown, Player viewer) {
        WorldPartition.assertOwner();
        tellWithSummon(shown, List.of(viewer), false);
    }

    public static void tell(Summon shown, Player viewer) {
        tell(shown, List.of(viewer));
    }

    /** After each look of it: the 557 client takes the relation of a summon from there, and a look for all has none. */
    public static void tell(Summon shown, Collection<Player> viewers) {
        WorldPartition.assertOwner();
        tell(shown, viewers, false);
    }

    /** Whoever does not see the summon is told of it at first sight. */
    private static void tellWithSummon(Playable shown, Collection<Player> viewers, boolean onlyNews) {
        tell(shown, viewers, onlyNews);
        if (shown instanceof Player player && player.hasSummon()) {
            tell(player.getSummon(), whoSee(player.getSummon(), viewers), onlyNews);
        }
    }

    /** One frame for all who get the same answer: thousands of viewers are a handful of friends, enemies and strangers. */
    private static void tell(Playable shown, Collection<Player> viewers, boolean onlyNews) {
        // A summon on its way out of the world has no owner any more.
        if (shown.controller() == null) {
            return;
        }
        final Map<Answer, List<Player>> told = new LinkedHashMap<>();
        for (Player viewer : viewers) {
            final Answer answer = Answer.of(shown, viewer);
            if (answer.isNewTo(viewer, shown) || !onlyNews) {
                told.computeIfAbsent(answer, _ -> new ArrayList<>()).add(viewer);
            }
        }
        told.forEach((answer, to) -> Replication.tell(to, shownAs(shown, answer)));
    }

    private static RelationShown shownAs(Playable shown, Answer answer) {
        return RelationShown.builder()
                .handle(shown.getObjectId())
                .relations(answer.relations())
                .attackable(answer.attackable())
                .karma(Relations.karmaOf(shown))
                .pvpFlag(Relations.flagOf(shown))
                .build();
    }
}
