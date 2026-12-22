/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.GameClientGroup;
import app.l2nx.highfive.network.GameClientGroup.Lane;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import java.util.BitSet;
import java.util.List;

/**
 * The objects spawned on one player's client. Every object keeps the reverse side, its viewers, and both change only
 * here. Compared by identity, since an object's id can change; linked, so the order does not depend on it.
 */
@SingleWriter
public final class ClientView {
    // Small and given out again, so that a set of viewers can be a row of bits.
    private static final BitSet TAKEN_NUMBERS = new BitSet();
    private static final int NO_NUMBER = -1;

    private final Player viewer;
    private final ReferenceLinkedOpenHashSet<WorldObject> objects = new ReferenceLinkedOpenHashSet<>();
    // Of the one client a player has in its life: it loses that client before its view is emptied.
    private Lane lane;
    // Only while the client has something in view.
    private int number = NO_NUMBER;

    public ClientView(Player viewer) {
        this.viewer = viewer;
    }

    public boolean contains(WorldObject object) {
        WorldPartition.assertOwner();
        return objects.contains(object);
    }

    /** Returns true only when this call put the object on the client; a player without a client sees nothing. */
    boolean show(WorldObject object) {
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
            lane = GameClientGroup.laneOf(viewer.getPort());
        }
        if (number == NO_NUMBER) {
            number = TAKEN_NUMBERS.nextClearBit(0);
            TAKEN_NUMBERS.set(number);
        }
        object.addViewer(viewer, lane);
        send(object);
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

    public void resend() {
        WorldPartition.assertOwner();
        try (ScratchBuffers.Snapshot<WorldObject> shown = ScratchBuffers.snapshot(objects)) {
            for (int i = 0; i < shown.size(); i++) {
                final WorldObject object = shown.get(i);
                if (objects.contains(object)) {
                    send(object);
                }
            }
        }
    }

    private void send(WorldObject object) {
        object.sendInfo(viewer);
        if (object.isCreature()) {
            object.asCreature().getStats().shownMeanwhile();
            final CreatureAI ai = object.asCreature().getAI();
            if (ai != null) {
                ai.describeStateToPlayer(viewer);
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
        if (object instanceof Player player) {
            player.removeKnownRelation(viewer.getObjectId());
        }
        return true;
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
        try (ScratchBuffers.Snapshot<WorldObject> shown = ScratchBuffers.snapshot(objects)) {
            for (int i = 0; i < shown.size(); i++) {
                hide(shown.get(i));
            }
        }
        if (objects.isEmpty() && number != NO_NUMBER) {
            TAKEN_NUMBERS.clear(number);
            number = NO_NUMBER;
        }
    }
}
