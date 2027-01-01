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
package app.l2nx.highfive.scripts.instances.DarkCloudMansion;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.EntryOutcome;
import app.l2nx.highfive.reflection.EntryRule;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.Pack;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

public final class DarkCloudMansion implements Script {
    private static final int YIYEN = 32282;
    private static final int SYMBOL_OF_TRUTH = 32291;
    private static final int BLACK_STONE_MONOLITH = 32324;
    private static final int SHADOW_COLUMN = 22402;
    private static final int CASTALIA = 22264;
    private static final int[] MINIONS_OF_BELETH = {22272, 22273, 22274};
    private static final int[] SAMPLES_OF_BELETH = {18371, 18372, 18373, 18374, 18375, 18376, 18377};

    private static final int CONTAMINATED_CRYSTAL = 9690;

    private static final int TEMPLATE_ID = 9;
    private static final Location ENTRANCE = new Location(146534, 180464, -6117);
    private static final Location EXIT = new Location(139968, 150367, -3111);
    private static final int MOST_PLAYERS = 2;
    private static final int LEAST_LEVEL = 78;
    private static final int NEAR_THE_LEADER = 1_000;

    /** So little that the first blow of somebody else can draw it off. */
    private static final int WEAK_HATE = 1;

    private static final int[][] ORDERS_OF_THE_MONOLITHS = {
        {1, 2, 3, 4, 5, 6},
        {6, 5, 4, 3, 2, 1},
        {4, 5, 6, 3, 2, 1},
        {2, 6, 3, 5, 1, 4},
        {4, 1, 5, 6, 2, 3},
        {3, 5, 1, 6, 2, 4},
        {6, 1, 3, 4, 5, 2},
        {5, 6, 1, 2, 4, 3},
        {5, 2, 6, 3, 4, 1},
        {1, 5, 2, 6, 3, 4},
        {1, 2, 3, 6, 5, 4},
        {6, 4, 3, 1, 5, 2},
        {3, 5, 2, 4, 1, 6},
        {3, 2, 4, 5, 1, 6},
        {5, 4, 3, 1, 6, 2}
    };

    private static final Golem[] GOLEMS = {
        new Golem(18369, new Location(148060, 181389, -6117)),
        new Golem(18370, new Location(147910, 181173, -6117)),
        new Golem(18369, new Location(147810, 181334, -6117)),
        new Golem(18370, new Location(147713, 181179, -6117)),
        new Golem(18369, new Location(147569, 181410, -6117)),
        new Golem(18370, new Location(147810, 181517, -6117)),
        new Golem(18369, new Location(147805, 181281, -6117))
    };
    private static final int LOOK_OF_THE_RIGHT_STONE = 5441;

    private static final int WALLS = 7;
    private static final int FIRST_WALL = 24230007;
    private static final int[][] PATTERNS_OF_THE_COLUMNS = {
        {1, 1, 0, 1, 0},
        {0, 1, 1, 0, 1},
        {1, 0, 1, 1, 0},
        {0, 1, 0, 1, 1},
        {1, 0, 1, 0, 1}
    };

    private static final int CHANCE_OF_A_MINION = 12;

    private static final int[][] PATTERNS_OF_THE_SAMPLES = {
        {1, 0, 1, 0, 1, 0, 0},
        {0, 0, 1, 0, 1, 1, 0},
        {0, 0, 0, 1, 0, 1, 1},
        {1, 0, 1, 1, 0, 0, 0},
        {1, 1, 0, 0, 0, 1, 0},
        {0, 1, 0, 1, 0, 1, 0},
        {0, 0, 0, 1, 1, 1, 0},
        {1, 0, 1, 0, 0, 1, 0},
        {0, 1, 1, 0, 0, 0, 1}
    };

    private static final int TRUE_SAMPLES = 3;
    private static final int CHANCE_THAT_A_TRUE_ONE_SPEAKS = 95;
    private static final int CHANCE_THAT_A_FALSE_ONE_SPEAKS = 67;
    private static final Duration UNTIL_A_FOUND_ONE_VANISHES = Duration.ofMillis(1_500);
    private static final Duration UNTIL_THE_TRUE_ONES_MOCK = Duration.ofSeconds(4);
    private static final Duration UNTIL_THE_UNTOUCHED_ONES_VANISH = Duration.ofMillis(4_500);
    private static final Duration UNTIL_THE_NEXT_ROUND = Duration.ofSeconds(6);

