/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.scripts.instances.CrystalCaverns;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.NpcSpoke;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Pack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ZoneVisit;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.Builder;

// TODO: add the traps before Darnel and behind the room of Lahm when retail data is available
public final class EmeraldSquare implements Script {
    private static final int GATEKEEPER_LOHAN = 22275;
    private static final int GATEKEEPER_PROVO = 22277;
    private static final int TOURMALINE = 22292;
    private static final int DOLPH = 22299;
    private static final int TEROD = 22301;
    private static final int LAHM = 32359;
    private static final int DARNEL = 25531;
    private static final int DOOR_OPENING_TRAP = 18378;

    private static final int[] MONSTERS = {
        22280, 22281, 22283, 22287, 22288, 22289, 22293, 22294, 22295, 22296, 22297, 22298, 22302, 22303, 22304
    };

    private static final int SECRET_KEY = 9694;
    private static final int BLUE_CRYSTAL = 9695;
    private static final int BLUE_CORAL_KEY = 9698;

    private static final List<Guard> GUARDS = List.of(
            new Guard(TOURMALINE, new Location(148202, 144791, -12235)),
            new Guard(TEROD, new Location(147777, 146780, -12281)),
            new Guard(TOURMALINE, new Location(143694, 142659, -11882)),
            new Guard(DOLPH, new Location(142054, 143288, -11825)));

    private static final String SQUARE = "square";
    private static final String ROOM_BEHIND_THE_TRAP = "secretRoom1";
    private static final int DOOR_BEHIND_THE_TRAP = 24220001;
    private static final Map<Integer, LockedRoom> LOCKED_ROOMS = Map.of(
            20105, new LockedRoom(24220002, "secretRoom2"),
            20106, new LockedRoom(24220003, "secretRoom3"),
            20107, new LockedRoom(24220004, "secretRoom4"));
    private static final int SECRET_ROOMS = LOCKED_ROOMS.size() + 1;
    private static final List<Integer> DOORS_OF_DARNEL = List.of(24220005, 24220006);

    private static final Location PLACE_OF_THE_TRAP = new Location(143680, 142608, -11886);
    private static final Location PLACE_OF_LAHM = new Location(142110, 139896, -11888, 8033);
    private static final Location PLACE_OF_DARNEL = new Location(152759, 145949, -12588, 21592);
    private static final Location PLACE_OF_THE_GUIDE = new Location(152761, 145950, -12588);

    private final Caverns caverns;
    private final Spawns spawns;
    private final Items items;
    private final Drops drops;
    private final ReflectionScope<Run> dungeon;

    @Builder(toBuilder = true)
    private record Guard(int npcId, Location place) {}

    @Builder(toBuilder = true)
    private record LockedRoom(int door, String monsters) {}

    private static final class Run {
        private final Pack square = new Pack();
        private int guardsCalled;
        private final Map<String, Pack> rooms = new HashMap<>();
        private int roomsCleared;
        private boolean doKeysFit;
        private final Map<Integer, Integer> doorOpeners = new HashMap<>();
    }

    EmeraldSquare(Reflections reflections, Caverns caverns, Spawns spawns, Items items, Drops drops) {
        dungeon = reflections.of(CrystalCaverns.TEMPLATE_ID, Run.class, Run::new);
        this.caverns = caverns;
        this.spawns = spawns;
        this.items = items;
        this.drops = drops;
    }

    @Override
    public void register(ScriptRegistration on) {
        dungeon.npc(on, GATEKEEPER_LOHAN).kill(this::begin);
        dungeon.npc(on, MONSTERS).kill(kill -> monsterFell(kill.npc()));
        dungeon.npc(on, TOURMALINE, TEROD, DOLPH).kill(kill -> callTheNextGuard(kill.npc()));
        dungeon.npc(on, DOOR_OPENING_TRAP).disarmed(this::openTheFirstRoom);
        on.zone(LOCKED_ROOMS.keySet().stream().mapToInt(Integer::intValue).toArray())
                .enter(this::openTheDoor)
                .exit(this::closeTheDoor);
        dungeon.npc(on, DARNEL).kill(kill -> caverns.slain(dungeon, kill, BLUE_CRYSTAL, PLACE_OF_THE_GUIDE));
    }

