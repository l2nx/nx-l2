/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reflection;

import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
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
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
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

    /** Those who are in the reflection now, not who has left it and may come back. */
    public List<Player> players(WorldObject inside) {
        final IntList handles = new IntArrayList();
        reflectionOf(inside).collectPlayers(handles);
        return handles.intStream()
                .mapToObj(World::getPlayer)
                .filter(Objects::nonNull)
                .toList();
    }

    /**
     * Those who were let in and have not left for good, in the order of their entry: who is outside for now is one of them, who is
     * offline is not.
     */
    public List<Player> members(WorldObject inside) {
        return InstanceManager.getInstance().getWorld(inside.getInstanceId()).getAllowed();
    }

    public void openDoor(WorldObject inside, int doorId) {
        final Door door = reflectionOf(inside).getDoor(doorId);
        if (door == null) {
            throw new IllegalStateException("No door " + doorId + " in a reflection of the template " + templateId);
        }
        if (!door.isOpen()) {
            Doors.open(door);
        }
    }

    /** Into the reflection the player already belongs to, or into a new one. */
    public void enter(Player player, Location place) {
        ReflectionEntry.enter(player, templateId, _ -> true, (entering, world, first) -> {
            if (first) {
                world.addAllowed(entering);
            }
            entering.teleToLocation(place, world.getInstanceId(), 0);
        });
    }

    /** For good: the player may enter a new one. */
    public void leave(Player player, Location place) {
        release(player);
        player.teleToLocation(place, 0, 0);
    }

    /** No member any more, wherever the player is: it stays there and may enter a new one. */
    public void release(Player player) {
        final InstanceWorld world = InstanceManager.getInstance().getPlayerWorld(player);
        if (world != null) {
            world.removeAllowed(player);
        }
    }

    /** The players inside are told how long they may stay; whoever is left then is put out. */
    public void endIn(WorldObject inside, Duration rest) {
        reflectionOf(inside).setDuration(Math.toIntExact(rest.toMillis()));
    }

    private boolean isInside(WorldObject object) {
        final Instance reflection = object.getInstanceId() > 0 ? reflectionOf(object) : null;
        return (reflection != null) && (reflection.getTemplateId() == templateId);
    }

    private static Instance reflectionOf(WorldObject object) {
        return InstanceManager.getInstance().getInstance(object.getInstanceId());
    }
}
