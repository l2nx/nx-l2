/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.IceQueensCastleBattle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSkillFinished;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.instances.IceQueensCastleBattle.Run.Stage;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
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

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class IceHallTest {
    private static final int EASY = 139;
    private static final int HARD = 144;
    private static final int SIRRA = 32_762;
    private static final int KNIGHT = 18_855;
    private static final int HARD_KNIGHT = 18_856;
    private static final int GLACIER = 18_853;
    private static final int BREATH = 18_854;

    private static final int COLD_MANAS_FRAGMENT = 6_301;
    private static final int ICE_STORM = 6_299;
    private static final int SELF_DESTRUCTION = 6_300;

    private static final int FLOOR_OF_THE_STATUES = -11_168;
    private static final int GALLERY_OF_THE_STATUES = -10_960;
    private static final Location FIRST_STATUE = new Location(113_845, -116_091, FLOOR_OF_THE_STATUES, 8_264);
    /** A thousand from the middle of the hall, the farthest corner. */
    private static final Location CORNER = new Location(115_730, -113_805, -11_200);

    private static final Duration A_MOMENT = Duration.ofMillis(100);
    private static final Duration A_SECOND = Duration.ofSeconds(1);
    private static final Duration UNTIL_THE_GLACIER_STANDS = Duration.ofMillis(1_400);
    private static final Duration UNTIL_IT_CASTS = Duration.ofSeconds(20);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private record Came(int npcId, Location place) {}

    private final ManualGameClock time = new ManualGameClock(WorldLoopExtension.WALL_START, ZoneOffset.UTC);
    private final Dice dice = new Dice();
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Death death = mock(Death.class);
    private final Scenes scenes = mock(Scenes.class);
    private final Map<Npc, Integer> looks = new HashMap<>();
    private final Set<Npc> asleep = new HashSet<>();
    private final Set<Npc> fixed = new HashSet<>();
    private final List<Came> came = new ArrayList<>();
    private final List<AutoCloseable> bindings = new ArrayList<>();
    /** What the arrival of each monster takes, of a clock that stands still otherwise. */
    private Duration arrival = Duration.ZERO;

    private long nanos;
    private DungeonStage stage;
    private ScriptPlay play;
    private CastleRuns runs;
    private IceHall hall;
    private Player hero;
    private Player mate;
    private Npc sirra;

    /** The highest number each time, unless the test says what comes up under this bound. */
    private static final class Dice implements RandomGenerator {
        private final Map<Integer, Integer> next = new HashMap<>();
        private boolean lowest;

        @Override
        public int nextInt(int bound) {
            return next.getOrDefault(bound, bound - 1);
        }

        @Override
        public int nextInt(int from, int bound) {
            return lowest ? from : bound - 1;
        }

        @Override
        public long nextLong() {
            throw new IllegalStateException("No number without a bound");
        }
    }

    private final class Battle implements Script {
        @Override
        public void register(ScriptRegistration on) {
            hall.register(on);
        }
    }

    @BeforeEach
    void setUp() {
        bind(FixedClockBinding.bind(time, () -> dice));
        final MassWork previous = MassWork.swap(new MassWork(() -> nanos));
        bind(() -> MassWork.swap(previous));
        stage = bind(new DungeonStage());
        runs = new CastleRuns(new Reflections());
        hall = new IceHall(runs, ScriptPlay.timers(), stage.spawns(), movements, ai, casting, death, scenes);
        play = stage.play(new Battle());
        doAnswer(call -> {
                    nanos += arrival.toNanos();
                    came.add(new Came(call.getArgument(0), call.getArgument(1)));
                    return stand(stage.bring(call.getArgument(0), call.getArgument(2)), call.getArgument(1));
                })
                .when(stage.spawns())
                .spawn(anyInt(), any(), anyInt());
        when(stage.spawns().spawn(anyInt(), any(), anyInt(), eq(true), eq(false)))
                .thenAnswer(call -> stand(stage.bring(call.getArgument(0), call.getArgument(2)), call.getArgument(1)));
        when(casting.canCast(any(), any())).thenReturn(true);
        doAnswer(call -> looks.put(call.getArgument(0), call.getArgument(1)))
                .when(scenes)
                .changeLook(any(), anyInt());
        doAnswer(call -> asleep.add(call.getArgument(0))).when(ai).pause(any());
        doAnswer(call -> asleep.remove(call.<Npc>getArgument(0))).when(ai).resume(any());
        doAnswer(call -> fixed.add(call.getArgument(0))).when(movements).immobilize(any());
        doAnswer(call -> fixed.remove(call.<Npc>getArgument(0))).when(movements).letGo(any());
        doAnswer(call -> {
                    call.<Iterable<Npc>>getArgument(0).forEach(IceHallTest::markDead);
                    return null;
                })
                .when(death)
                .killEach(any());
        doAnswer(call -> markDead(call.getArgument(0))).when(death).kill(any(), any());
    }

    private static Object markDead(Npc npc) {
        when(npc.isDead()).thenReturn(true);
        return null;
    }

    private <T extends AutoCloseable> T bind(T binding) {
        bindings.add(binding);
        return binding;
    }

    private Attackable stand(Attackable npc, Location place) {
        when(npc.getLocation()).thenReturn(place);
        when(npc.isCoreAIDisabled()).thenAnswer(_ -> asleep.contains(npc));
        life(npc, 1_000);
        return npc;
    }

    private static void life(Attackable npc, int of1000) {
        when(npc.getMaxHp()).thenReturn(1_000);
        when(npc.getCurrentHp()).thenReturn((double) of1000);
    }

    @AfterEach
    void tearDown() throws Exception {
        for (AutoCloseable binding : bindings.reversed()) {
            binding.close();
        }
    }

    private void pass(Duration duration) {
        time.advance(duration);
        stage.pass(duration);
    }

    private void enter(int template) {
        hero = stage.player("Hero of " + template);
        final ReflectionScope<Object> entrance = new Reflections().of(template, Object.class, Object::new);
        WorldLoopExtension.runInPass(() -> entrance.enter(hero, CORNER));
        final int run = stage.dungeon().getId();
        mate = stage.player("Mate of " + template);
        stage.put(mate, run);
        sirra = stage.bring(SIRRA, run);
    }

    private void beginTheAct(Stage now) {
        WorldLoopExtension.runInPass(() -> {
            final Run run = runs.of(sirra);
            run.stage = now;
            run.beginAct(runs.timers(sirra));
            hall.begin(sirra);
        });
        pass(A_MOMENT);
    }

    private void act(int template, Stage now) {
        enter(template);
        beginTheAct(now);
    }

    private void endTheAct() {
        WorldLoopExtension.runInPass(() -> {
            assertThat(runs.of(sirra).endAct()).isTrue();
            hall.clear(sirra);
        });
    }

    private long alive(int... npcIds) {
        return stage.npcs(npcIds).filter(npc -> !npc.isDead()).count();
    }

    private Attackable first(int npcId) {
        return stage.npcs(npcId).findFirst().orElseThrow();
    }

    private static SkillHolder skillOf(int id) {
        return argThat(holder -> (holder != null) && (holder.getSkillId() == id));
    }

    private void verifyCast(Npc caster, Creature target, int skillId, int count) {
        verify(casting, times(count)).cast(eq(caster), eq(target), skillOf(skillId));
    }

    /** The cast of the glacier that has reached the player. */
    private void reach(Npc glacier, Player player) {
        final Skill fragment = mock(Skill.class);
        when(fragment.getId()).thenReturn(COLD_MANAS_FRAGMENT);
        final OnNpcSkillFinished finished = OnNpcSkillFinished.builder()
                .caster(glacier)
                .skill(fragment)
                .target(player)
                .build();
        WorldLoopExtension.runInPass(() -> glacier.getTemplate()
                .getListeners(EventType.ON_NPC_SKILL_FINISHED)
                .forEach(listener -> listener.executeEvent(finished, null)));
    }

    @Nested
    class TheBeginOfAnAct {
        @ParameterizedTest(name = "template {0}, {1}")
        @CsvSource({
            "139, THRONE, 18855, 8, 1",
            "144, THRONE, 18856, 8, 1",
            "139, KNIGHTS, 18855, 8, 2",
            "144, KNIGHTS, 18856, 8, 2",
            "139, HERSELF, 18855, 16, 4",
            "144, HERSELF, 18856, 16, 4"
        })
        void monsters_shouldComeInTheirOrder(int template, Stage now, int knight, int statues, int glaciers) {
            act(template, now);

            final List<Integer> expected = new ArrayList<>(Collections.nCopies(statues + 3, knight));
            expected.addAll(Collections.nCopies(glaciers, GLACIER));
            assertThat(came).extracting(Came::npcId).isEqualTo(expected);
            assertThat(came.getFirst().place()).isEqualTo(FIRST_STATUE);
            assertThat(came.subList(0, 8)).allMatch(one -> one.place().getZ() == FLOOR_OF_THE_STATUES);
            assertThat(came.subList(8, statues)).allMatch(one -> one.place().getZ() == GALLERY_OF_THE_STATUES);
            assertThat(came.subList(statues, statues + 3))
                    .extracting(Came::place)
                    .containsExactly(
                            new Location(114_502, -115_315, -11_205, 15_451),
                            new Location(114_937, -115_323, -11_205, 18_106),
                            new Location(114_722, -115_185, -11_205, 16_437));
            assertThat(came.subList(0, statues)).doesNotHaveDuplicates();
            assertThat(came.getLast().place()).isEqualTo(CORNER);
        }

        @Test
        void monsters_shouldStandInIce_andOnlyThoseOfTheMiddleBeFree() {
            act(EASY, Stage.THRONE);

            assertThat(looks)
                    .hasSize(12)
                    .allSatisfy((_, look) -> assertThat(look).isEqualTo(1));
            assertThat(asleep).hasSize(12);
            assertThat(fixed).hasSize(9);
            verify(stage.spawns()).moveSpawnPoint(first(KNIGHT), CORNER);
            verify(stage.spawns(), times(8)).moveSpawnPoint(any(), any());
        }

        @Test
        void statuesAbove_shouldJoinLater() {
            act(HARD, Stage.KNIGHTS);

            WorldLoopExtension.runInPass(() -> hall.wakeTheStatuesAbove(sirra));
            pass(Duration.ofSeconds(5).minus(A_MOMENT));
            assertThat(came).hasSize(13);
            pass(A_MOMENT);

            assertThat(came).hasSize(21);
            assertThat(came.subList(13, 21))
                    .doesNotHaveDuplicates()
                    .allMatch(
                            one -> (one.npcId() == HARD_KNIGHT) && (one.place().getZ() == GALLERY_OF_THE_STATUES));
        }

        @Test
        void act_shouldEnd_alsoForThoseWhoHaveStillToCome() {
            arrival = Duration.ofMillis(6);
            act(EASY, Stage.HERSELF);
            final int there = came.size();
            assertThat(there).isBetween(1, 22);

            endTheAct();
            pass(Duration.ofMinutes(2));

            assertThat(came).hasSize(there);
            assertThat(alive(KNIGHT, GLACIER, BREATH)).isZero();
        }

        @Test
        void twoRuns_shouldNotDisturbEachOther() {
            act(EASY, Stage.THRONE);
            final Npc first = sirra;
            act(HARD, Stage.THRONE);

            WorldLoopExtension.runInPass(() -> {
                runs.of(first).endAct();
                hall.clear(first);
            });

            assertThat(alive(KNIGHT)).isZero();
            assertThat(alive(HARD_KNIGHT)).isEqualTo(11);
        }
    }

    @Nested
    class AKnight {
        @ParameterizedTest(name = "template {0}, the shortest sleep: {1}")
        @CsvSource({"139, true, 15, 2", "139, false, 20, 5", "144, true, 5, 2", "144, false, 10, 5"})
        void knight_shouldWakeByItself(int template, boolean shortest, int seconds, int inTheMiddle) {
            dice.lowest = shortest;
            act(template, Stage.THRONE);
            final List<Attackable> knights = stage.npcs(KNIGHT, HARD_KNIGHT).toList();
            final Attackable ofAStatue = knights.getFirst();
            final Attackable ofTheMiddle = knights.getLast();

            pass(Duration.ofSeconds(inTheMiddle).minus(A_MOMENT).minus(A_MOMENT));
            assertThat(asleep).contains(ofAStatue, ofTheMiddle);
            pass(A_MOMENT);
            assertThat(asleep).contains(ofAStatue).doesNotContain(ofTheMiddle);
            pass(Duration.ofSeconds(seconds - inTheMiddle).minus(A_MOMENT));
            assertThat(asleep).contains(ofAStatue);
            pass(A_MOMENT);

            assertThat(asleep).doesNotContain(ofAStatue);
            assertThat(fixed).doesNotContain(ofAStatue);
            assertThat(looks).containsEntry(ofAStatue, 2);
            verify(ai).attack(ofAStatue, mate);
        }

        @Test
        void knight_shouldWakeByABlow_once() {
            act(EASY, Stage.THRONE);
            final Attackable knight = first(KNIGHT);
            dice.next.put(2, 0);

            play.attack(mate, knight, false);
            play.attack(mate, knight, false);
            pass(Duration.ofSeconds(21));

            assertThat(looks).containsEntry(knight, 2);
            assertThat(fixed).doesNotContain(knight);
            verify(ai).attack(knight, hero);
            verify(ai, times(1)).resume(knight);
        }

        @ParameterizedTest(name = "template {0}, the shortest time: {1}")
        @CsvSource({"139, true, 50", "139, false, 60", "144, true, 30", "144, false, 60"})
        void knightOfAStatue_shouldBeFollowedByAnother(int template, boolean shortest, int seconds) {
            act(template, Stage.THRONE);
            dice.lowest = shortest;
            stage.kill(hero, stage.npcs(KNIGHT, HARD_KNIGHT).findFirst().orElseThrow());

            pass(Duration.ofSeconds(seconds).minus(A_MOMENT));
            assertThat(came).hasSize(12);
            pass(A_MOMENT);

            assertThat(came).hasSize(13);
            assertThat(came.getLast().place()).isEqualTo(FIRST_STATUE);
            stage.kill(hero, stage.last(template == EASY ? KNIGHT : HARD_KNIGHT));
            pass(Duration.ofMinutes(1));
            assertThat(came).hasSize(14);
            assertThat(came.getLast().place()).isEqualTo(FIRST_STATUE);
        }

        @Test
        void knightOfTheMiddle_shouldNotBeFollowed() {
            act(EASY, Stage.THRONE);

            stage.kill(hero, stage.last(KNIGHT));
            pass(Duration.ofMinutes(2));

            assertThat(came).hasSize(12);
        }

        /** The news of a death come later than the death. */
        @Test
        void knight_shouldNotReturn_whenTheActIsOver() {
            act(EASY, Stage.THRONE);
            final Attackable knight = first(KNIGHT);
            stage.dieUntold(knight);
            endTheAct();

            play.kill(hero, knight);
            pass(Duration.ofMinutes(2));

            assertThat(came).hasSize(12);
        }
    }

    @Nested
    class AGlacier {
        private Attackable glacier;

        @BeforeEach
        void stand() {
            act(EASY, Stage.THRONE);
            glacier = first(GLACIER);
        }

        @Test
        void glacier_shouldCastItsFragment_someTimeAfterItStands() {
            pass(UNTIL_THE_GLACIER_STANDS.minus(A_MOMENT).minus(A_MOMENT));
            assertThat(looks).containsEntry(glacier, 1);
            pass(A_MOMENT);
            assertThat(looks).containsEntry(glacier, 2);
            pass(UNTIL_IT_CASTS.minus(A_MOMENT));
            verifyCast(glacier, glacier, COLD_MANAS_FRAGMENT, 0);
            pass(A_MOMENT);

            verifyCast(glacier, glacier, COLD_MANAS_FRAGMENT, 1);
            life(glacier, 100);
            play.attack(hero, glacier, false);
            verifyCast(glacier, hero, COLD_MANAS_FRAGMENT, 0);
            assertThat(asleep).contains(glacier);
        }

        @Test
        void glacier_shouldCastItsFragmentSooner_whenItHasLostHalfOfItsHealth() {
            life(glacier, 500);
            play.attack(hero, glacier, false);
            verifyCast(glacier, hero, COLD_MANAS_FRAGMENT, 0);

            life(glacier, 499);
            play.attack(hero, glacier, false);
            play.attack(hero, glacier, false);
            pass(UNTIL_THE_GLACIER_STANDS);
            pass(UNTIL_IT_CASTS);

            verifyCast(glacier, hero, COLD_MANAS_FRAGMENT, 1);
            verifyCast(glacier, glacier, COLD_MANAS_FRAGMENT, 0);
        }

        @ParameterizedTest(name = "{0} of 100")
        @CsvSource({"74, 1", "75, 0"})
        void glacier_shouldBurst_andMayLeaveABreath(int drawn, int breaths) {
            dice.next.put(100, drawn);

            reach(glacier, hero);

            assertThat(alive(BREATH)).isEqualTo(breaths);
            assertThat(looks).containsEntry(glacier, 3);
            verify(death).kill(glacier, null);
            if (breaths > 0) {
                assertThat(came.getLast()).isEqualTo(new Came(BREATH, glacier.getLocation()));
                verify(ai).attack(first(BREATH), hero);
            }
        }

        @Test
        void glacier_shouldStayAsItIs_whenItsCastHasReachedNobody() {
            pass(UNTIL_THE_GLACIER_STANDS);
            pass(Duration.ofMinutes(5));

            assertThat(alive(GLACIER)).isEqualTo(1);
            assertThat(alive(BREATH)).isZero();
        }

        @ParameterizedTest(name = "the shortest time: {0}")
        @CsvSource({"true, 30", "false, 60"})
        void slainGlacier_shouldBeFollowedByAnother(boolean shortest, int seconds) {
            dice.lowest = shortest;
            stage.kill(hero, glacier);

            pass(Duration.ofSeconds(seconds).minus(A_MOMENT));
            assertThat(alive(GLACIER)).isZero();
            pass(A_MOMENT);

            assertThat(alive(GLACIER)).isEqualTo(1);
        }

        @Test
        void slainGlacier_shouldNotBeFollowed_whenTheActIsOver() {
            stage.dieUntold(glacier);
            endTheAct();

            play.kill(hero, glacier);
            pass(Duration.ofMinutes(2));

            assertThat(alive(GLACIER)).isZero();
        }
    }

    /** While one is on its way no second one is planned. */
    @Test
    void twoGlaciersSlainAtOnce_shouldBeFollowedByOne() {
        act(EASY, Stage.HERSELF);
        final List<Attackable> glaciers = stage.npcs(GLACIER).toList();

        stage.kill(hero, glaciers.get(0));
        stage.kill(hero, glaciers.get(1));
        pass(Duration.ofMinutes(1));
        pass(Duration.ofMinutes(1));
        assertThat(alive(GLACIER)).isEqualTo(3);
        stage.kill(hero, glaciers.get(2));
        pass(Duration.ofMinutes(1));

        assertThat(alive(GLACIER)).isEqualTo(3);
    }

    @Nested
    class ABreath {
        private Attackable breath;

        @BeforeEach
        void come() {
            act(EASY, Stage.THRONE);
            dice.next.put(100, 0);
            reach(first(GLACIER), hero);
            breath = first(BREATH);
            clearInvocations(casting);
        }

        @Test
        void breath_shouldStormOnce_andDestroyItself() {
            pass(UNTIL_IT_CASTS.minus(A_MOMENT));
            verifyCast(breath, breath, ICE_STORM, 0);
            pass(A_MOMENT);
            verifyCast(breath, breath, ICE_STORM, 1);
            pass(UNTIL_IT_CASTS);
            pass(UNTIL_IT_CASTS.minus(A_MOMENT));
            verifyCast(breath, breath, SELF_DESTRUCTION, 0);
            pass(A_MOMENT);

            verifyCast(breath, breath, SELF_DESTRUCTION, 1);
            verifyCast(breath, breath, ICE_STORM, 1);
        }

        @ParameterizedTest(name = "ready: {0}, casting: {1}")
        @CsvSource({"false, false", "true, true"})
        void breath_shouldNotStorm_whenItCannot(boolean ready, boolean isCasting) {
            when(casting.canCast(any(), any())).thenReturn(ready);
            when(breath.isCastingNow()).thenReturn(isCasting);

            pass(UNTIL_IT_CASTS);

            verifyCast(breath, breath, ICE_STORM, 0);
        }

        @Test
        void breath_shouldDestroyItselfSooner_whenItIsNearlyDead() {
            life(breath, 50);
            play.attack(hero, breath, false);
            pass(A_SECOND);
            verifyCast(breath, breath, SELF_DESTRUCTION, 0);

            life(breath, 49);
            play.attack(hero, breath, false);
            play.attack(hero, breath, false);
            pass(A_SECOND);
            verifyCast(breath, breath, SELF_DESTRUCTION, 1);

            pass(UNTIL_IT_CASTS);
            pass(UNTIL_IT_CASTS);
            pass(UNTIL_IT_CASTS);
            verifyCast(breath, breath, ICE_STORM, 0);
            verifyCast(breath, breath, SELF_DESTRUCTION, 1);
        }
    }

    @ParameterizedTest(name = "an enemy: {0}")
    @ValueSource(booleans = {true, false})
    void calledBreath_shouldLiveAsOneOutOfAGlacier(boolean hasAnEnemy) {
        act(HARD, Stage.GLAKIAS);

        WorldLoopExtension.runInPass(() -> hall.callABreath(sirra, hasAnEnemy ? mate : null));
        pass(UNTIL_IT_CASTS);

        final Attackable breath = first(BREATH);
        verify(ai, times(hasAnEnemy ? 1 : 0)).attack(breath, mate);
        verifyCast(breath, breath, ICE_STORM, 1);
    }

    @Nested
    class SomebodyToAttack {
        @Test
        void knight_shouldLookAgain_untilItFindsSomebody() {
            act(EASY, Stage.THRONE);
            final Attackable knight = first(KNIGHT);
            when(hero.isDead()).thenReturn(true);
            when(mate.isInvisible()).thenReturn(true);

            play.attack(hero, knight, false);
            pass(Duration.ofSeconds(10));
            verify(ai, never()).attack(eq(knight), any());
            when(hero.isDead()).thenReturn(false);
            pass(Duration.ofSeconds(10).minus(A_MOMENT));
            verify(ai, never()).attack(eq(knight), any());
            pass(A_MOMENT);

            verify(ai).attack(knight, hero);
            pass(Duration.ofSeconds(30));
            verify(ai).attack(eq(knight), any());
        }

        @Test
        void blizzard_shouldRouseWhoIsNotFighting() {
            act(EASY, Stage.THRONE);
            final List<Attackable> knights = stage.npcs(KNIGHT).toList();
            when(knights.get(0).isInCombat()).thenReturn(true);
            stage.dieUntold(knights.get(1));

            WorldLoopExtension.runInPass(() -> hall.rouse(sirra));

            verify(ai, times(10)).attack(any(), any());
            verify(ai, never()).attack(eq(knights.get(0)), any());
            verify(ai, never()).attack(eq(knights.get(1)), any());
            verify(ai).attack(eq(first(GLACIER)), any());
        }
    }

    @Test
    void knightOutsideOfTheCastle_shouldBeLeftAlone() {
        final Attackable knight = play.npc(KNIGHT);
        when(knight.isCoreAIDisabled()).thenReturn(true);

        play.attack(play.player(), knight, false);

        verifyNoInteractions(ai);
    }
}
