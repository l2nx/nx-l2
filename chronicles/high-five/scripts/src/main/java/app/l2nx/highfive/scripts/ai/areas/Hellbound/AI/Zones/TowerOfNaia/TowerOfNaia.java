/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Zones.TowerOfNaia;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Pack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * The Tower of Naia. A party breaks the lock at the entrance and is let in. Inside, a machine in each of twelve rooms shuts the party in
 * with its guards for five minutes; the death of the last one opens the way on.
 *
 * @author GKR
 */
@RequiredArgsConstructor
public final class TowerOfNaia implements Script {
    private static final int LOCK = 18491;
    private static final int CONTROLLER = 18492;
    private static final int WARD = 18493;
    private static final int DWARVEN_GHOST = 32370;
    private static final SkillHolder SHOCK = new SkillHolder(5527, 1);
    private static final String BUTTON = "18492-05.htm";
    private static final String SWITCH = "manager.htm";

    private static final Location PLACE_OF_THE_LOCK = new Location(16409, 244438, 11620, -1048);
    private static final Location PLACE_OF_THE_CONTROLLER = new Location(16608, 244420, 11620, 31264);
    private static final Location INSIDE = new Location(-47271, 246098, -9120);
    private static final Location OUTSIDE = new Location(16110, 243841, 11616);

    /** In percent of its health. */
    private static final int FIRST_ALARM = 90;

    private static final int BETWEEN_TWO_ALARMS = 10;
    /** How many come with an alarm. */
    private static final Map<Integer, Integer> WARDS = Map.of(50, 1, 10, 2);

    private static final int LEADER_IS_NEAR = 3000;
    private static final int MEMBER_IS_NEAR = 2000;
    private static final Duration UNTIL_THE_NEXT_LOCK = Duration.ofMinutes(5);
    private static final Duration UNTIL_THE_NEXT_PARTY = Duration.ofMinutes(20);
    private static final Duration A_FIGHT_LASTS = Duration.ofMinutes(5);

