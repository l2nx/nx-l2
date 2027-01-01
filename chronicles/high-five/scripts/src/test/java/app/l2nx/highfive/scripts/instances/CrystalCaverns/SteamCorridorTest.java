/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.CrystalCaverns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SteamCorridorTest {
    private static final int CAVERNS = 10;
    private static final int LOHAN = 22_275;
    private static final int PROVO = 22_277;
    private static final int KECHI = 25_532;
    private static final int HENCHMAN = 25_533;
    private static final int FALSE_ORACLE = 32_274;
    private static final int FIRST_ORACLE = 32_275;
    private static final int[] MONSTERS = {22_305, 22_306, 22_307, 22_416, 22_418, 22_419, 22_420};

    private static final int RED_CORAL = 9_692;
    private static final int RED_CRYSTAL = 9_696;
    private static final int RED_CORAL_KEY = 9_699;

    private static final int DOOR_OF_THE_FIRST_CORRIDOR = 24_220_022;
    private static final Set<Integer> DOORS_OF_KECHI = Set.of(24_220_023, 24_220_061);

    private static final int HEAL = 1_011;
    private static final int WAKES = 14;
    private static final int SLEEPS_ON = 15;

    private static final Location BEFORE_THE_FIRST_CORRIDOR = new Location(144_653, 152_606, -12_126);
    private static final Location PLACE_OF_KECHI = new Location(154_069, 149_525, -12_158, 51_165);
    private static final Duration A_MOMENT = Duration.ofMillis(1);
    private static final Duration A_SECOND = Duration.ofSeconds(1);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Caverns caverns = mock(Caverns.class);
    private final Movements movements = mock(Movements.class);
    private final Casting casting = mock(Casting.class);
    private final Items items = mock(Items.class);
    private final Drops drops = mock(Drops.class);
    private final ReflectionScope<Object> entrance = new Reflections().of(CAVERNS, Object.class, Object::new);
    private final Set<Integer> openDoors = new HashSet<>(Set.of(DOOR_OF_THE_FIRST_CORRIDOR));

    private int roll = WAKES;
    private FixedClockBinding clock;
    private MockedStatic<Doors> doors;
    private DungeonStage stage;
    private ScriptPlay play;
    private Player leader;
    private Player member;
    private Instance run;

    @BeforeEach
    void setUp() {
        final RandomGenerator dice = mock(RandomGenerator.class);
        when(dice.nextInt(100)).thenAnswer(_ -> roll);
        clock = FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice);
        doors = mockStatic(Doors.class);
        doors.when(() -> Doors.open(any())).thenAnswer(call -> {
            openDoors.add(call.<Door>getArgument(0).getId());
            return null;
        });
        doors.when(() -> Doors.close(any())).thenAnswer(call -> {
            openDoors.remove(call.<Door>getArgument(0).getId());
            return null;
        });

        stage = new DungeonStage();
        stage.group("corridor1", 22_305, 22_418);
        stage.group("corridor2", 22_306, 22_419);
        stage.group("corridor3", 22_307, 22_307);
        stage.group("corridor4", 22_416, 22_420);
        stage.group("oracles1", FALSE_ORACLE, 32_275, FALSE_ORACLE);
        stage.group("oracles2", FALSE_ORACLE, 32_276);
        stage.group("oracles3", FALSE_ORACLE, 32_277);
        play = stage.play(new SteamCorridor(
                new Reflections(),
                caverns,
                ScriptPlay.timers(),
                stage.spawns(),
                movements,
                casting,
                items,
                drops,
                new Parties()));

        leader = stage.player("Leader");
        member = stage.player("Member");
        stage.party(leader, member);
        run = makeARun(leader, member);
        when(caverns.mayGoOn(leader, RED_CORAL)).thenReturn(true);
    }

    @AfterEach
    void close() {
        stage.close();
        doors.close();
        clock.close();
    }

    private Instance makeARun(Player first, Player... others) {
        WorldLoopExtension.runInPass(() -> entrance.enter(first, new Location(143_348, 148_707, -11_972)));
        final Instance made = stage.dungeon();
        List.of(others).forEach(other -> stage.put(other, made.getId()));
        when(made.getDoor(anyInt())).thenAnswer(call -> {
            final int number = call.getArgument(0);
            final Door door = mock(Door.class);
            when(door.getId()).thenReturn(number);
            when(door.isOpen()).thenAnswer(_ -> openDoors.contains(number));
            return door;
        });
        doAnswer(_ -> {
                    monstersOf(made).forEach(npc -> when(npc.isDead()).thenReturn(true));
                    return null;
                })
                .when(made)
                .removeNpcs();
        return made;
    }

    private List<Attackable> monstersOf(Instance dungeon) {
        return stage.npcs(MONSTERS)
                .filter(npc -> (npc.getInstanceId() == dungeon.getId()) && !npc.isDead())
                .toList();
    }

    private void killProvo() {
        killProvo(run, leader);
    }

    private void killProvo(Instance dungeon, Player killer) {
        stage.bring(LOHAN, dungeon.getId());
        stage.kill(killer, stage.bring(PROVO, dungeon.getId()));
    }

    private void clearTheCorridor() {
        clearTheCorridor(run, leader);
    }

    private void clearTheCorridor(Instance dungeon, Player killer) {
        monstersOf(dungeon).forEach(monster -> stage.kill(killer, monster));
    }

    private Attackable wakeTheOracleBehind(int corridor) {
        final Attackable oracle = stage.last(oracleBehind(corridor));
        heal(oracle, HEAL);
        return oracle;
    }

    private static int oracleBehind(int corridor) {
        return FIRST_ORACLE + corridor - 1;
    }

    private void heal(Npc oracle, int skillId) {
        play.cast(member, oracle, skill(skillId));
    }

    private static Skill skill(int id) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(id);
        return skill;
    }

    private void walkTo(int corridor) {
        killProvo();
        for (int passed = 1; passed < corridor; passed++) {
            clearTheCorridor();
            play.talk(leader, wakeTheOracleBehind(passed));
        }
    }

    private String lastGroup() {
        return stage.calledGroups().getLast();
    }

    private static SkillHolder timeLeft(int level) {
        return new SkillHolder(5_239, level);
    }

    @Nested
    class Begin {
        @Test
        void provo_shouldOpenTheFirstCorridor_andLeaveTheKey_whileLohanGoes() {
            final Attackable lohan = stage.bring(LOHAN, run.getId());
            final Attackable provo = stage.bring(PROVO, run.getId());

            stage.kill(leader, provo);

            assertThat(stage.calledGroups()).containsExactly("corridor1");
            verify(drops).drop(provo, leader, RED_CORAL_KEY, 1);
            verify(stage.spawns()).despawn(lohan);
        }

        @Test
        void provo_shouldShowTheTimeToThePartyInside() {
            stage.put(member, 0);

            killProvo();

            verify(casting).strike(leader, leader, timeLeft(1));
            verify(casting, never()).strike(eq(member), any(), any());
        }

        @Test
        void provo_shouldOpenNothing_whenLohanIsDeadAsWell() {
            stage.dieUntold(stage.bring(LOHAN, run.getId()));

            stage.kill(leader, stage.bring(PROVO, run.getId()));

            assertNothingBegan();
        }

        @Test
        void provo_shouldOpenNothing_whenLohanIsGone() {
            stage.kill(leader, stage.bring(PROVO, run.getId()));

            assertNothingBegan();
        }

        private void assertNothingBegan() {
            assertThat(stage.calledGroups()).isEmpty();
            verifyNoInteractions(drops, casting);
        }
    }

    @Nested
    class Corridors {
        @ParameterizedTest
        @ValueSource(ints = {1, 2, 3})
        void lastMonster_shouldBringTheOracles(int corridor) {
            walkTo(corridor);
            final List<Attackable> monsters = monstersOf(run);

            stage.kill(leader, monsters.getFirst());
            assertThat(lastGroup()).isEqualTo("corridor" + corridor);
            stage.kill(leader, monsters.getLast());

            assertThat(lastGroup()).isEqualTo("oracles" + corridor);
        }

        @Test
        void lastMonster_shouldCloseTheDoorOfTheFirstCorridor() {
            killProvo();
            assertThat(openDoors).contains(DOOR_OF_THE_FIRST_CORRIDOR);

            clearTheCorridor();

            assertThat(openDoors).isEmpty();
        }

        @ParameterizedTest(name = "to corridor {0}: time of level {1}, ({2}, {3}, {4})")
        @CsvSource({"2, 2, 147529, 152587, -12169", "3, 4, 150194, 152610, -12169", "4, 3, 149743, 149986, -12141"})
        void oracle_shouldLeadThePartyOn_forACoralOfEach(int corridor, int level, int x, int y, int z) {
            walkTo(corridor - 1);
            clearTheCorridor();
            final Attackable oracle = wakeTheOracleBehind(corridor - 1);
            clearInvocations(casting, items, movements);

            play.talk(leader, oracle);

            assertThat(lastGroup()).isEqualTo("corridor" + corridor);
            for (Player one : List.of(leader, member)) {
                final InOrder time = inOrder(casting);
                time.verify(casting).end(eq(one), any());
                time.verify(casting).strike(one, one, timeLeft(level));
                verify(items).take(one, RED_CORAL, 1);
                verify(movements).teleport(one, new Location(x, y, z), run.getId());
            }
        }

        @Test
        void oracle_shouldLeadAgain_intoTheFilledCorridor_whileItsTimeRunsOn() {
            killProvo();
            clearTheCorridor();
            final Attackable oracle = wakeTheOracleBehind(1);
            play.talk(leader, oracle);
            play.pass(Duration.ofMinutes(4));
            clearInvocations(casting, items, movements);

            play.talk(leader, oracle);

            for (Player one : List.of(leader, member)) {
                verify(items).take(one, RED_CORAL, 1);
                verify(movements).teleport(one, new Location(147_529, 152_587, -12_169), run.getId());
            }
            assertThat(stage.calledGroups()).containsExactly("corridor1", "oracles1", "corridor2");
            verifyNoInteractions(casting);
            play.pass(Duration.ofMinutes(6).minus(A_MOMENT));
            verify(run, never()).removeNpcs();
            play.pass(A_MOMENT);
            verify(run).removeNpcs();
        }

        @Test
        void oracle_shouldLeadNobodyOn_whenThePartyMayNot() {
            killProvo();
            clearTheCorridor();
            final Attackable oracle = wakeTheOracleBehind(1);
            when(caverns.mayGoOn(leader, RED_CORAL)).thenReturn(false);

            play.talk(leader, oracle);

            assertThat(lastGroup()).isEqualTo("oracles1");
            verifyNoInteractions(items, movements);
        }

        @Test
        void oracle_shouldLeadNobodyOn_whileItSleeps() {
            killProvo();
            clearTheCorridor();

            play.talk(leader, stage.last(FIRST_ORACLE));

            assertThat(lastGroup()).isEqualTo("oracles1");
            verifyNoInteractions(items, movements);
        }
    }

    @Nested
    class Oracles {
        @BeforeEach
        void comeToTheFirstOracles() {
            killProvo();
            clearTheCorridor();
            clearInvocations(stage.spawns());
        }

        @ParameterizedTest
        @ValueSource(ints = {1_011, 1_015, 1_217, 1_218, 1_401, 5_146})
        void heal_shouldWakeTheTrueOne_andSendTheOthersAway(int skillId) {
            final Attackable oracle = stage.last(FIRST_ORACLE);

            heal(oracle, skillId);
            play.firstTalk(leader, oracle);

            assertThat(play.pagesOf(leader)).containsExactly("32275.htm");
            stage.npcs(FALSE_ORACLE).forEach(other -> verify(stage.spawns()).despawn(other));
            verify(stage.spawns(), never()).despawn(oracle);
        }

        @Test
        void heal_shouldDoNothing_whenTheDrawMisses() {
            roll = SLEEPS_ON;

            heal(stage.last(FIRST_ORACLE), HEAL);

            assertItSleeps();
        }

        @Test
        void otherSkill_shouldDoNothing() {
            heal(stage.last(FIRST_ORACLE), 1_012);

            assertItSleeps();
        }

        @Test
        void heal_shouldDoNothing_whenItIsMeantForAnotherOne() {
            play.castBeside(member, stage.last(FIRST_ORACLE), stage.last(FALSE_ORACLE), skill(HEAL));

            assertItSleeps();
        }

        private void assertItSleeps() {
            play.firstTalk(leader, stage.last(FIRST_ORACLE));
            assertThat(play.pagesOf(leader)).containsExactly("no.htm");
            verify(stage.spawns(), never()).despawn(any());
        }

        @Test
        void falseOne_shouldOnlySayThatItBleeds() {
            play.firstTalk(leader, stage.last(FALSE_ORACLE));

            assertThat(play.pagesOf(leader)).containsExactly("no.htm");
        }

        @ParameterizedTest
        @ValueSource(ints = {32_275, 32_276, 32_277})
        void page_shouldNameTheScript(int oracle) throws IOException {
            assertThat(Files.readString(
                            Path.of("data/scripts/instances/CrystalCaverns").resolve(oracle + ".htm")))
                    .contains("\"bypass -h Script SteamCorridor\"");
        }
    }

    @Nested
    class TimeIsOver {
        @ParameterizedTest(name = "corridor {0}: {1} minutes")
        @CsvSource({"1, 5", "2, 10", "3, 20", "4, 15"})
        void everybodyInside_shouldBeginFromTheFirstCorridor_againAndAgain(int corridor, int minutes) {
            walkTo(corridor);
            final Player stranger = stage.player("Stranger");
            stage.put(stranger, run.getId());

            play.pass(Duration.ofMinutes(minutes).minus(A_MOMENT));
            verify(run, never()).removeNpcs();
            clearInvocations(casting, movements);
            play.pass(A_MOMENT);
            assertBegunAnew(1, stranger);

            play.pass(Duration.ofMinutes(5).minus(A_MOMENT));
            verify(run).removeNpcs();
            play.pass(A_MOMENT);
            assertBegunAnew(2, stranger);
        }

        private void assertBegunAnew(int times, Player stranger) {
            verify(run, times(times)).removeNpcs();
            assertThat(lastGroup()).isEqualTo("corridor1");
            for (Player one : List.of(leader, member, stranger)) {
                verify(movements, times(times)).teleport(one, BEFORE_THE_FIRST_CORRIDOR);
                verify(casting, times(times)).strike(one, one, timeLeft(1));
            }
        }

        @Test
        void firstCorridor_shouldLeadToItsOraclesAgain() {
            killProvo();
            stage.kill(leader, monstersOf(run).getFirst());
            play.pass(Duration.ofMinutes(5));

            clearTheCorridor();

            assertThat(lastGroup()).isEqualTo("oracles1");
        }

        @Test
        void newOracle_shouldSleep_thoughTheLastOneWasAwake() {
            killProvo();
            clearTheCorridor();
            wakeTheOracleBehind(1);
            play.pass(Duration.ofMinutes(5));
            clearTheCorridor();

            play.firstTalk(leader, stage.last(FIRST_ORACLE));
            play.talk(leader, stage.last(FIRST_ORACLE));

            assertThat(play.pagesOf(leader)).containsExactly("no.htm");
            assertThat(lastGroup()).isEqualTo("oracles1");
            verifyNoInteractions(items);
            verify(movements, never()).teleport(any(), any(), anyInt());
        }

        @Test
        void killToldAfterwards_shouldNotCount() {
            killProvo();
            final Attackable late = monstersOf(run).getLast();
            play.pass(Duration.ofMinutes(5));
            stage.kill(leader, monstersOf(run).getFirst());

            play.kill(leader, late);

            assertThat(lastGroup()).isEqualTo("corridor1");
        }

        @Test
        void anotherRun_shouldKeepItsOwnTime() {
            final Player other = stage.player("Other");
            final Instance beside = makeARun(other);
            killProvo();
            killProvo(beside, other);
            play.pass(Duration.ofMinutes(4));
            clearTheCorridor();
            play.talk(leader, wakeTheOracleBehind(1));

            play.pass(Duration.ofMinutes(1));

            verify(beside).removeNpcs();
            verify(movements).teleport(other, BEFORE_THE_FIRST_CORRIDOR);
            verify(run, never()).removeNpcs();
            assertThat(monstersOf(run)).hasSize(2);
        }
    }

    @Nested
    class Kechi {
        private Attackable comeToKechi() {
            walkTo(4);
            clearInvocations(casting);
            clearTheCorridor();
            return stage.last(KECHI);
        }

        private Attackable beginTheFight() {
            final Attackable kechi = comeToKechi();
            when(kechi.isInCombat()).thenReturn(true);
            play.pass(A_SECOND);
            return kechi;
        }

        private void assertHenchmen(int waves) {
            verify(stage.spawns(), times(9 * waves)).spawn(eq(HENCHMAN), any(), anyInt(), anyBoolean(), anyBoolean());
        }

        @Test
        void lastMonster_shouldBringKechi_andEndTheTime() {
            walkTo(4);
            clearInvocations(casting);
            stage.kill(leader, monstersOf(run).getFirst());
            assertThat(stage.npcs(KECHI)).isEmpty();

            clearTheCorridor();

            verify(stage.spawns()).spawn(KECHI, PLACE_OF_KECHI, run.getId());
            assertThat(openDoors).containsExactlyInAnyOrderElementsOf(DOORS_OF_KECHI);
            verify(casting).end(eq(leader), any());
            verify(casting).end(eq(member), any());
            play.pass(Duration.ofMinutes(15));
            verify(run, never()).removeNpcs();
        }

        @Test
        void doors_shouldClose_onceKechiFights() {
            final Attackable kechi = comeToKechi();
            play.pass(A_SECOND);
            assertThat(openDoors).containsExactlyInAnyOrderElementsOf(DOORS_OF_KECHI);

            when(kechi.isInCombat()).thenReturn(true);
            play.pass(A_SECOND);

            assertThat(openDoors).isEmpty();
        }

        @Test
        void henchmen_shouldComeSixTimes() {
            beginTheFight();

            int waves = 0;
            for (int seconds : List.of(60, 120, 90, 60, 50, 40)) {
                play.pass(Duration.ofSeconds(seconds).minus(A_MOMENT));
                assertHenchmen(waves);
                play.pass(A_MOMENT);
                assertHenchmen(++waves);
            }
            play.pass(Duration.ofMinutes(5));
            assertHenchmen(6);
        }

        @Test
        void henchmen_shouldAppearLikeSummonedOnes_eachAtItsPlace() {
            beginTheFight();

            play.pass(Duration.ofSeconds(60));

            for (Location place : List.of(
                    new Location(153_622, 149_699, -12_131, 56_890),
                    new Location(153_609, 149_622, -12_131, 64_023),
                    new Location(153_606, 149_428, -12_131, 64_541),
                    new Location(153_601, 149_534, -12_131, 64_901),
                    new Location(153_620, 149_354, -12_131, 1_164),
                    new Location(153_637, 149_776, -12_131, 61_733),
                    new Location(153_638, 149_292, -12_131, 64_071),
                    new Location(153_647, 149_857, -12_131, 59_402),
                    new Location(153_661, 149_227, -12_131, 65_275))) {
                verify(stage.spawns()).spawn(HENCHMAN, place, run.getId(), false, true);
            }
        }

        @Test
        void henchmen_shouldStayAway_onceKechiIsDead() {
            final Attackable kechi = beginTheFight();
            play.pass(Duration.ofSeconds(60));

            stage.kill(leader, kechi);
            play.pass(Duration.ofMinutes(10));

            assertHenchmen(1);
        }

        @Test
        void kill_shouldEndTheWay_withTheRedCrystal() {
            final Attackable kechi = comeToKechi();

            stage.kill(leader, kechi);

            verify(caverns)
                    .slain(
                            any(),
                            eq(new Kill(leader, kechi, false)),
                            eq(RED_CRYSTAL),
                            eq(new Location(154_077, 149_527, -12_159)));
        }
    }
}
