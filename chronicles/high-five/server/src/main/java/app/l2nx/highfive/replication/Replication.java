/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication;

import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.system.StateReplication;
import app.l2nx.highfive.replication.view.CrowdViewEvent;

/** Bridge of legacy code to the replication phase of the running world. World loop only. */
public final class Replication {
    private static final ComponentKey<WaitingMovement> WAITING_MOVEMENT = ComponentKey.of(WaitingMovement.class);

    // Not volatile: written in the startup pass of the world loop and read only on that loop.
    private static StateReplication replication;

    private Replication() {}

    public static void bind(StateReplication installed) {
        replication = installed;
    }

    // Public for the world loop fixture, which lives in another package.
    public static StateReplication swap(StateReplication next) {
        final StateReplication previous = replication;
        replication = next;
        return previous;
    }

    /** Sends nothing by itself: the latest value goes out in the replication phase, at most once per interval. */
    public static void markChanged(Creature creature, StateChange change) {
        current().mark(creature, change);
    }

    /** Sends a waiting status at once, ahead of an event that shows wrong without it: a death, a revival. */
    public static void sendStatus(Creature creature) {
        current().sendStatus(creature);
    }

    /** Sends what waits of the inventory at once. */
    public static void sendInventory(Player player) {
        current().sendNow(player, StateChange.INVENTORY);
    }

    /**
     * Sends a waiting movement at once. Whatever else the viewers see of a player goes after it: a stop that comes
     * behind a hit or a cast would end the animation.
     */
    public static void sendMovement(Creature creature) {
        WorldPartition.assertOwner();
        if (WAITING_MOVEMENT.get(creature) != null) {
            current().sendNow(creature, StateChange.MOVEMENT);
        }
    }

    /** Sends the event to everybody whose client has the creature; a player has itself. */
    public static <E extends ViewEvent & CrowdEvent> void emit(Creature creature, E event) {
        WorldPartition.assertOwner();
        sendMovement(creature);
        Audience.emit(event, send -> {
            if (creature instanceof Player player) {
                send.accept(player.getPort());
            }
            creature.forEachViewerPort(send);
        });
    }

    /** {@link #emit} without the player itself. */
    public static <E extends ViewEvent & CrowdEvent> void emitToViewers(Creature creature, E event) {
        WorldPartition.assertOwner();
        sendMovement(creature);
        Audience.emit(event, creature::forEachViewerPort);
    }

    /**
     * For an event that says where the creature walks or stands. A client may order its player about forty times a
     * second: it gets every event itself, the viewers the last one when their interval is over.
     */
    public static void emitMovement(Creature creature, CrowdViewEvent event) {
        WorldPartition.assertOwner();
        if (creature instanceof Player player) {
            player.getPort().emit(event);
            waitForViewers(player, new WaitingMovement(event, null));
        } else {
            emit(creature, event);
        }
    }

    /** For an event that names a place only: who walks is seen on its way, which starts from the place it has by then. */
    public static void emitPlace(Player player, CrowdViewEvent event) {
        WorldPartition.assertOwner();
        player.getPort().emit(event);
        final WaitingMovement waiting = WAITING_MOVEMENT.get(player);
        final CrowdViewEvent way = waiting == null ? null : waiting.way();
        if ((way == null) || !player.isMoving()) {
            waitForViewers(player, new WaitingMovement(way, event));
        }
    }

    private static void waitForViewers(Player player, WaitingMovement movement) {
        WAITING_MOVEMENT.attach(player, movement);
        markChanged(player, StateChange.MOVEMENT);
    }

    /** For the sender of {@link StateChange#MOVEMENT}. */
    public static void emitWaitingMovement(Creature creature) {
        WorldPartition.assertOwner();
        final WaitingMovement movement = WAITING_MOVEMENT.get(creature);
        WAITING_MOVEMENT.detach(creature);
        if (movement.way() != null) {
            emitToViewers(creature, movement.way());
        }
        if (movement.place() != null) {
            emitToViewers(creature, movement.place());
        }
    }

    private static StateReplication current() {
        final StateReplication bound = replication;
        if (bound == null) {
            throw new IllegalStateException("The replication phase is not installed on a running world");
        }
        return bound;
    }
}