    private static final List<Room> ROOMS = List.of(
            Room.builder()
                    .machine(18494)
                    .zone(200020)
                    .entrance(18250001)
                    .exit(18250002)
                    .guards(List.of(
                            new Guard(22393, new Location(-46371, 246400, -9120, 0)),
                            new Guard(22394, new Location(-46435, 245830, -9120, 0)),
                            new Guard(22394, new Location(-46536, 246275, -9120, 0)),
                            new Guard(22393, new Location(-46239, 245996, -9120, 0)),
                            new Guard(22394, new Location(-46229, 246347, -9120, 0)),
                            new Guard(22394, new Location(-46019, 246198, -9120, 0))))
                    .build(),
            Room.builder()
                    .machine(18495)
                    .zone(200021)
                    .entrance(18250003)
                    .exit(18250004)
                    .guards(List.of(
                            new Guard(22439, new Location(-48146, 249597, -9124, -16280)),
                            new Guard(22439, new Location(-48144, 248711, -9124, 16368)),
                            new Guard(22439, new Location(-48704, 249597, -9104, -16380)),
                            new Guard(22439, new Location(-49219, 249596, -9104, -16400)),
                            new Guard(22439, new Location(-49715, 249601, -9104, -16360)),
                            new Guard(22439, new Location(-49714, 248696, -9104, 15932)),
                            new Guard(22439, new Location(-49225, 248710, -9104, 16512)),
                            new Guard(22439, new Location(-48705, 248708, -9104, 16576))))
                    .build(),
            Room.builder()
                    .machine(18496)
                    .zone(200022)
                    .entrance(18250005)
                    .exit(18250006)
                    .guards(List.of(
                            new Guard(22441, new Location(-51176, 246055, -9984, 0)),
                            new Guard(22441, new Location(-51699, 246190, -9984, 0)),
                            new Guard(22442, new Location(-52060, 245956, -9984, 0)),
                            new Guard(22442, new Location(-51565, 246433, -9984, 0))))
                    .build(),
            Room.builder()
                    .machine(18497)
                    .zone(200023)
                    .entrance(18250007)
                    .exit(18250008)
                    .guards(List.of(
                            new Guard(22440, new Location(-49754, 243866, -9968, -16328)),
                            new Guard(22440, new Location(-49754, 242940, -9968, 16336)),
                            new Guard(22440, new Location(-48733, 243858, -9968, -16208)),
                            new Guard(22440, new Location(-48745, 242936, -9968, 16320)),
                            new Guard(22440, new Location(-49264, 242946, -9968, 16312)),
                            new Guard(22440, new Location(-49268, 243869, -9968, -16448)),
                            new Guard(22440, new Location(-48186, 242934, -9968, 16576)),
                            new Guard(22440, new Location(-48185, 243855, -9968, -16448))))
                    .build(),
            Room.builder()
                    .machine(18498)
                    .zone(200024)
                    .entrance(18250009)
                    .exit(18250010)
                    .guards(List.of(
                            new Guard(22411, new Location(-46355, 246375, -9984, 0)),
                            new Guard(22411, new Location(-46167, 246160, -9984, 0)),
                            new Guard(22393, new Location(-45952, 245748, -9984, 0)),
                            new Guard(22394, new Location(-46428, 246254, -9984, 0)),
                            new Guard(22393, new Location(-46490, 245871, -9984, 0)),
                            new Guard(22394, new Location(-45877, 246309, -9984, 0))))
                    .build(),
            Room.builder()
                    .machine(18499)
                    .zone(200025)
                    .entrance(18250011)
                    .exit(18250101)
                    .guards(List.of(
                            new Guard(22395, new Location(-48730, 248067, -9984, 0)),
                            new Guard(22395, new Location(-49112, 248250, -9984, 0))))
                    .build(),
            Room.builder()
                    .machine(18500)
                    .zone(200026)
                    .entrance(18250013)
                    .exit(18250014)
                    .guards(List.of(
                            new Guard(22393, new Location(-51954, 246475, -10848, 0)),
                            new Guard(22394, new Location(-51421, 246512, -10848, 0)),
                            new Guard(22394, new Location(-51404, 245951, -10848, 0)),
                            new Guard(22393, new Location(-51913, 246206, -10848, 0)),
                            new Guard(22394, new Location(-51663, 245979, -10848, 0)),
                            new Guard(22394, new Location(-51969, 245809, -10848, 0)),
                            new Guard(22412, new Location(-51259, 246357, -10848, 0))))
                    .build(),
            Room.builder()
                    .machine(18501)
                    .zone(200027)
                    .entrance(18250015)
                    .exit(18250102)
                    .guards(List.of(
                            new Guard(22395, new Location(-48856, 243949, -10848, 0)),
                            new Guard(22395, new Location(-49144, 244190, -10848, 0))))
                    .build(),
            Room.builder()
                    .machine(18502)
                    .zone(200028)
                    .entrance(18250017)
                    .exit(18250018)
                    .guards(List.of(
                            new Guard(22441, new Location(-46471, 246135, -11704, 0)),
                            new Guard(22441, new Location(-46449, 245997, -11704, 0)),
                            new Guard(22441, new Location(-46235, 246187, -11704, 0)),
                            new Guard(22441, new Location(-46513, 246326, -11704, 0)),
                            new Guard(22441, new Location(-45889, 246313, -11704, 0))))
                    .build(),
            Room.builder()
                    .machine(18503)
                    .zone(200029)
                    .entrance(18250019)
                    .exit(18250103)
                    .guards(List.of(
                            new Guard(22395, new Location(-49067, 248050, -11712, 0)),
                            new Guard(22395, new Location(-48957, 248223, -11712, 0))))
                    .build(),
            Room.builder()
                    .machine(18504)
                    .zone(200030)
                    .entrance(18250021)
                    .exit(18250022)
                    .guards(List.of(
                            new Guard(22413, new Location(-51748, 246138, -12568, 0)),
                            new Guard(22413, new Location(-51279, 246200, -12568, 0)),
                            new Guard(22413, new Location(-51787, 246594, -12568, 0)),
                            new Guard(22413, new Location(-51892, 246544, -12568, 0)),
                            new Guard(22413, new Location(-51500, 245781, -12568, 0)),
                            new Guard(22413, new Location(-51941, 246045, -12568, 0))))
                    .build(),
            Room.builder()
                    .machine(18505)
                    .zone(200031)
                    .entrance(18250023)
                    .exit(18250024)
                    .guards(List.of(
                            new Guard(18490, new Location(-48238, 243347, -13376, 0)),
                            new Guard(18490, new Location(-48462, 244022, -13376, 0)),
                            new Guard(18490, new Location(-48050, 244045, -13376, 0)),
                            new Guard(18490, new Location(-48229, 243823, -13376, 0)),
                            new Guard(18490, new Location(-47871, 243208, -13376, 0)),
                            new Guard(18490, new Location(-48255, 243528, -13376, 0)),
                            new Guard(18490, new Location(-48461, 243780, -13376, 0)),
                            new Guard(18490, new Location(-47983, 243197, -13376, 0)),
                            new Guard(18490, new Location(-47841, 243819, -13376, 0)),
                            new Guard(18490, new Location(-48646, 243764, -13376, 0)),
                            new Guard(18490, new Location(-47806, 243850, -13376, 0)),
                            new Guard(18490, new Location(-48456, 243447, -13376, 0))))
                    .build());

