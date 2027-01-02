/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reflection;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.NpcHooks;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.TimerScope;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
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

    /** The NPCs of these kinds that stand in it now, in the order they came. */
    public List<Npc> findAll(WorldObject inside, int... npcIds) {
        return worldOf(inside).getNpcs(npcIds).stream().filter(Npc::isSpawned).toList();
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

    /** Spawns the NPCs the template keeps under this name, anew at each call. */
    public List<Npc> spawnGroup(WorldObject inside, String group) {
        return spawnGroup(inside.getInstanceId(), group);
    }

    /** For a timer that may run while nobody is inside. */
    public List<Npc> spawnGroup(int reflection, String group) {
        return worldOf(reflection).spawnGroup(group);
    }

    /**
     * As {@link #spawnGroup(int, String)}, one by one in the order of the template: a group of more than about twenty takes too long for
     * one pass of the world. Nobody comes any more once the run is over or {@link #clear} was asked. What needs the whole group is a
     * piece behind it, with {@link TimerScope#inTurn(Runnable)} of {@link #timers}: also the count of a kill, or the last who has come so
     * far would be taken for the last of the group.
     *
     * @param each gets each of them as soon as it stands
     */
    public void spawnGroupInTurn(int reflection, String group, Consumer<Npc> each) {
        final InstanceManager reflections = InstanceManager.getInstance();
        reflections.getInstance(reflection).spawnGroupInTurn(group, reflections.timersOf(reflection), each);
    }

    /** Every NPC goes, and none of them comes back. */
    public void clear(int reflection) {
        InstanceManager.getInstance().getInstance(reflection).removeNpcs();
    }

    public void neverBringBack(WorldObject inside, int... npcIds) {
        worldOf(inside).getNpcs(npcIds).forEach(npc -> npc.getSpawn().stopRespawn());
    }

    /** They end with the reflection, whoever comes and goes in it. */
    public TimerScope timers(WorldObject inside) {
        return worldOf(inside).timers();
    }

    /** How far the old script of the dungeon says this run is, 0 until it says so. */
    // TODO: delete when IceQueensCastleBattle is written for the script API (#384).
    public int status(WorldObject inside) {
        return worldOf(inside).getStatus();
    }

    private static InstanceWorld worldOf(WorldObject inside) {
        return worldOf(inside.getInstanceId());
    }

    private static InstanceWorld worldOf(int reflection) {
        return InstanceManager.getInstance().getWorld(reflection);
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

    /** Looks like the wall until a skill finds it; only a door with {@code stealth="true"} in its data can be found. */
    public void hideDoor(WorldObject inside, int doorId) {
        final Door door = doorOf(inside, doorId);
        door.setMeshIndex(2);
        door.broadcastStatusUpdate();
    }

    /** Players and their summons may strike these doors of this reflection. */
    public void makeBreakable(WorldObject inside, int... doorIds) {
        for (int doorId : doorIds) {
            doorOf(inside, doorId).setIsAttackableDoor(true);
        }
    }

    private Door doorOf(WorldObject inside, int doorId) {
        final Door door = reflectionOf(inside).getDoor(doorId);
        if (door == null) {
            throw new IllegalStateException("No door " + doorId + " in a reflection of the template " + templateId);
        }
        return door;
    }

    /** Whether there is one to go back into, not whether the player has had a run before. */
    public boolean hasRun(Player player) {
        return ReflectionEntry.hasRun(player, templateId);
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
     * One new reflection for the whole group: all belong to it at once, the leader is in it on return, the others follow in
     * turns. A leader who has a run here goes back into it alone. Nobody enters if a member is in another occupied one,
     * locked for this template or refused by a rule; a game master is checked for the first of these only.
     *
     * @param group the leader is one of it
     * @param mayBegin as with {@link #enter(Player, Location, Predicate)}, asked of the leader before the rules
     */
    public EntryOutcome enterTogether(
            Player leader, List<Player> group, Location place, Predicate<Player> mayBegin, EntryRule... rules) {
        return enterTogether(leader, group, _ -> place, mayBegin, rules);
    }

    /**
     * As {@link #enterTogether(Player, List, Location, Predicate, EntryRule...)}.
     *
     * @param place asked once for each who enters, of the state of the reflection they go into, a fresh one for a new group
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
                run -> {
                    final R state = states.of(InstanceManager.getInstance().lifeOf(run.getInstanceId()));
                    return () -> place.apply(state);
                },
                mayBegin,
                rules);
    }

    /**
     * Locks its members out of the template until the reset, {@code delay} from now. It does so even if the reflection has
     * closed by then, or an early close would dodge the lock.
     */
    public void lockAfter(WorldObject inside, Duration delay) {
        final InstanceWorld run = worldOf(inside);
        WorldPartition.loop().schedule(() -> Reentries.lockAll(run), delay.toMillis(), TimeUnit.MILLISECONDS);
    }

    /** Where those come out who are put out of it, instead of the exit of the template. */
    public void setExit(WorldObject inside, Location place) {
        reflectionOf(inside).setExitLoc(place);
    }

    /** To where the end of the reflection puts everybody, its exit or a town. The player stays a member, see {@link #release}. */
    public void eject(Player player) {
        reflectionOf(player).eject(player);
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

    /** How long ago it was made. */
    public Duration age(WorldObject inside) {
        return Duration.ofMillis(ClockBridge.gameMillis() - reflectionOf(inside).getInstanceStartTime());
    }

    /** How long it still lasts: until the end of the template, or the one {@link #endIn} has set. */
    public Duration timeLeft(WorldObject inside) {
        return Duration.ofMillis(reflectionOf(inside).getInstanceEndTime() - ClockBridge.gameMillis());
    }

    /** The players inside are told how long they may stay; whoever is left then is put out. */
    public void endIn(WorldObject inside, Duration rest) {
        reflectionOf(inside).setDuration(Math.toIntExact(rest.toMillis()));
    }

    /** It closes with the last player who leaves, not after the empty time of the template, and loot on the ground is lost. */
    public void closeOnceEmpty(WorldObject inside) {
        reflectionOf(inside).setEmptyDestroyTime(0);
    }

    /** Not in one that is closing: its run is over, though it stays until the last has left it. */
    public boolean isInside(WorldObject object) {
        final Instance reflection = reflectionOf(object);
        return (reflection != null) && (reflection.getTemplateId() == templateId) && (worldOf(object) != null);
    }

    private static Instance reflectionOf(WorldObject object) {
        return InstanceManager.getInstance().getInstance(object.getInstanceId());
    }
}
