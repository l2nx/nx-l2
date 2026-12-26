/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.SinEater;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.SummonPlay;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SinEaterTest {
    private static final int SIN_EATER = 12_564;
    private static final int CAT = 14_111;
    private static final Duration HALF_A_MINUTE = Duration.ofSeconds(30);
    private static final Duration MINUTE = Duration.ofMinutes(1);
    private static final NpcStringId FIRST_COMPLAINT =
            NpcStringId.YAWWWWN_IT_S_SO_BORING_HERE_WE_SHOULD_GO_AND_FIND_SOME_ACTION;

    private final Speech speech = mock(Speech.class);
    private final Deque<Integer> rolls = new ArrayDeque<>();

    private FixedClockBinding clock;
    private ScriptPlay play;
    private SummonPlay summons;
    private Player owner;

    private enum Occasion {
        APPEARS,
        MINUTE,
        CLICK,
        SWING,
        DEATH
    }

    @BeforeEach
    void begin() {
        // Without a roll of the test every chance hits, and the first line of its occasion is drawn.
        final RandomGenerator dice = new RandomGenerator() {
            @Override
            public long nextLong() {
                return 0;
            }

            @Override
            public int nextInt(int bound) {
                return (bound == 100) && !rolls.isEmpty() ? rolls.remove() : 0;
            }
        };
        clock = FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice);
        play = new ScriptPlay(new SinEater(speech, ScriptPlay.timers()));
        summons = new SummonPlay(play);
        owner = play.player();
        WorldLoopExtension.runInPass(() -> Lives.begin(owner));
    }

    @AfterEach
    void end() {
        play.close();
        clock.close();
    }

    @ParameterizedTest(name = "{0}, drawn {1} and {2}: {3}")
    @CsvSource({
        "APPEARS, 99,  0, HEY_IT_SEEMS_LIKE_YOU_NEED_MY_HELP_DOESN_T_IT",
        "APPEARS, 99, 49, HEY_IT_SEEMS_LIKE_YOU_NEED_MY_HELP_DOESN_T_IT",
        "APPEARS, 99, 50, ALMOST_GOT_IT_OUCH_STOP_DAMN_THESE_BLOODY_MANACLES",
        "APPEARS, 99, 99, ALMOST_GOT_IT_OUCH_STOP_DAMN_THESE_BLOODY_MANACLES",
        "MINUTE,  29,  0, YAWWWWN_IT_S_SO_BORING_HERE_WE_SHOULD_GO_AND_FIND_SOME_ACTION",
        "MINUTE,  29, 19, YAWWWWN_IT_S_SO_BORING_HERE_WE_SHOULD_GO_AND_FIND_SOME_ACTION",
        "MINUTE,  29, 20, HEY_IF_YOU_CONTINUE_TO_WASTE_TIME_YOU_WILL_NEVER_FINISH_YOUR_PENANCE",
        "MINUTE,  29, 39, HEY_IF_YOU_CONTINUE_TO_WASTE_TIME_YOU_WILL_NEVER_FINISH_YOUR_PENANCE",
        "MINUTE,  29, 40, I_KNOW_YOU_DON_T_LIKE_ME_THE_FEELING_IS_MUTUAL",
        "MINUTE,  29, 59, I_KNOW_YOU_DON_T_LIKE_ME_THE_FEELING_IS_MUTUAL",
        "MINUTE,  29, 60, I_NEED_A_DRINK",
        "MINUTE,  29, 79, I_NEED_A_DRINK",
        "MINUTE,  29, 80, OH_THIS_IS_DRAGGING_ON_TOO_LONG_AT_THIS_RATE_I_WON_T_MAKE_IT_HOME_BEFORE_THE_SEVEN_SEALS_ARE_BROKEN",
        "MINUTE,  29, 99, OH_THIS_IS_DRAGGING_ON_TOO_LONG_AT_THIS_RATE_I_WON_T_MAKE_IT_HOME_BEFORE_THE_SEVEN_SEALS_ARE_BROKEN",
        "CLICK,    9,  0, USING_A_SPECIAL_SKILL_HERE_COULD_TRIGGER_A_BLOODBATH",
        "CLICK,    9, 24, USING_A_SPECIAL_SKILL_HERE_COULD_TRIGGER_A_BLOODBATH",
        "CLICK,    9, 25, HEY_WHAT_DO_YOU_EXPECT_OF_ME",
        "CLICK,    9, 49, HEY_WHAT_DO_YOU_EXPECT_OF_ME",
        "CLICK,    9, 50, UGGGGGH_PUSH_IT_S_NOT_COMING_OUT",
        "CLICK,    9, 74, UGGGGGH_PUSH_IT_S_NOT_COMING_OUT",
        "CLICK,    9, 75, AH_I_MISSED_THE_MARK",
        "CLICK,    9, 99, AH_I_MISSED_THE_MARK",
        "SWING,   29,  0, OH_THAT_SMARTS",
        "SWING,   29, 34, OH_THAT_SMARTS",
        "SWING,   29, 35, HEY_MASTER_PAY_ATTENTION_I_M_DYING_OVER_HERE",
        "SWING,   29, 69, HEY_MASTER_PAY_ATTENTION_I_M_DYING_OVER_HERE",
        "SWING,   29, 70, WHAT_HAVE_I_DONE_TO_DESERVE_THIS",
        "SWING,   29, 99, WHAT_HAVE_I_DONE_TO_DESERVE_THIS",
        "DEATH,   99,  0, OH_THIS_IS_JUST_GREAT_WHAT_ARE_YOU_GOING_TO_DO_NOW",
        "DEATH,   99, 29, OH_THIS_IS_JUST_GREAT_WHAT_ARE_YOU_GOING_TO_DO_NOW",
        "DEATH,   99, 30, YOU_INCONSIDERATE_MORON_CAN_T_YOU_EVEN_TAKE_CARE_OF_LITTLE_OLD_ME",
        "DEATH,   99, 69, YOU_INCONSIDERATE_MORON_CAN_T_YOU_EVEN_TAKE_CARE_OF_LITTLE_OLD_ME",
        "DEATH,   99, 70, OH_NO_THE_MAN_WHO_EATS_ONE_S_SINS_HAS_DIED_PENITENCE_IS_FURTHER_AWAY",
        "DEATH,   99, 99, OH_NO_THE_MAN_WHO_EATS_ONE_S_SINS_HAS_DIED_PENITENCE_IS_FURTHER_AWAY"
    })
    void sinEater_shouldSayTheLineOfItsPart(Occasion occasion, int chance, int part, NpcStringId expected) {
        final Summon sinEater = happens(occasion, chance, part);

        assertThat(rolls).isEmpty();
        verify(speech).sayBySummon(sinEater, expected);
        verifyNoMoreInteractions(speech);
    }

    @ParameterizedTest(name = "{0}, drawn {1}")
    @CsvSource({"MINUTE, 30", "CLICK, 10", "SWING, 30"})
    void sinEater_shouldStaySilent_whenTheChanceMisses(Occasion occasion, int chance) {
        happens(occasion, chance);

        assertThat(rolls).isEmpty();
        verifyNoInteractions(speech);
    }

    @Test
    void sinEater_shouldGrumble_minuteAfterMinute() {
        final Summon sinEater = appear();

        play.pass(MINUTE.minusSeconds(1));
        verifyNoInteractions(speech);
        play.pass(Duration.ofSeconds(1));
        verify(speech, times(1)).sayBySummon(sinEater, FIRST_COMPLAINT);
        play.pass(MINUTE);
        verify(speech, times(2)).sayBySummon(sinEater, FIRST_COMPLAINT);
    }

    @Test
    void secondSinEater_shouldGoOnWithTheMinuteOfTheFirst() {
        final Summon first = appear();
        play.pass(HALF_A_MINUTE);
        final Summon second = appear();

        play.pass(HALF_A_MINUTE);
        verify(speech, times(1)).sayBySummon(second, FIRST_COMPLAINT);
        play.pass(HALF_A_MINUTE);
        verify(speech, times(1)).sayBySummon(second, FIRST_COMPLAINT);
        verify(speech, never()).sayBySummon(first, FIRST_COMPLAINT);
    }

    @Test
    void anotherSummon_shouldStaySilent_whenItHasReplacedTheSinEater() {
        appear();
        summons.summon(owner, CAT);

        play.pass(MINUTE);
        verifyNoInteractions(speech);
        play.pass(MINUTE);
        verifyNoInteractions(speech);
    }

    @Test
    void sinEater_shouldBeginAMinuteOfItsOwn_whenItIsCalledAfterAnotherSummon() {
        appear();
        summons.summon(owner, CAT);
        play.pass(MINUTE);
        play.pass(HALF_A_MINUTE);
        final Summon next = appear();

        play.pass(MINUTE.minusSeconds(1));
        verifyNoInteractions(speech);
        play.pass(Duration.ofSeconds(1));
        verify(speech, times(1)).sayBySummon(next, FIRST_COMPLAINT);
        play.pass(MINUTE);
        verify(speech, times(2)).sayBySummon(next, FIRST_COMPLAINT);
        verifyNoMoreInteractions(speech);
    }

    @Test
    void grumbling_shouldEnd_whenTheOwnerHasNoSummon_andBeginWithTheNextSinEater() {
        appear();
        when(owner.getSummon()).thenReturn(null);
        play.pass(MINUTE);
        play.pass(HALF_A_MINUTE);
        final Summon next = appear();

        play.pass(MINUTE.minusSeconds(1));
        verifyNoInteractions(speech);
        play.pass(Duration.ofSeconds(1));
        verify(speech).sayBySummon(next, FIRST_COMPLAINT);
    }

    @Test
    void grumbling_shouldEnd_whenTheOwnerLeaves() {
        appear();
        WorldLoopExtension.runInPass(() -> Lives.end(owner));

        play.pass(MINUTE);

        verify(speech, never()).sayBySummon(any(), any());
    }

    private Summon appear() {
        final Summon sinEater = summons.summon(owner, SIN_EATER);
        summons.appear(sinEater);
        clearInvocations(speech);
        return sinEater;
    }

    private Summon happens(Occasion occasion, Integer... drawn) {
        final Summon sinEater = occasion == Occasion.MINUTE ? appear() : summons.summon(owner, SIN_EATER);
        rolls.addAll(List.of(drawn));
        switch (occasion) {
            case APPEARS -> summons.appear(sinEater);
            case MINUTE -> play.pass(MINUTE);
            case CLICK -> summons.click(sinEater);
            case SWING -> summons.swing(mock(Creature.class), sinEater);
            case DEATH -> summons.die(sinEater, mock(Creature.class));
        }
        return sinEater;
    }
}