    private final Casting casting;
    private final Movements movements;
    private final Parties parties;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    private final Life world = Lives.begin();
    private final ScriptState<Tower> towers = ScriptState.of(Tower.class, Tower::new);
    private final ScriptState<Wall> walls = ScriptState.of(Wall.class, Wall::new);

    /**
     * @param entrance closes when a party flips the switch of the machine
     * @param exit opens with the death of the last guard
     */
    @Builder(toBuilder = true)
    private record Room(int machine, int zone, int entrance, int exit, List<Guard> guards) {
        ZoneType area() {
            return ZoneManager.getInstance().getZoneById(zone);
        }

        boolean hasGuard(int npcId) {
            return guards.stream().anyMatch(guard -> guard.npcId() == npcId);
        }
    }

    @Builder(toBuilder = true)
    private record Guard(int npcId, Location place) {}

    private static final class Tower {
        /** 0 while there is none. */
        private int lockHandle;

        /** By machine: a room is taken until its time is over, also when its guards are dead. */
        private final Map<Integer, Pack> fights = new HashMap<>();
    }

    private static final class Wall {
        private int nextAlarm = FIRST_ALARM;
    }

    @Override
    public void register(ScriptRegistration on) {
        List.of("18492-01.htm", "18492-02.htm", BUTTON, SWITCH).forEach(on::requirePage);
        on.whenLoaded(this::begin);
        on.npc(LOCK).attack(this::struck).kill(kill -> lockFell(kill.npc()));
        on.npc(CONTROLLER)
                .firstTalk(talk -> talk.open(tower().lockHandle == 0 ? "18492-02.htm" : "18492-01.htm"))
                .link(BUTTON, this::pushTheButton)
                .link("teleport", this::letIn);
        on.npc(DWARVEN_GHOST).pages("32370-03a.htm", "32370-03b.htm");
        for (Room room : ROOMS) {
            on.npc(room.machine())
                    .firstTalk(talk -> showTheSwitch(talk, room))
                    .link("go", click -> shutIn(click, room));
        }
        on.npc(ROOMS.stream()
                        .flatMap(room -> room.guards().stream())
                        .mapToInt(Guard::npcId)
                        .distinct()
                        .toArray())
                .kill(kill -> guardFell(kill.npc()));
    }

    private Tower tower() {
        return towers.of(world);
    }

    private void begin() {
        ROOMS.forEach(this::makeReady);
        bringTheLock();
        spawns.spawn(CONTROLLER, PLACE_OF_THE_CONTROLLER);
    }

    private void bringTheLock() {
        tower().lockHandle = spawns.spawn(LOCK, PLACE_OF_THE_LOCK).getObjectId();
    }

    /** Told a while after the death: a party that came in meanwhile has taken the lock away for longer. */
    private void lockFell(Npc lock) {
        if (lock.getObjectId() == tower().lockHandle) {
            bringTheLockIn(UNTIL_THE_NEXT_LOCK);
        }
    }

    private void bringTheLockIn(Duration time) {
        tower().lockHandle = 0;
        timers.with(world).after(time, this::bringTheLock);
    }

    /** @return {@code null} when there is none */
    private Npc lock() {
        return (World.findObject(tower().lockHandle) instanceof Npc npc) && (npc.getId() == LOCK) ? npc : null;
    }

