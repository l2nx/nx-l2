/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.view.RelationShown;
import app.l2nx.highfive.world.combat.Hostility;
import app.l2nx.highfive.world.combat.Relations;

/** Tells a client what the players and summons it sees are to its own player. */
public final class RelationUpdates {
    private RelationUpdates() {}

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

    /** The owner never attacks it by a click. */
    public static void tell(Summon shown, Player viewer) {
        WorldPartition.assertOwner();
        final Player owner = shown.getOwner();
        viewer.tell(RelationShown.builder()
                .handle(shown.getObjectId())
                .relations(Relations.of(owner, viewer))
                .attackable(viewer != owner && Hostility.attacksOnClick(viewer, shown))
                .karma(shown.getKarma())
                .pvpFlag(shown.getPvpFlag())
                .build());
    }

    private static void tell(Player shown, Player viewer, Relations relations, boolean attackable) {
        final RelationShown event = RelationShown.builder()
                .handle(shown.getObjectId())
                .relations(relations)
                .attackable(attackable)
                .karma(shown.getKarma())
                .pvpFlag(shown.getPvpFlag())
                .build();
        viewer.tell(event);
        if (shown.hasSummon()) {
            viewer.tell(
                    event.toBuilder().handle(shown.getSummon().getObjectId()).build());
        }
    }
}
