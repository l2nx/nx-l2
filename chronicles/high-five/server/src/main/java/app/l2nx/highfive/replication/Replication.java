/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication;

import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.Crowd;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.system.StateReplication;
import it.unimi.dsi.fastutil.objects.ReferenceArraySet;
import java.util.Collection;
import java.util.Set;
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

    /** The rule of {@link #toViewers} for one viewer, where not all of them are asked. */
    public static boolean reaches(Creature creature, CrowdEvent.Kind kind, Player viewer) {
        WorldPartition.assertOwner();
        final Crowd crowd = creature.crowd();
        return crowd == null || kind.farViewers() == FarViewers.AT_ONCE || !crowd.isFar(viewer);
    }

    /** A viewer begins to see the player whole at once: it has selected it, or is under its attack. */
    public static void showWhole(Player shown, Player viewer) {
        WorldPartition.assertOwner();
        showOneWhole(shown, viewer);
        if (shown.hasSummon()) {
            showOneWhole(shown.getSummon(), viewer);
        }
    }

    private static void showOneWhole(Creature shown, Player viewer) {
        final Crowd crowd = shown.crowd();
        if (crowd != null && crowd.showWholeTo(viewer)) {
            shown.sendInfo(viewer);
        }
    }

    /** Before the hit or the cast is sent, so that whoever it is aimed at gets it. */
    public static void attacked(Creature attacker, WorldObject target) {
        WorldPartition.assertOwner();
        final Player shown = attacker.controller();
        final Player victim = target == null ? null : target.controller();
        if (shown == null || victim == null || shown.crowd() == null) {
            return;
        }
        shown.crowd().attacked(victim, WorldPartition.loop().gameNow());
        showWhole(shown, victim);
    }

    /** For a cast at far viewers that is no attack: they get this one, and not the next. */
    public static void toFarTargets(Creature caster, Collection<WorldObject> targets, Consumer<Player> send) {
        WorldPartition.assertOwner();
        final Crowd crowd = caster.crowd();
        if (crowd == null) {
            return;
        }
        // A target and its summon are one client.
        final Set<Player> far = new ReferenceArraySet<>();
        for (WorldObject target : targets) {
            final Player viewer = target.controller();
            if (viewer != null && crowd.isFar(viewer)) {
                far.add(viewer);
            }
        }
        // A recharge of shots in the middle of the cast aims at nobody.
        if (!far.isEmpty()) {
            crowd.aimedAt(far);
            far.forEach(send);
        }
    }

    /** The end of a cast, for the far targets that have seen it begin. */
    public static void toLastFarTargets(Creature caster, Consumer<Player> send) {
        WorldPartition.assertOwner();
        final Crowd crowd = caster.crowd();
        if (crowd != null) {
            crowd.aimedAt().forEach(viewer -> {
                if (crowd.isFar(viewer)) {
                    send.accept(viewer);
                }
            });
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
