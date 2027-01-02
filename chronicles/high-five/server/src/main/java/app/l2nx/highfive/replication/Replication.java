/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication;

import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.Crowd;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.system.StateReplication;
import app.l2nx.highfive.replication.system.ViewFilling;
import app.l2nx.highfive.replication.view.CrowdViewEvent;
import app.l2nx.highfive.world.combat.Hostility;
import it.unimi.dsi.fastutil.objects.ReferenceArraySet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

/** Bridge of legacy code to the replication phase of the running world. World loop only. */
public final class Replication {
    private static final ComponentKey<WaitingMovement> WAITING_MOVEMENT = ComponentKey.of(WaitingMovement.class);
    private static final ComponentKey<WaitingTarget> WAITING_TARGET = ComponentKey.of(WaitingTarget.class);

    // Not volatile: written in the startup pass of the world loop and read only on that loop.
    private static StateReplication replication;
    private static ViewFilling filling;

    private Replication() {}

    public static void bind(StateReplication installed, ViewFilling views) {
        replication = installed;
        filling = views;
    }

    // Public for the world loop fixture, which lives in another package.
    public static StateReplication swap(StateReplication next) {
        final StateReplication previous = replication;
        replication = next;
        return previous;
    }

    /** The client is shown whoever it has not in view yet when its turn comes. */
    public static void fillView(Player viewer) {
        filling.add(viewer);
    }

    // Public for the world loop fixture, as swap.
    public static ViewFilling swapFilling(ViewFilling next) {
        final ViewFilling previous = filling;
        filling = next;
        return previous;
    }

    /** Sends nothing by itself: the latest value goes out in the replication phase, at most once per interval. */
    public static void markChanged(Damageable creature, StateChange change) {
        current().mark(creature, change);
    }

    /** Drops what waits of a creature that is taken apart: in a busy pass it would be asked for long after. */
    public static void forget(Damageable creature) {
        current().forget(creature);
        // Its mark is gone, so nothing would send it any more, but the next place would go with its way.
        WAITING_MOVEMENT.detach(creature);
        WAITING_TARGET.detach(creature);
    }

    /** The player has selected something else, or nothing: its viewers see what it is when their interval is over. */
    public static void targetChanged(Player player) {
        WAITING_TARGET.attach(player, WaitingTarget.INSTANCE);
        markChanged(player, StateChange.TARGET);
    }

    /** For the sender of {@link StateChange#TARGET}. */
    public static void targetIsSent(Player player) {
        WAITING_TARGET.detach(player);
    }

    /** Sends a waiting status at once, ahead of an event that shows wrong without it: a death, a revival. */
    public static void sendStatus(Damageable creature) {
        current().sendStatus(creature);
    }

    /** Sends the waiting state of the player to itself at once, ahead of a window in which the client shows a part of it. */
    public static void sendOwnState(Player player) {
        current().sendNow(player, StateChange.OWN_STATE);
    }

    /** Sends what waits of the inventory at once. */
    public static void sendInventory(Player player) {
        current().sendNow(player, StateChange.INVENTORY);
    }

    /**
     * Sends a waiting movement and a waiting target at once. Whatever else the viewers see of a player goes after them: a
     * stop that comes behind a hit or a cast would end the animation, and the hit would fall on the target before.
     */
    public static void sendMovement(WorldObject shown) {
        WorldPartition.assertOwner();
        if (!(shown instanceof Playable playable)) {
            return;
        }
        if (WAITING_MOVEMENT.get(playable) != null) {
            current().sendNow(playable, StateChange.MOVEMENT);
        }
        if (WAITING_TARGET.get(playable) != null) {
            current().sendNow(playable, StateChange.TARGET);
        }
    }

    /** Sends the event to everybody whose client has the creature; a player has itself. */
    public static <E extends ViewEvent & CrowdEvent> void emit(WorldObject creature, E event) {
        WorldPartition.assertOwner();
        sendMovement(creature);
        Audience.emit(event, send -> {
            if (creature instanceof Player player) {
                send.accept(player.getPort());
            }
            toViewers(creature, event.crowdKind(), send);
        });
    }

    /** {@link #emit}, and to the targets from any distance: who is aimed at sees it whatever the crowd rule says. */
    public static <E extends ViewEvent & CrowdEvent> void emit(
            WorldObject creature, E event, Collection<? extends WorldObject> targets) {
        WorldPartition.assertOwner();
        sendMovement(creature);
        Audience.emit(event, send -> {
            if (creature instanceof Player player) {
                send.accept(player.getPort());
            }
            toViewers(creature, event.crowdKind(), send);
            if (event.crowdKind().farViewers() == FarViewers.NEVER) {
                toFarTargets(creature, targets, target -> send.accept(target.getPort()));
            }
        });
    }

    /** {@link #emit} without the player itself. */
    public static <E extends ViewEvent & CrowdEvent> void emitToViewers(WorldObject creature, E event) {
        WorldPartition.assertOwner();
        sendMovement(creature);
        Audience.emit(event, send -> toViewers(creature, event.crowdKind(), send));
    }