    private static final NpcStringId[] LINES_AT_FIRST_SIGHT = {
        NpcStringId.I_M_THE_REAL_ONE,
        NpcStringId.PICK_ME,
        NpcStringId.TRUST_ME,
        NpcStringId.NOT_THAT_DUDE_I_M_THE_REAL_ONE,
        NpcStringId.DON_T_BE_FOOLED_DON_T_BE_FOOLED_I_M_THE_REAL_ONE
    };
    private static final NpcStringId[] LINES_OF_A_FOUND_ONE = {
        NpcStringId.HUH_HOW_DID_YOU_KNOW_IT_WAS_ME,
        NpcStringId.EXCELLENT_CHOICE_TEEHEE,
        NpcStringId.YOU_VE_DONE_WELL,
        NpcStringId.OH_VERY_SENSIBLE
    };
    private static final NpcStringId[] LINES_OF_A_FALSE_ONE = {
        NpcStringId.YOU_VE_BEEN_FOOLED, NpcStringId.SORRY_BUT_I_M_THE_FAKE_ONE
    };
    private static final NpcStringId[] LINES_OF_THE_MISSED_ONES = {
        NpcStringId.I_M_THE_REAL_ONE_PHEW, NpcStringId.CAN_T_YOU_EVEN_FIND_OUT, NpcStringId.FIND_ME
    };

    private final Parties parties;
    private final Items items;
    private final Spawns spawns;
    private final NpcAi ai;
    private final Death death;
    private final Speech speech;

    private final ReflectionScope<Run> mansion;
    private final ScriptState<CalledNpc> golems = ScriptState.of(CalledNpc.class, CalledNpc::new);
    private final ScriptState<Column> columns = ScriptState.of(Column.class, Column::new);
    private final ScriptState<Sample> samples = ScriptState.of(Sample.class, Sample::new);

    private final List<Room> rooms = List.of(
            Room.builder().filling(packOf("start")).door(24230001).build(),
            Room.builder().filling(packOf("hall")).door(24230002).build(),
            Room.builder().filling(packOf("firstRoom")).symbol("symbolOfFaith").build(),
            Room.builder().filling(packOf("hall")).door(24230005).build(),
            Room.builder()
                    .filling(this::placeTheMonoliths)
                    .symbol("symbolOfAdversity")
                    .build(),
            Room.builder().filling(packOf("hall")).door(24230003).build(),
            Room.builder().filling(packOf("thirdRoom")).door(24230004).build(),
            Room.builder()
                    .filling(this::placeTheColumns)
                    .symbol("symbolOfAdventure")
                    .build(),
            Room.builder().filling(packOf("thirdRoom")).door(24230006).build(),
            Room.builder()
                    .filling(this::placeTheSamples)
                    .symbol("symbolOfTruth")
                    .build());

    /**
     * @param door opens when the room is over; {@code null} for none
     * @param symbol the group of the symbol that appears then; {@code null} for none
     */
    @Builder(toBuilder = true)
    private record Room(Filling filling, Integer door, String symbol) {}

    /** Brings what a room holds. */
    @FunctionalInterface
    private interface Filling {
        void fill(WorldObject inside);
    }

    private record Golem(int npcId, Location place) {}

    private static final class Run {
        private int room;
        private final Pack pack = new Pack();

        private final int[] monoliths = new int[6];

        private int touched;
        private final boolean[] brokenRows = new boolean[WALLS];
        private int openWalls;
        private Round round;
    }

    @RequiredArgsConstructor
    private static final class Round {
        private final int[] samples;
        private int found;
        private boolean lost;

        private boolean over;
    }

    private static final class Column {
        private int row;
    }

    private static final class Sample {
        private boolean real;
        private boolean struck;
        /** Its kill is told, the body may still lie there. */
        private boolean fallen;
    }

    DarkCloudMansion(
            Reflections reflections,
            Parties parties,
            Items items,
            Spawns spawns,
            NpcAi ai,
            Death death,
            Speech speech) {
        mansion = reflections.of(TEMPLATE_ID, Run.class, Run::new);
        this.parties = parties;
        this.items = items;
        this.spawns = spawns;
        this.ai = ai;
        this.death = death;
        this.speech = speech;
    }

    @Override
    public void register(ScriptRegistration on) {
        on.npc(YIYEN).talk(talk -> letIn(talk.player()));
        mansion.npc(on, CASTALIA).kill(kill -> countTheKill(kill.npc()));
        mansion.npc(on, MINIONS_OF_BELETH).kill(kill -> countTheKill(kill.npc()));
        mansion.npc(on, BLACK_STONE_MONOLITH).firstTalk(this::touch);
        // CalledNpc counts a dead golem as there only while somebody waits for its kill.
        mansion.npc(on, 18369, 18370).kill(_ -> {});
        mansion.npc(on, SHADOW_COLUMN).attack(this::strikeAColumn).kill(kill -> breakARow(kill.npc()));
        mansion.npc(on, SAMPLES_OF_BELETH).attack(this::strikeASample).kill(kill -> buryASample(kill.npc()));
        mansion.npc(on, SYMBOL_OF_TRUTH).firstTalk(this::giveTheCrystal).talk(this::letOut);
    }

