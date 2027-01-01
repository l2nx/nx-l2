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

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Pack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import lombok.Builder;

public final class SteamCorridor implements Script {
    private static final int GATEKEEPER_LOHAN = 22275;
    private static final int GATEKEEPER_PROVO = 22277;
    private static final int KECHI = 25532;
    private static final int KECHIS_HENCHMAN = 25533;
    private static final int FALSE_ORACLE = 32274;
    private static final List<Integer> TRUE_ORACLES = List.of(32275, 32276, 32277);

    private static final int[] MONSTERS = {22305, 22306, 22307, 22416, 22418, 22419, 22420};

    private static final int RED_CORAL = 9692;
    private static final int RED_CRYSTAL = 9696;
    private static final int RED_CORAL_KEY = 9699;

    private static final int DOOR_OF_THE_FIRST_CORRIDOR = 24220022;
    private static final List<Integer> DOORS_OF_KECHI = List.of(24220023, 24220061);

    private static final String IT_BLEEDS = "no.htm";

    private static final Set<Integer> HEALS = Set.of(1011, 1015, 1217, 1218, 1401, 5146);

    private static final int CHANCE_TO_WAKE = 15;

    private static final List<Corridor> CORRIDORS = List.of(
            Corridor.builder()
                    .monsters("corridor1")
                    .oracles("oracles1")
                    .place(new Location(144653, 152606, -12126))
                    .time(Duration.ofMinutes(5))
                    .timeLeft(timeLeft(1))
                    .build(),
            Corridor.builder()
                    .monsters("corridor2")
                    .oracles("oracles2")
                    .place(new Location(147529, 152587, -12169))
                    .time(Duration.ofMinutes(10))
                    .timeLeft(timeLeft(2))
                    .build(),
            Corridor.builder()
                    .monsters("corridor3")
                    .oracles("oracles3")
                    .place(new Location(150194, 152610, -12169))
                    .time(Duration.ofMinutes(20))
                    .timeLeft(timeLeft(4))
                    .build(),
            Corridor.builder()
                    .monsters("corridor4")
                    .place(new Location(149743, 149986, -12141))
                    .time(Duration.ofMinutes(15))
                    .timeLeft(timeLeft(3))
                    .build());

    private static final Location PLACE_OF_KECHI = new Location(154069, 149525, -12158, 51165);
    private static final Location PLACE_OF_THE_GUIDE = new Location(154077, 149527, -12159);
    private static final List<Location> PLACES_OF_THE_HENCHMEN = List.of(
            new Location(153622, 149699, -12131, 56890),
            new Location(153609, 149622, -12131, 64023),
            new Location(153606, 149428, -12131, 64541),
            new Location(153601, 149534, -12131, 64901),
            new Location(153620, 149354, -12131, 1164),
            new Location(153637, 149776, -12131, 61733),
            new Location(153638, 149292, -12131, 64071),
            new Location(153647, 149857, -12131, 59402),
            new Location(153661, 149227, -12131, 65275));

    private static final Duration A_SECOND = Duration.ofSeconds(1);
    private static final List<Duration> HENCHMEN_COME_AFTER =
            Stream.of(60, 180, 270, 330, 380, 420).map(Duration::ofSeconds).toList();

    private final Caverns caverns;
    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final Casting casting;
    private final Items items;
    private final Drops drops;
    private final Parties parties;
    private final ReflectionScope<Run> dungeon;

    /** @param oracles {@code null} for the last one, behind which is Kechi */
    @Builder(toBuilder = true)
    private record Corridor(String monsters, String oracles, Location place, Duration time, SkillHolder timeLeft) {}

    private static final class Run {
        private int corridor;
        private Pack monsters = new Pack();
        private TimerScope time;
        private List<Integer> oracles = List.of();
        private final Set<Integer> awake = new HashSet<>();
    }

    SteamCorridor(
            Reflections reflections,
            Caverns caverns,
            Timers timers,
            Spawns spawns,
            Movements movements,
            Casting casting,
            Items items,
            Drops drops,
            Parties parties) {
        dungeon = reflections.of(CrystalCaverns.TEMPLATE_ID, Run.class, Run::new);
        this.caverns = caverns;
        this.timers = timers;
        this.spawns = spawns;
        this.movements = movements;
        this.casting = casting;
        this.items = items;
        this.drops = drops;
        this.parties = parties;
    }

    private static SkillHolder timeLeft(int level) {
        return new SkillHolder(5239, level);
    }

    @Override
    public void register(ScriptRegistration on) {
        dungeon.npc(on, GATEKEEPER_PROVO).kill(this::begin);
        dungeon.npc(on, MONSTERS).kill(this::monsterFell);
        dungeon.npc(on, FALSE_ORACLE).firstTalk(IT_BLEEDS);
        TRUE_ORACLES.forEach(oracle -> on.requirePage(pageOf(oracle)));
        dungeon.npc(on, TRUE_ORACLES.stream().mapToInt(Integer::intValue).toArray())
                .firstTalk(this::greet)
                .skillSeen(this::heal)
                .talk(this::goOn);
        dungeon.npc(on, KECHI).kill(kill -> caverns.slain(dungeon, kill, RED_CRYSTAL, PLACE_OF_THE_GUIDE));
    }