    private static boolean isBroken(Npc lock) {
        return (lock != null) && (lock.getCurrentHp() <= (lock.getMaxHp() / 10));
    }

    private void struck(Attack attack) {
        final Npc lock = attack.npc();
        final Npc controller = spawns.find(CONTROLLER);
        if ((lock.getObjectId() != tower().lockHandle) || (controller == null)) {
            return;
        }
        final Wall wall = walls.of(lock);
        final int health = (int) ((lock.getCurrentHp() * 100) / lock.getMaxHp());
        if (health > wall.nextAlarm) {
            return;
        }
        for (int i = 0; i < WARDS.getOrDefault(wall.nextAlarm, 0); i++) {
            spawns.spawnMinion(lock, WARD);
        }
        speech.say(controller, NpcStringId.EMERGENCY_EMERGENCY_THE_OUTER_WALL_IS_WEAKENING_RAPIDLY);
        wall.nextAlarm -= BETWEEN_TWO_ALARMS;
    }

    private void pushTheButton(Click click) {
        if (isBroken(lock())) {
            click.open(BUTTON);
        } else {
            casting.cast(click.npc(), click.player(), SHOCK);
        }
    }

    private void letIn(Click click) {
        final Npc lock = lock();
        if (!isBroken(lock)) {
            return;
        }
        final Npc controller = click.npc();
        final Player player = click.player();
        final Party party = player.getParty();
        if (party == null) {
            movements.teleport(player, INSIDE);
        } else if (LocationUtil.checkIfInRange(LEADER_IS_NEAR, party.getLeader(), controller, true)) {
            for (Player member : parties.partyOf(player)) {
                if (LocationUtil.checkIfInRange(MEMBER_IS_NEAR, member, controller, true)) {
                    movements.teleportNear(member, INSIDE);
                }
            }
        } else {
            casting.cast(controller, player, SHOCK);
            return;
        }
        spawns.despawn(lock);
        bringTheLockIn(UNTIL_THE_NEXT_PARTY);
    }

    private void showTheSwitch(Talk talk, Room room) {
        if (mayOperate(talk.player(), room)) {
            talk.open(SWITCH);
        }
    }

    private boolean mayOperate(Player player, Room room) {
        if (tower().fights.containsKey(room.machine())) {
            return false;
        }
        if (player.getParty() == null) {
            player.tell(MessageKey.YOU_MUST_BE_IN_A_PARTY_IN_ORDER_TO_OPERATE_THE_MACHINE);
            return false;
        }
        return true;
    }

    private void shutIn(Click click, Room room) {
        if (!mayOperate(click.player(), room)) {
            return;
        }
        final Party party = click.player().getParty();
        sendOut(room, inside -> inside.getParty() != party);
        Doors.close(Doors.get(room.entrance()));
        final Pack guards = new Pack();
        guards.add(room.guards().stream()
                .map(guard -> spawns.spawn(guard.npcId(), guard.place()))
                .toList());
        tower().fights.put(room.machine(), guards);
        timers.with(world).after(A_FIGHT_LASTS, () -> makeReady(room));
    }

    private void guardFell(Npc guard) {
        for (Room room : ROOMS) {
            final Pack guards = tower().fights.get(room.machine());
            if ((guards != null) && room.area().isInsideZone(guard) && guards.fell(guard)) {
                Doors.open(Doors.get(room.exit()));
            }
        }
    }

    private void makeReady(Room room) {
        sendOut(room, _ -> true);
        Doors.open(Doors.get(room.entrance()));
        Doors.close(Doors.get(room.exit()));
        final Pack guards = tower().fights.remove(room.machine());
        if (guards != null) {
            guards.standing().forEach(handle -> takeAway(handle, room));
        }
    }

    /** The handle may belong to somebody else once its guard is gone. */
    private void takeAway(int handle, Room room) {
        if ((World.findObject(handle) instanceof Npc guard) && room.hasGuard(guard.getId()) && !guard.isDead()) {
            spawns.despawn(guard);
        }
    }

    private void sendOut(Room room, Predicate<Player> hasToGo) {
        final ZoneType area = room.area();
        Parting.sendAway(
                area.getPlayersInside().stream().filter(hasToGo).toList(),
                area::isCharacterInZone,
                player -> movements.teleport(player, OUTSIDE));
    }
}
