/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reflection;

import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import java.time.Duration;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/** @param <R> what the script keeps for one reflection */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class ReflectionScope<R> {
    private final int templateId;
    private final ScriptState<R> states;

    /** The script hears of these NPCs only inside. */
    public NpcHooks npc(ScriptRegistration on, int... npcIds) {
        return on.npcWhen(this::isInside, npcIds);
    }

    /** The state of the reflection the object is in. */
    public R of(WorldObject inside) {
        return states.of(lifeOf(inside));
    }

    private Life lifeOf(WorldObject inside) {
        if (!isInside(inside)) {
            throw new IllegalStateException(inside + " is in no reflection of the template " + templateId);
        }
        return InstanceManager.getInstance().lifeOf(inside.getInstanceId());
    }

    /** @return {@code null} when the reflection has no such NPC any more */
    public Npc find(WorldObject inside, int npcId) {
        return reflectionOf(inside).getNpc(npcId);
    }

    /**
     * Those who were let in and have not left for good, in the order of their entry: who is outside for now is one of them, who is
     * offline is not.
     */
    public List<Player> members(WorldObject inside) {
        return worldOf(inside).getAllowed();
    }

    /** Those who stand in it now, whoever has let them in. */
    public List<Player> playersInside(WorldObject inside) {
        return worldOf(inside).getPlayersInside();
    }

    public int countAlive(WorldObject inside, int... npcIds) {
        return worldOf(inside).getAliveNpcs(npcIds).size();
    }

    /** The NPCs the template keeps under this name. */
    public List<Npc> spawnGroup(WorldObject inside, String group) {
        return spawnGroup(inside.getInstanceId(), group);
    }

    /** For a timer that may run while nobody is inside. */
    public List<Npc> spawnGroup(int reflection, String group) {
        return InstanceManager.getInstance().getWorld(reflection).spawnGroup(group);
    }

    /** They end with the reflection, whoever comes and goes in it. */
    public TimerScope timers(WorldObject inside) {
        return worldOf(inside).timers();
    }

    /** What the script of the dungeon has written down of this run. */
    // TODO: delete with the last of the old scripts it is for, HallOfSufferingAttack and HallOfSufferingDefence (#384).
    public int parameter(WorldObject inside, String name, int otherwise) {
        return worldOf(inside).getParameters().getInt(name, otherwise);
    }

    private static InstanceWorld worldOf(WorldObject inside) {
        return InstanceManager.getInstance().getWorld(inside.getInstanceId());
    }

    public void openDoor(WorldObject inside, int doorId) {
        final Door door = doorOf(inside, doorId);
        if (!door.isOpen()) {
            Doors.open(door);
        }
    }

    public void closeDoor(WorldObject inside, int doorId) {
        final Door door = doorOf(inside, doorId);
        if (door.isOpen()) {
            Doors.close(door);
        }
    }

    private Door doorOf(WorldObject inside, int doorId) {
        final Door door = reflectionOf(inside).getDoor(doorId);
        if (door == null) {
            throw new IllegalStateException("No door " + doorId + " in a reflection of the template " + templateId);
        }
        return door;
    }

    /** Into the reflection the player already belongs to, or into a new one. */
    public void enter(Player player, Location place) {
        enter(player, place, _ -> true);
    }

    /** @param mayBegin asked before a new one is made, not of who comes back; it tells the player what is missing */
    public void enter(Player player, Location place, Predicate<Player> mayBegin) {
        ReflectionEntry.enter(player, templateId, mayBegin, (entering, world, first) -> {
            if (first) {
                world.addAllowed(entering);
            }
            entering.teleToLocation(place, world.getInstanceId(), 0);
        });
    }

    /**
     * One new reflection for the whole group: all of them belong to it at once, the leader is in it when this returns, and the others
     * follow in turns. A leader who belongs to one already goes back into it alone.
     *
     * <p>Nobody may belong to another one where somebody still is, or be kept from this template until its reset; the first member whom that or
     * one of the rules keeps out is named to the whole group. A game master is asked only about the other one.
     *
     * @param group the leader is one of it
     * @param mayBegin as with {@link #enter(Player, Location, Predicate)}, asked of the leader before the rules
     */
    public EntryOutcome enterTogether(
            Player leader, List<Player> group, Location place, Predicate<Player> mayBegin, EntryRule... rules) {
        return enterTogether(leader, group, _ -> place, mayBegin, rules);
    }

    /**
     * As {@link #enterTogether(Player, List, Location, Predicate, EntryRule...)}, for a dungeon that lets those who come back in where the
     * others are by now.
     *
     * @param place asked of the state of the reflection they go into, a fresh one for a new group
     */
    public EntryOutcome enterTogether(
            Player leader,
            List<Player> group,
            Function<R, Location> place,
            Predicate<Player> mayBegin,
            EntryRule... rules) {
        return ReflectionEntry.enterTogether(
                leader,
                group,
                templateId,
                run -> place.apply(states.of(InstanceManager.getInstance().lifeOf(run.getInstanceId()))),
                mayBegin,
                rules);
    }

    /** Where those come out who are put out of it, instead of the exit of the template. */
    public void setExit(WorldObject inside, Location place) {
        reflectionOf(inside).setExitLoc(place);
    }

    /** For good: the player may enter a new one. */
    public void leave(Player player, Location place) {
        if (isInside(player)) {
            release(player, player);
        }
        player.teleToLocation(place, 0, 0);
    }

    /** No member of this reflection any more, wherever the player is: it stays there and may enter a new one. */
    public void release(WorldObject inside, Player player) {
        worldOf(inside).removeAllowed(player);
    }

    /** The players inside are told how long they may stay; whoever is left then is put out. */
    public void endIn(WorldObject inside, Duration rest) {
        reflectionOf(inside).setDuration(Math.toIntExact(rest.toMillis()));
    }

    public boolean isInside(WorldObject object) {
        final Instance reflection = reflectionOf(object);
        return (reflection != null) && (reflection.getTemplateId() == templateId);
    }

    private static Instance reflectionOf(WorldObject object) {
        return InstanceManager.getInstance().getInstance(object.getInstanceId());
    }
}