    /** The one place where the rule of a kind is applied: in a crowd some of it goes only to those who see the player whole. */
    public static void toViewers(WorldObject creature, CrowdEvent.Kind kind, Consumer<ClientPort> send) {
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

    /** Two frames for all of them: a click attacks the creature, or it does not. */
    public static void tellByClick(
            Creature shown, Iterable<Player> viewers, Function<Boolean, ? extends ViewEvent> event) {
        WorldPartition.assertOwner();
        final List<Player> attackers = new ArrayList<>();
        final List<Player> others = new ArrayList<>();
        viewers.forEach(viewer -> (Hostility.attacksOnClick(viewer, shown) ? attackers : others).add(viewer));
        if (!attackers.isEmpty()) {
            tell(attackers, event.apply(true));
        }
        if (!others.isEmpty()) {
            tell(others, event.apply(false));
        }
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
            shown.getStats().shownMeanwhile();
            shown.sendInfo(viewer);
        }
    }

    /** Before the hit or the cast is sent, so that whoever it is aimed at gets it. */
    public static void attacked(Creature attacker, WorldObject target) {
        WorldPartition.assertOwner();
        final Player shown = attacker.controller();
        final Player victim = target == null ? null : target.controller();
        if (shown == null || victim == null) {
            return;
        }
        victim.clientView().showOutOfTurn(attacker);
        victim.clientView().showOutOfTurn(shown);
        if (shown.crowd() == null) {
            return;
        }
        final long now = WorldPartition.loop().gameNow();
        shown.crowd().attacked(victim, now);
        // The victim of a summon may have the summon in view, and its owner not.
        if (attacker != shown && attacker.crowd() != null) {
            attacker.crowd().attacked(victim, now);
        }
        showWhole(shown, victim);
    }

    /** For a cast at far viewers that is no attack: they get this one, and not the next. */
    private static void toFarTargets(
            WorldObject caster, Collection<? extends WorldObject> targets, Consumer<Player> send) {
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
        far.forEach(send);
    }

    /**
     * For an event that says where the creature walks or stands. A client with a key held down orders its player ten
     * to twenty times a second: it gets every event itself, also those of its summon, the viewers the last one when their
     * interval is over. The owner of a summon is one of its viewers and gets that one again, with the place of its moment.
     */
    public static void emitMovement(Creature creature, CrowdViewEvent event) {
        WorldPartition.assertOwner();
        if (creature instanceof Playable playable) {
            if (seesItself(playable)) {
                playable.controller().getPort().emit(event);
            }
            waitForViewers(playable, new WaitingMovement(event, null));
        } else {
            emit(creature, event);
        }
    }

    /** The client of a player has the player always, its summon only while that is in view. */
    private static boolean seesItself(Playable playable) {
        final Player player = playable.controller();
        return (playable == player) || ((player != null) && player.clientView().contains(playable));
    }

    /** For an event that names a place only: who walks is seen on its way, which starts from the place it has by then. */
    public static void emitPlaceToViewers(Player player, CrowdViewEvent event) {
        WorldPartition.assertOwner();
        final WaitingMovement waiting = WAITING_MOVEMENT.get(player);
        final CrowdViewEvent way = waiting == null ? null : waiting.way();
        if ((way == null) || !player.isMoving()) {
            waitForViewers(player, new WaitingMovement(way, event));
        }
    }

    private static void waitForViewers(Playable playable, WaitingMovement movement) {
        WAITING_MOVEMENT.attach(playable, movement);
        markChanged(playable, StateChange.MOVEMENT);
    }

    /** For the sender of {@link StateChange#MOVEMENT}. */
    public static void emitWaitingMovement(Creature creature) {
        WorldPartition.assertOwner();
        final WaitingMovement movement = WAITING_MOVEMENT.get(creature);
        WAITING_MOVEMENT.detach(creature);
        if (movement.way() != null) {
            emitWaited(creature, movement.way());
        }
        if (movement.place() != null) {
            emitWaited(creature, movement.place());
        }
    }

    private static void emitWaited(Creature creature, CrowdViewEvent event) {
        Audience.emit(event, send -> toViewers(creature, event.crowdKind(), send));
    }

    private static StateReplication current() {
        final StateReplication bound = replication;
        if (bound == null) {
            throw new IllegalStateException("The replication phase is not installed on a running world");
        }
        return bound;
    }

    /**
     * To viewers of the object, usually those who have just begun to see it. When they are all of them it takes the way of a broadcast, one entry
     * for each event loop: who comes into a crowd is new to everybody.
     *
     * @param viewers of the object, each once
     */
    public static void tell(WorldObject shown, Collection<Player> viewers, ViewEvent event) {
        WorldPartition.assertOwner();
        if (viewers.size() == shown.viewerCount()) {
            Audience.emit(event, shown::forEachViewerPort);
        } else {
            tell(viewers, event);
        }
    }

    /** Shows the event to these players, whether they see each other or not. */
    public static void tell(Iterable<Player> players, ViewEvent event) {
        WorldPartition.assertOwner();
        Audience.emit(event, send -> players.forEach(player -> send.accept(player.getPort())));
    }
}