    private void letIn(Player player) {
        final EntryOutcome outcome = mansion.enterTogether(
                player,
                parties.partyOf(player),
                ENTRANCE,
                this::mayBegin,
                EntryRule.fromLevel(LEAST_LEVEL),
                EntryRule.near(NEAR_THE_LEADER));
        if (outcome == EntryOutcome.NEW) {
            rooms.getFirst().filling().fill(player);
        }
    }

    private boolean mayBegin(Player player) {
        final MessageKey refusal;
        if (!player.isInParty()) {
            refusal = MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER;
        } else if (!parties.leadsParty(player)) {
            refusal = MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER;
        } else if (parties.partyOf(player).size() > MOST_PLAYERS) {
            refusal = MessageKey.YOU_CANNOT_ENTER_DUE_TO_THE_PARTY_HAVING_EXCEEDED_THE_LIMIT;
        } else {
            return true;
        }
        player.tell(refusal);
        return false;
    }

    private void goOn(WorldObject inside) {
        final Run run = mansion.of(inside);
        final Room done = rooms.get(run.room);
        run.room++;
        if (done.door() != null) {
            mansion.openDoor(inside, done.door());
        }
        if (done.symbol() != null) {
            mansion.spawnGroup(inside, done.symbol());
        }
        if (run.room < rooms.size()) {
            rooms.get(run.room).filling().fill(inside);
        }
    }

    private Filling packOf(String group) {
        return inside -> mansion.of(inside).pack.add(mansion.spawnGroup(inside, group));
    }

    private void countTheKill(Npc guard) {
        if (mansion.of(guard).pack.fell(guard)) {
            goOn(guard);
        }
    }

    private void placeTheMonoliths(WorldObject inside) {
        final Run run = mansion.of(inside);
        final List<Npc> stones = mansion.spawnGroup(inside, "monoliths");
        final int[] numbers = oneOf(ORDERS_OF_THE_MONOLITHS);
        for (int i = 0; i < numbers.length; i++) {
            run.monoliths[numbers[i] - 1] = stones.get(i).getObjectId();
        }
    }

    private void touch(Talk talk) {
        final Npc stone = talk.npc();
        final Run run = mansion.of(stone);
        // A click is told in the pass after it: somebody else may have touched the last one meanwhile.
        if (run.touched == run.monoliths.length) {
            return;
        }
        if (stone.getObjectId() != run.monoliths[run.touched]) {
            callAGolem(stone, talk.player());
            return;
        }
        Replication.emit(stone, SkillAnimationPlayed.of(stone, LOOK_OF_THE_RIGHT_STONE, 1, 1));
        run.touched++;
        if (run.touched == run.monoliths.length) {
            stillThere(run.monoliths).forEach(spawns::despawn);
            goOn(stone);
        }
    }

    private void callAGolem(Npc stone, Player player) {
        final CalledNpc called = golems.of(stone);
        if (called.isThere()) {
            return;
        }
        final Golem kind = oneOf(GOLEMS);
        final Npc golem = spawns.spawn(kind.npcId(), kind.place(), stone.getInstanceId());
        ai.letWander(golem, false);
        called.set(golem, player);
    }

    private void placeTheColumns(WorldObject inside) {
        for (int row = 0; row < WALLS; row++) {
            final int[] pattern = oneOf(PATTERNS_OF_THE_COLUMNS);
            for (int i = 0; i < pattern.length; i++) {
                final Location place = new Location(148660 + (125 * i), 179280 - (125 * row), -6115, 16215);
                final Npc column = spawns.spawn(SHADOW_COLUMN, place, inside.getInstanceId());
                ai.pause(column);
                columns.of(column).row = row;
                if (pattern[i] == 0) {
                    death.prevent(column);
                }
            }
        }
    }

    private void strikeAColumn(Attack attack) {
        final Npc column = attack.npc();
        if (mansion.of(column).openWalls == WALLS) {
            return;
        }
        final Player player = attack.player();
        if (column.isCoreAIDisabled()) {
            wake(column, player);
        }
        if (column.isInvul() && happens(CHANCE_OF_A_MINION)) {
            final int minion = MINIONS_OF_BELETH[ClockBridge.random().nextInt(MINIONS_OF_BELETH.length)];
            spawns.spawn(minion, new Location(player.getX(), player.getY(), player.getZ()), column.getInstanceId());
        }
    }

    private void breakARow(Npc column) {
        final Run run = mansion.of(column);
        if (run.openWalls == WALLS) {
            return;
        }
        run.brokenRows[columns.of(column).row] = true;
        while ((run.openWalls < WALLS) && run.brokenRows[run.openWalls]) {
            mansion.openDoor(column, FIRST_WALL + run.openWalls);
            run.openWalls++;
        }
        if (run.openWalls == WALLS) {
            goOn(column);
        }
    }