    private void begin(Kill kill) {
        final Npc provo = kill.npc();
        final Npc lohan = dungeon.find(provo, GATEKEEPER_LOHAN);
        // A kill is told seconds after the death: of two dead gatekeepers Lohan decides the way.
        if ((lohan == null) || lohan.isDead()) {
            return;
        }

        spawns.despawn(lohan);
        drops.drop(provo, kill.player(), RED_CORAL_KEY, 1);
        dungeon.of(provo).time = dungeon.timers(provo);
        fill(0, provo);
        startTheTime(0, provo, partyInside(kill.player(), provo));
    }

    private void fill(int number, Npc inside) {
        final Run run = dungeon.of(inside);
        run.corridor = number;
        run.monsters = new Pack();
        run.monsters.add(dungeon.spawnGroup(inside, CORRIDORS.get(number).monsters()));
    }

    private void startTheTime(int number, Npc inside, List<Player> players) {
        final Corridor corridor = CORRIDORS.get(number);
        final TimerScope time = dungeon.of(inside).time;
        time.cancelAll();
        time.after(corridor.time(), () -> beginAnew(inside));
        for (Player player : players) {
            casting.end(player, corridor.timeLeft());
            casting.strike(player, player, corridor.timeLeft());
        }
    }

    private void beginAnew(Npc inside) {
        final List<Player> players = dungeon.playersInside(inside);
        players.forEach(
                player -> movements.teleport(player, CORRIDORS.getFirst().place()));
        dungeon.clear(inside.getInstanceId());
        dungeon.of(inside).awake.clear();
        fill(0, inside);
        startTheTime(0, inside, players);
    }

    private List<Player> partyInside(Player player, Npc npc) {
        return parties.partyOf(player).stream()
                .filter(member -> member.getInstanceId() == npc.getInstanceId())
                .toList();
    }

    private void monsterFell(Kill kill) {
        final Npc monster = kill.npc();
        final Run run = dungeon.of(monster);
        if (!run.monsters.fell(monster)) {
            return;
        }

        if (run.corridor == 0) {
            dungeon.closeDoor(monster, DOOR_OF_THE_FIRST_CORRIDOR);
        }
        final String oracles = CORRIDORS.get(run.corridor).oracles();
        if (oracles == null) {
            bringKechi(kill);
        } else {
            run.oracles = dungeon.spawnGroup(monster, oracles).stream()
                    .map(Npc::getObjectId)
                    .toList();
        }
    }

    private static String pageOf(int oracle) {
        return oracle + ".htm";
    }

    private void greet(Talk talk) {
        final int oracle = talk.npc().getId();
        talk.open(dungeon.of(talk.npc()).awake.contains(oracle) ? pageOf(oracle) : IT_BLEEDS);
    }

    private void heal(SkillSeen seen) {
        final Npc oracle = seen.npc();
        if (!seen.targets().contains(oracle)
                || !HEALS.contains(seen.skill().getId())
                || (ClockBridge.random().nextInt(100) >= CHANCE_TO_WAKE)) {
            return;
        }

        final Run run = dungeon.of(oracle);
        run.awake.add(oracle.getId());
        for (int handle : run.oracles) {
            if ((handle != oracle.getObjectId()) && (World.findObject(handle) instanceof Npc other)) {
                spawns.despawn(other);
            }
        }
    }

    private void goOn(Talk talk) {
        final Npc oracle = talk.npc();
        final Player leader = talk.player();
        final Run run = dungeon.of(oracle);
        if (!run.awake.contains(oracle.getId()) || !caverns.mayGoOn(leader, RED_CORAL)) {
            return;
        }

        final int passed = TRUE_ORACLES.indexOf(oracle.getId());
        final int next = passed + 1;
        if (run.corridor == passed) {
            fill(next, oracle);
            startTheTime(next, oracle, partyInside(leader, oracle));
        }
        for (Player member : parties.partyOf(leader)) {
            items.take(member, RED_CORAL, 1);
            movements.teleport(member, CORRIDORS.get(next).place(), oracle.getInstanceId());
        }
    }

    private void bringKechi(Kill kill) {
        final Npc last = kill.npc();
        dungeon.of(last).time.cancelAll();
        parties.partyOf(kill.player())
                .forEach(member -> casting.end(member, CORRIDORS.getLast().timeLeft()));
        DOORS_OF_KECHI.forEach(door -> dungeon.openDoor(last, door));

        final Npc kechi = spawns.spawn(KECHI, PLACE_OF_KECHI, last.getInstanceId());
        final TimerScope watch = timers.with(kechi);
        watch.every(A_SECOND, () -> {
            if (kechi.isInCombat()) {
                watch.cancelAll();
                beginTheFight(kechi);
            }
        });
    }

    private void beginTheFight(Npc kechi) {
        DOORS_OF_KECHI.forEach(door -> dungeon.closeDoor(kechi, door));
        final TimerScope waves = timers.with(kechi);
        HENCHMEN_COME_AFTER.forEach(time -> waves.after(time, () -> callTheHenchmen(kechi)));
    }

    private void callTheHenchmen(Npc kechi) {
        // Her timers last as long as her body.
        if (!kechi.isDead()) {
            PLACES_OF_THE_HENCHMEN.forEach(
                    place -> spawns.spawn(KECHIS_HENCHMAN, place, kechi.getInstanceId(), false, true));
        }
    }
}
