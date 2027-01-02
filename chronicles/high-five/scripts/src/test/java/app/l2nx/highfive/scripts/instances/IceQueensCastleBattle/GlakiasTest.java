/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.IceQueensCastleBattle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;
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
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class GlakiasTest {
    private static final int HARD = 144;
    private static final int GLAKIAS = 25_700;
    private static final int LEADERS_ROAR = 6_294;
    private static final int RUSH = 6_296;
    private static final int CANCEL_TARGET = 4_618;
    private static final int MISS = 9_999;
    private static final Duration DEAF = Duration.ofSeconds(5);
    private static final Duration A_MOMENT = Duration.ofMillis(100);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private record Spell(int skillId, Creature target) {}

    private final ManualGameClock time = new ManualGameClock(WorldLoopExtension.WALL_START, ZoneOffset.UTC);
    private final Dice dice = new Dice();
    private final IceHall hall = mock(IceHall.class);
    private final Neighbours neighbours = mock(Neighbours.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Speech speech = mock(Speech.class);
    private final List<Spell> cast = new ArrayList<>();
    private final List<ViewEvent> told = new ArrayList<>();
    private final List<AutoCloseable> bindings = new ArrayList<>();
    private DungeonStage stage;
    private ScriptPlay play;
    private CastleRuns runs;
    private Glakias script;
    private Player hero;
    private Player hated;
    private Attackable glakias;

    private static final class Dice implements RandomGenerator {
        /** For the rows of a blow; each is missed when the test names no more. */
        private final Deque<Integer> rolls = new ArrayDeque<>();

        private int ofTwo = 1;
        private int ofFour = 3;
        private boolean lowest;

        @Override
        public int nextInt(int bound) {
            return switch (bound) {
                case 2 -> ofTwo;
                case 4 -> ofFour;
                case 10_000 -> rolls.isEmpty() ? MISS : rolls.remove();
                default -> throw new IllegalStateException("No chance is out of " + bound);
            };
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
            script.register(on);
        }
    }

    @BeforeEach
    void setUp() {
        bind(FixedClockBinding.bind(time, () -> dice));
        final MockedStatic<Replication> replication = bind(mockStatic(Replication.class));
        replication
                .when(() -> Replication.tell(any(Iterable.class), any(ViewEvent.class)))
                .then(call -> told.add(call.getArgument(1)));
        stage = bind(new DungeonStage());
        runs = new CastleRuns(new Reflections());
        script = new Glakias(runs, hall, ScriptPlay.timers(), neighbours, ai, casting, speech);
        play = stage.play(new Battle());
        when(casting.canCast(any(), any())).thenReturn(true);
        doAnswer(call -> cast.add(new Spell(call.<SkillHolder>getArgument(2).getSkillId(), call.getArgument(1))))
                .when(casting)
                .cast(any(), any(), any());

        hero = stage.player("Hero");
        hated = stage.player("Hated");
        final ReflectionScope<Object> entrance = new Reflections().of(HARD, Object.class, Object::new);
        WorldLoopExtension.runInPass(() -> entrance.enter(hero, new Location(1, 2, 3)));
        glakias = stage.bring(GLAKIAS, stage.dungeon().getId());
        WorldLoopExtension.runInPass(() -> runs.of(glakias).beginAct(runs.timers(glakias)));
        life(1_000);
        when(ai.enemyOf(glakias)).thenReturn(hated);
        WorldLoopExtension.runInPass(() -> script.appear(glakias));
    }

    private <T extends AutoCloseable> T bind(T binding) {
        bindings.add(binding);
        return binding;
    }

    @AfterEach
    void tearDown() throws Exception {
        for (AutoCloseable binding : bindings.reversed()) {
            binding.close();
        }
    }

    private void life(int of1000) {
        when(glakias.getMaxHp()).thenReturn(1_000);
        when(glakias.getCurrentHp()).thenReturn((double) of1000);
    }

    private void pass(Duration duration) {
        time.advance(duration);
        stage.pass(duration);
    }

    private void strike(Integer... rolls) {
        dice.rolls.addAll(List.of(rolls));
        play.attack(hero, glakias, false);
        assertThat(dice.rolls).isEmpty();
    }

    /** His timers begin with this blow, which is not answered itself. */
    private void begin() {
        pass(DEAF);
        strike();
    }

    private long casts(int skillId) {
        return cast.stream().filter(spell -> spell.skillId() == skillId).count();
    }

    @Nested
    class TheFirstSeconds {
        @Test
        void blow_shouldNotBeAnswered() {
            pass(DEAF.minus(A_MOMENT));
            play.attack(hero, glakias, false);
            pass(Duration.ofMinutes(2));

            assertThat(cast).isEmpty();
            verifyNoInteractions(speech);
        }

        @Test
        void blow_shouldBeAnswered_whenHeIsNearlyDead() {
            life(19);

            strike();

            assertThat(cast).containsExactly(new Spell(CANCEL_TARGET, hero));
        }
    }

    @Nested
    class HisTimers {
        @ParameterizedTest(name = "as early as he can: {0}")
        @CsvSource({"true, 5", "false, 30"})
        void roar_shouldComeOnce(boolean earliest, int seconds) {
            dice.lowest = earliest;
            begin();

            pass(Duration.ofSeconds(seconds).minus(A_MOMENT));
            assertThat(casts(LEADERS_ROAR)).isZero();
            pass(A_MOMENT);
            assertThat(cast).contains(new Spell(LEADERS_ROAR, glakias));
            pass(Duration.ofMinutes(5));

            assertThat(casts(LEADERS_ROAR)).isEqualTo(1);
        }

        @Test
        void roar_shouldBeTriedAgain_untilItIsCast() {
            begin();
            when(casting.canCast(any(), any())).thenReturn(false);
            pass(Duration.ofSeconds(30));
            when(casting.canCast(any(), any())).thenReturn(true);
            when(glakias.isCastingNow()).thenReturn(true);
            pass(Duration.ofSeconds(30));
            assertThat(casts(LEADERS_ROAR)).isZero();
            when(glakias.isCastingNow()).thenReturn(false);

            pass(Duration.ofSeconds(30));

            assertThat(casts(LEADERS_ROAR)).isEqualTo(1);
        }

        /** Who has wounded him before keeps the share of the drop and the experience. */
        @ParameterizedTest(name = "as little as he can: {0}")
        @CsvSource({"true, 10000", "false, 20000"})
        void hate_shouldBeDrawnAnew_whileTheDamageStays(boolean least, int hate) {
            doAnswer(call -> {
                        List.of(hero, hated).forEach(call.<Consumer<Player>>getArgument(3));
                        return null;
                    })
                    .when(neighbours)
                    .forEach(eq(glakias), eq(1_000), eq(Player.class), any());
            begin();
            dice.lowest = least;
            pass(Duration.ofSeconds(25).minus(A_MOMENT));
            verify(ai, never()).forgetHate(any());

            pass(A_MOMENT);

            final InOrder order = inOrder(ai);
            order.verify(ai).forgetHate(glakias);
            order.verify(ai).hate(glakias, hero, hate);
            order.verify(ai).hate(glakias, hated, hate);
            verify(ai, never()).giveUp(any());
            pass(Duration.ofSeconds(25));
            verify(ai, times(2)).forgetHate(glakias);
        }

        @Test
        void rush_shouldComeAfterFiveSeconds_andThenEveryTen() {
            dice.ofTwo = 0;
            begin();

            pass(Duration.ofSeconds(5).minus(A_MOMENT));
            assertThat(casts(RUSH)).isZero();
            pass(A_MOMENT);
            assertThat(cast).containsExactly(new Spell(RUSH, hated));
            pass(Duration.ofSeconds(10));

            assertThat(casts(RUSH)).isEqualTo(2);
        }

        @ParameterizedTest(name = "{0} of 2, casting: {1}, dead: {2}, at {3}")
        @CsvSource({
            "0, false, false, 999, 1",
            "1, false, false, 999, 0",
            "0, true, false, 999, 0",
            "0, false, true, 999, 0",
            "0, false, false, 1000, 0"
        })
        void rush_shouldComeOnlyAtSomebodyAliveAndNear(
                int drawn, boolean isCasting, boolean isDead, int distance, int casts) {
            begin();
            dice.ofTwo = drawn;
            when(glakias.isCastingNow()).thenReturn(isCasting);
            when(hated.isDead()).thenReturn(isDead);
            when(glakias.calculateDistance3D(hated)).thenReturn((double) distance);

            pass(Duration.ofSeconds(5));

            assertThat(casts(RUSH)).isEqualTo(casts);
        }

        @Test
        void rush_shouldNotCome_whenHeHatesNobody() {
            begin();
            dice.ofTwo = 0;
            when(ai.enemyOf(glakias)).thenReturn(null);

            pass(Duration.ofSeconds(5));

            assertThat(casts(RUSH)).isZero();
        }

        @ParameterizedTest(name = "{1}")
        @CsvSource({
            "0, ARCHER_GIVE_YOUR_BREATH_FOR_THE_INTRUDER, 0",
            "1, MY_KNIGHTS_SHOW_YOUR_LOYALTY, 0",
            "2, I_CAN_TAKE_IT_NO_LONGER, 0",
            "3, ARCHER_HEED_MY_CALL, 3"
        })
        void shout_shouldComeOnce(int drawn, NpcStringId line, int breaths) {
            dice.ofFour = drawn;
            begin();

            pass(Duration.ofMinutes(1).minus(A_MOMENT));
            verifyNoInteractions(speech);
            pass(A_MOMENT);
            pass(Duration.ofMinutes(2));

            verify(speech).sayInShoutChat(glakias, line);
            assertThat(told)
                    .containsExactly(ScreenLineShown.of(
                            NpcStringId.THE_SPACE_FEELS_LIKE_ITS_GRADUALLY_STARTING_TO_SHAKE, Duration.ofSeconds(6)));
            verify(hall, times(breaths)).callABreath(glakias, hated);
        }

        @Test
        void breaths_shouldComeAlso_whenHeHatesNobody() {
            dice.ofFour = 3;
            when(ai.enemyOf(glakias)).thenReturn(null);
            begin();

            pass(Duration.ofMinutes(1));

            verify(hall, times(3)).callABreath(glakias, null);
        }

        @ParameterizedTest(name = "dead: {0}")
        @CsvSource({"true", "false"})
        void shout_shouldNotCome_whenHeIsDoneOrDead(boolean isDead) {
            dice.ofFour = 3;
            begin();
            if (isDead) {
                when(glakias.isDead()).thenReturn(true);
            } else {
                life(19);
                strike();
            }

            pass(Duration.ofMinutes(1));

            verifyNoInteractions(speech);
            verify(hall, never()).callABreath(any(), any());
        }

        @Test
        void shout_shouldNotCome_whenTheActIsOver() {
            dice.ofFour = 3;
            begin();
            WorldLoopExtension.runInPass(() -> runs.of(glakias).endAct());

            pass(Duration.ofMinutes(1));

            verifyNoInteractions(speech);
            verify(hall, never()).callABreath(any(), any());
        }
    }

    @Nested
    class ABlow {
        @BeforeEach
        void startHisTimers() {
            begin();
            when(glakias.calculateDistance3D(hero)).thenReturn(5_000.0);
        }

        @ParameterizedTest(name = "rolls {0} {1} {2}")
        @CsvSource({"2499, , , 6293", "2500, 1499, , 6295", "2500, 1500, 1499, 6297", "2500, 1500, 1500, "})
        void answer_shouldBeTheFirstRowWhoseRollHits(Integer first, Integer second, Integer third, Integer skillId) {
            strike(Stream.of(first, second, third).filter(Objects::nonNull).toArray(Integer[]::new));

            assertThat(cast).isEqualTo(skillId == null ? List.of() : List.of(new Spell(skillId, hated)));
        }

        @Test
        void answer_shouldMeetWhoStruck_oneTimeInFourOrInTwo_howeverFarAway() {
            dice.ofFour = 0;
            strike(0);
            dice.ofTwo = 0;
            strike(MISS, 0);
            strike(MISS, MISS, 0);

            assertThat(cast).containsExactly(new Spell(6_293, hero), new Spell(6_295, hero), new Spell(6_297, hero));
        }

        @ParameterizedTest(name = "dead: {0}, at {1}")
        @CsvSource({"false, 999, 1", "false, 1000, 0", "true, 999, 0"})
        void answer_shouldMeetWhomHeHates_onlyAliveAndNear(boolean isDead, int distance, int casts) {
            when(hated.isDead()).thenReturn(isDead);
            when(glakias.calculateDistance3D(hated)).thenReturn((double) distance);

            strike(MISS, 0);

            assertThat(cast).hasSize(casts);
        }

        @ParameterizedTest(name = "ready: {0}, casting: {1}")
        @CsvSource({"false, false", "true, true"})
        void answer_shouldBeSpent_whenHeCannotCast(boolean ready, boolean isCasting) {
            when(casting.canCast(any(), any())).thenReturn(ready);
            when(glakias.isCastingNow()).thenReturn(isCasting);

            strike(0);

            assertThat(cast).isEmpty();
        }

        @Test
        void nearlyDead_shouldOnlyMakeThePlayerLoseTheTarget() {
            life(20);
            strike();
            assertThat(cast).isEmpty();

            life(19);
            strike();
            strike();
            assertThat(cast).containsExactly(new Spell(CANCEL_TARGET, hero), new Spell(CANCEL_TARGET, hero));

            life(1_000);
            play.attack(hero, glakias, false);
            assertThat(cast).hasSize(2);
        }

        @Test
        void lastBlow_shouldNotBeAnswered() {
            life(0);
            when(glakias.isDead()).thenReturn(true);

            strike();

            assertThat(cast).isEmpty();
        }
    }

    @Test
    void glakiasOutsideOfTheCastle_shouldNotAnswer() {
        final Attackable stray = play.npc(GLAKIAS);
        when(stray.getMaxHp()).thenReturn(1_000);

        play.attack(hero, stray, false);

        verify(casting, never()).cast(any(), any(), any());
        verify(hall, never()).callABreath(any(), any());
        assertThat(stray.getInstanceId()).isNotEqualTo(glakias.getInstanceId());
    }
}
