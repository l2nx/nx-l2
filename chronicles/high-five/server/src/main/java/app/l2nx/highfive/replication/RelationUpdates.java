/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.view.RelationShown;
import app.l2nx.highfive.replication.view.RelationsShown;
import app.l2nx.highfive.world.combat.Hostility;
import app.l2nx.highfive.world.combat.Relations;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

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
        told.forEach(viewer -> Replication.markChanged(viewer, StateChange.RELATIONS));
        // Not in this pass: the siege is still about to change its zones. Whoever attacks its target by an old answer
        // gets karma for it.
        WorldPartition.loop().execute(() -> told.forEach(RelationUpdates::tellOfItsTarget));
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

    /** With the looks of a player to all its viewers; whoever waits for its turn after {@link #changed} is told then, all at once. */
    public static void tellViewersIfChanged(Player shown) {
        WorldPartition.assertOwner();
        shown.forEachViewer(viewer -> {
            if (viewer.changedState(Receivers.RELATIONS).isEmpty()) {
                tellIfChanged(shown, viewer);
            }
        });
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

    public static void tellViewers(Player shown) {
        WorldPartition.assertOwner();
        shown.forEachViewer(viewer -> tell(shown, viewer));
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