    private void wake(Npc npc, Player player) {
        ai.resume(npc);
        ai.attack(npc, player, WEAK_HATE);
    }

    private void placeTheSamples(WorldObject inside) {
        final int[] pattern = oneOf(PATTERNS_OF_THE_SAMPLES);
        mansion.of(inside).round = new Round(IntStream.range(0, pattern.length)
                .map(i -> placeASample(inside, i, pattern[i] == 1).getObjectId())
                .toArray());
    }

    private Npc placeASample(WorldObject inside, int number, boolean real) {
        final Location place = new Location(148720 + (65 * number), 182145, -6117, 48810);
        final Npc sample = spawns.spawn(SAMPLES_OF_BELETH[number], place, inside.getInstanceId());
        ai.letWander(sample, false);
        ai.pause(sample);
        samples.of(sample).real = real;
        if (happens(real ? CHANCE_THAT_A_TRUE_ONE_SPEAKS : CHANCE_THAT_A_FALSE_ONE_SPEAKS)) {
            speech.sayInGeneralChat(sample, oneOf(LINES_AT_FIRST_SIGHT));
        }
        return sample;
    }

    private void strikeASample(Attack attack) {
        final Npc npc = attack.npc();
        // A blow is told in the pass after it: the sample may have vanished, and what was known of it with it.
        if (npc.isDecayed()) {
            return;
        }
        final Sample sample = samples.of(npc);
        if (sample.struck) {
            return;
        }
        sample.struck = true;
        final Round round = mansion.of(npc).round;
        if (sample.real) {
            find(npc, round);
        } else {
            lose(npc, attack.player(), round);
        }
    }

    private void find(Npc sample, Round round) {
        speech.say(sample, oneOf(LINES_OF_A_FOUND_ONE));
        round.found++;
        mansion.timers(sample).after(UNTIL_A_FOUND_ONE_VANISHES, () -> {
            spawns.despawn(sample);
            endOnceAllAreFound(sample, round);
        });
    }

    private void lose(Npc sample, Player player, Round round) {
        round.lost = true;
        wake(sample, player);
        speech.say(sample, oneOf(LINES_OF_A_FALSE_ONE));
        final TimerScope timers = mansion.timers(sample);
        timers.after(
                UNTIL_THE_TRUE_ONES_MOCK,
                () -> stillThere(round.samples)
                        .filter(other -> samples.of(other).real)
                        .forEach(other -> speech.say(other, oneOf(LINES_OF_THE_MISSED_ONES))));
        timers.after(
                UNTIL_THE_UNTOUCHED_ONES_VANISH,
                () -> stillThere(round.samples)
                        .filter(other -> !samples.of(other).struck)
                        .forEach(spawns::despawn));
    }

    private void endOnceAllAreFound(WorldObject inside, Round round) {
        if (round.over || round.lost || (round.found < TRUE_SAMPLES)) {
            return;
        }
        round.over = true;
        stillThere(round.samples).forEach(spawns::despawn);
        goOn(inside);
    }

    private void buryASample(Npc fallen) {
        samples.of(fallen).fallen = true;
        final Round round = mansion.of(fallen).round;
        if (round.lost) {
            leaveOnlyWhoFights(fallen, round);
        } else {
            endOnceAllAreFound(fallen, round);
        }
    }

    private void leaveOnlyWhoFights(Npc fallen, Round round) {
        stillThere(round.samples)
                .filter(other -> samples.of(other).real || !samples.of(other).struck)
                .forEach(spawns::despawn);
        if (!round.over && stillThere(round.samples).allMatch(other -> samples.of(other).fallen)) {
            round.over = true;
            mansion.timers(fallen).after(UNTIL_THE_NEXT_ROUND, () -> placeTheSamples(fallen));
        }
    }

    private void giveTheCrystal(Talk talk) {
        talk.open("32291.htm");
        if (!items.has(talk.player(), CONTAMINATED_CRYSTAL)) {
            items.give(talk.player(), CONTAMINATED_CRYSTAL, 1);
        }
    }

    private void letOut(Talk talk) {
        final Player player = talk.player();
        if (mansion.playersInside(talk.npc()).equals(List.of(player))) {
            mansion.closeOnceEmpty(talk.npc());
        }
        mansion.leave(player, EXIT);
    }

    private static Stream<Npc> stillThere(int[] handles) {
        return Arrays.stream(handles)
                .mapToObj(World::findObject)
                .filter(Objects::nonNull)
                .map(Npc.class::cast);
    }

    private static boolean happens(int percent) {
        return ClockBridge.random().nextInt(100) < percent;
    }

    private static <T> T oneOf(T[] all) {
        return all[ClockBridge.random().nextInt(all.length)];
    }
}
