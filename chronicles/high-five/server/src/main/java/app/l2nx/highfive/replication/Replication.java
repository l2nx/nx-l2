/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication;

import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.Crowd;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.system.StateReplication;
import java.util.function.Consumer;

/** Bridge of legacy code to the replication phase of the running world. World loop only. */
public final class Replication {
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

    /** Sends the event to everybody whose client has the creature; a player has itself. */
    public static <E extends ViewEvent & CrowdEvent> void emit(Creature creature, E event) {
        WorldPartition.assertOwner();
        Audience.emit(event, send -> {
            if (creature instanceof Player player) {
                send.accept(player.getPort());
            }
            toViewers(creature, event.crowdKind(), send);
        });
    }

    /** {@link #emit} without the player itself. */
    public static <E extends ViewEvent & CrowdEvent> void emitToViewers(Creature creature, E event) {
        WorldPartition.assertOwner();
        Audience.emit(event, send -> toViewers(creature, event.crowdKind(), send));
    }

    /** The one place where the rule of a kind is applied: in a crowd some of it goes only to those who see the player whole. */
    public static void toViewers(Creature creature, CrowdEvent.Kind kind, Consumer<ClientPort> send) {
        WorldPartition.assertOwner();
        final Crowd crowd = creature.crowd();
        if (crowd == null || kind.farViewers() == FarViewers.AT_ONCE) {
            creature.forEachViewerPort(send);
            return;
        }
        if (kind.farViewers() == FarViewers.LATER) {
            crowd.appearanceSentToWhole();
        }
        crowd.forEachWholePort(send);
    }

    private static StateReplication current() {
        final StateReplication bound = replication;
        if (bound == null) {
            throw new IllegalStateException("The replication phase is not installed on a running world");
        }
        return bound;
    }
}