    private void begin(Kill kill) {
        final Npc lohan = kill.npc();
        drops.drop(lohan, kill.player(), BLUE_CORAL_KEY, 1);
        dungeon.of(lohan).square.add(dungeon.spawnGroup(lohan, SQUARE));
        final Npc provo = dungeon.find(lohan, GATEKEEPER_PROVO);
        if (provo != null) {
            spawns.despawn(provo);
        }
    }

    private void monsterFell(Npc monster) {
        final Run run = dungeon.of(monster);
        if (run.square.fell(monster)) {
            callTheNextGuard(monster);
        } else if (run.rooms.values().stream().anyMatch(room -> room.fell(monster))) {
            run.roomsCleared++;
            if (run.roomsCleared == SECRET_ROOMS) {
                bringDarnel(monster);
            }
        }
    }

    private void callTheNextGuard(Npc fallen) {
        final Run run = dungeon.of(fallen);
        if (run.guardsCalled == GUARDS.size()) {
            hideTheRooms(fallen);
            return;
        }

        final Guard guard = GUARDS.get(run.guardsCalled);
        run.guardsCalled++;
        spawns.spawn(guard.npcId(), guard.place(), fallen.getInstanceId());
    }

    private void hideTheRooms(Npc dolph) {
        dungeon.of(dolph).doKeysFit = true;
        final Npc trap = spawns.layTrap(DOOR_OPENING_TRAP, PLACE_OF_THE_TRAP, dolph.getInstanceId());
        // Nobody sees the trap itself, so it has no viewers of its own.
        Replication.tell(
                dungeon.playersInside(trap),
                NpcSpoke.builder()
                        .npcHandle(trap.getObjectId())
                        .npcDisplayId(trap.getTemplate().getDisplayId())
                        .type(ChatType.NPC_SHOUT)
                        .line(NpcLine.localized(
                                NpcStringId
                                        .YOU_HAVE_FINALLY_COME_HERE_BUT_YOU_WILL_NOT_BE_ABLE_TO_FIND_THE_SECRET_ROOM))
                        .build());
    }

    private void openTheFirstRoom(Npc trap) {
        dungeon.openDoor(trap, DOOR_BEHIND_THE_TRAP);
        fill(ROOM_BEHIND_THE_TRAP, trap);
        spawns.spawn(LAHM, PLACE_OF_LAHM, trap.getInstanceId());
    }

    private void fill(String room, WorldObject inside) {
        final Pack monsters = new Pack();
        monsters.add(dungeon.spawnGroup(inside, room));
        dungeon.of(inside).rooms.put(room, monsters);
    }

    private void openTheDoor(ZoneVisit visit) {
        if (!(visit.creature() instanceof Player player) || !dungeon.isInside(player)) {
            return;
        }

        final Run run = dungeon.of(player);
        final LockedRoom room = LOCKED_ROOMS.get(visit.zoneId());
        if (!run.doKeysFit || run.doorOpeners.containsKey(room.door()) || !items.take(player, SECRET_KEY, 1)) {
            return;
        }

        if (!run.rooms.containsKey(room.monsters())) {
            fill(room.monsters(), player);
        }
        dungeon.openDoor(player, room.door());
        run.doorOpeners.put(room.door(), player.getObjectId());
    }

    private void closeTheDoor(ZoneVisit visit) {
        if (!(visit.creature() instanceof Player player) || !dungeon.isInside(player)) {
            return;
        }

        final Run run = dungeon.of(player);
        final int door = LOCKED_ROOMS.get(visit.zoneId()).door();
        if (run.doKeysFit && run.doorOpeners.remove(door, player.getObjectId())) {
            dungeon.closeDoor(player, door);
        }
    }

    private void bringDarnel(Npc last) {
        dungeon.of(last).doKeysFit = false;
        spawns.spawn(DARNEL, PLACE_OF_DARNEL, last.getInstanceId());
        DOORS_OF_DARNEL.forEach(door -> dungeon.openDoor(last, door));
    }
}
