/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.events.WatermelonNinja;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.event.EventRegistration;
import app.l2nx.highfive.event.Events;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.events.RunningEvent;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class WatermelonNinjaTest {
    private static final int BUZZ = 31860;
    private static final int SEED = 13271;
    private static final int NECTAR = 2005;
    private static final int CHRONO_CITHARA = 4202;
    private static final int LONG_SWORD = 2;
    private static final int SHORTEST_LIST_OF_PRIZES = 14;

    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Death death = mock(Death.class);
    private final Spawns spawns = mock(Spawns.class);
    private final Drops drops = mock(Drops.class);
    private final Speech speech = mock(Speech.class);
    /** The next rolls of a hundred; then each is 99, which nothing hits. Of the lines the first one is said. */
    private final Deque<Integer> rolls = new ArrayDeque<>();

    private final Npc grown = mock(Npc.class);
    /** Where the search through the prizes begins. */
    private int start;

    private FixedClockBinding clock;
    private MockedStatic<Health> health;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        final RandomGenerator dice = new RandomGenerator() {
            @Override
            public long nextLong() {
                return 0;
            }

            @Override
            public int nextInt(int bound) {
                if (bound != 100) {
                    return bound < SHORTEST_LIST_OF_PRIZES ? 0 : start;
                }
                return rolls.isEmpty() ? 99 : rolls.remove();
            }
        };
        clock = FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice);
        health = mockStatic(Health.class);
        play = play(RunningEvent.since(Instant.EPOCH));
        player = play.player();
        when(spawns.spawn(anyInt(), any())).thenReturn(grown);
    }

    private ScriptPlay play(Events events) {
        return new ScriptPlay(
                new WatermelonNinja(events, movements, ai, death, spawns, drops, speech, ScriptPlay.timers()));
    }

    @AfterEach
    void tearDown() {
        play.close();
        health.close();
        clock.close();
    }

    @Test
    void buzz_shouldOpenHisPages() {
        play.firstTalk(player, play.npc(BUZZ));
        play.click(player, BUZZ, "31860-1.htm");

        assertThat(play.pagesOf(player)).containsExactly("31860.htm", "31860-1.htm");
    }

    /** Only Buzz asks for the event. */
    @Test
    void seed_shouldGrow_afterTheEndOfTheEvent() {
        play.close();
        final Events events = mock(Events.class);
        final EventRegistration over = mock(EventRegistration.class);
        when(events.define(any())).thenAnswer(call -> {
            final ScriptRegistration on = call.getArgument(0);
            when(over.npc(BUZZ)).thenAnswer(_ -> on.npcWhen(_ -> false, BUZZ));
            return over;
        });
        play = play(events);
        player = play.player();

        play.firstTalk(player, play.npc(BUZZ));
        pour(play.npc(SEED), 4);

        assertThat(play.pagesOf(player)).isEmpty();
        verify(spawns).spawn(eq(13274), any());
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({
        "13271, WHAT_S_THIS_WHY_AM_I_BEING_DISTURBED",
        "13275, WHAT_S_THIS_WHY_AM_I_BEING_DISTURBED",
        "13272, I_FEEL_DIFFERENT",
        "13273, I_FEEL_DIFFERENT",
        "13274, I_FEEL_DIFFERENT",
        "13276, I_FEEL_DIFFERENT",
        "13277, I_FEEL_DIFFERENT",
        "13278, I_FEEL_DIFFERENT"
    })
    void melon_shouldStandThereUnhurt(int npcId, NpcStringId line) {
        final Npc melon = play.npc(npcId);

        play.spawn(melon);

        verify(movements).immobilize(melon);
        verify(ai).pause(melon);
        verify(death).prevent(melon);
        verify(speech).say(melon, line);
    }

    @Nested
    class TheNectar {
        @ParameterizedTest(name = "{0}, roll {1}: {2}")
        @CsvSource({
            "13271, 0, 13274",
            "13271, 4, 13274",
            "13271, 5, 13273",
            "13271, 9, 13273",
            "13271, 10, 13272",
            "13271, 29, 13272",
            "13271, 30, 0",
            "13275, 4, 13278",
            "13275, 5, 13277",
            "13275, 9, 13277",
            "13275, 10, 13276",
            "13275, 29, 13276",
            "13275, 30, 0"
        })
        void seed_shouldGrow_byTheRoll(int seedId, int roll, int melonId) {
            final Npc seed = play.npc(seedId);
            final Location place = new Location(1, 2, 3, 4);
            when(seed.getLocation()).thenReturn(place);

            pour(seed, roll);

            if (melonId == 0) {
                verify(spawns, never()).spawn(anyInt(), any());
                verify(spawns, never()).despawn(any());
                verify(player, never()).tell(any(SoundPlayed.class));
            } else {
                verify(spawns).spawn(melonId, place);
                verify(spawns).despawn(seed);
                verify(player).tell(new SoundPlayed("ItemSound3.sys_sow_success"));
            }
        }

        @ParameterizedTest(name = "a roll of {0} brings one that stays {1} s")
        @CsvSource({"4, 90", "9, 180", "29, 180"})
        void melon_shouldVanish(int roll, int seconds) {
            pour(play.npc(SEED), roll);

            play.pass(Duration.ofSeconds(seconds - 1L));
            verify(spawns, never()).despawn(grown);
            play.pass(Duration.ofSeconds(1));

            verify(spawns).despawn(grown);
        }

        @Test
        void seed_shouldThank_onlyForNectarOfItsOwn() {
            final Npc seed = play.npc(SEED);
            final Npc another = play.npc(SEED);

            when(player.getTarget()).thenReturn(another);
            rolls.add(0);
            play.cast(player, seed, skill(NECTAR));
            when(player.getTarget()).thenReturn(seed);
            rolls.add(0);
            play.cast(player, seed, skill(1));
            verify(speech, never()).say(any(), any(NpcStringId.class));

            rolls.clear();
            rolls.add(79);
            play.cast(player, seed, skill(NECTAR));
            rolls.add(80);
            play.cast(player, seed, skill(NECTAR));

            verify(speech).say(seed, NpcStringId.KEEP_IT_COMING);
            verify(spawns, never()).spawn(anyInt(), any());
        }
    }

    @Nested
    class TheBlow {
        @ParameterizedTest
        @ValueSource(ints = {13271, 13275})
        void seed_shouldOnlyComplain(int seedId) {
            final Attackable seed = play.npc(seedId);

            strike(seed, CHRONO_CITHARA, 100, false, 79);
            strike(seed, CHRONO_CITHARA, 100, false, 80);

            verify(speech).say(seed, NpcStringId.WHY_ARE_YOU_HITTING_ME_OUCH_STOP_IT_GIVE_ME_NECTAR);
            assertNoHarm();
        }

        @ParameterizedTest
        @ValueSource(ints = {13274, 13276, 13277, 13278})
        void instrument_shouldOpenIt_andNeverLeaveItToOtherWeapons(int melonId) {
            final Attackable melon = play.npc(melonId);

            strike(melon, CHRONO_CITHARA, 31, false, 79);
            health.verify(() -> Health.setHp(melon, 1));
            verify(death, never()).kill(any(), any());

            strike(melon, CHRONO_CITHARA, 30.5, false, 80);
            verify(death).kill(melon, player);
            verify(death, never()).allow(any());
            verify(speech).say(melon, NpcStringId.THE_END_IS_NEAR);
        }

        @ParameterizedTest
        @ValueSource(ints = {4202, 5133, 5817, 7058, 8350})
        void instruments_shouldAllCount(int weapon) {
            strike(play.npc(13274), weapon, 1, false, 99);

            verify(death).kill(any(), eq(player));
        }

        @ParameterizedTest(name = "{0} by weapon {1}, by a servitor {2}")
        @CsvSource({
            "13274, 2, false",
            "13276, 2, false",
            "13277, 2, false",
            "13278, 2, false",
            "13278, 4202, true",
            "13278, 0, false"
        })
        void otherWeapon_shouldDoNothingToIt(int melonId, int weapon, boolean byServitor) {
            final Attackable melon = play.npc(melonId);

            strike(melon, weapon, 1, byServitor, 0);

            verify(speech).say(melon, NpcStringId.YOU_CAN_T_HURT_ME_LIKE_THAT);
            assertNoHarm();
        }

        @ParameterizedTest(name = "{0}, by a servitor {1}")
        @CsvSource({"13272, false", "13273, false", "13272, true"})
        void anyWeapon_shouldOpenASmallOne(int melonId, boolean byServitor) {
            final Attackable melon = play.npc(melonId);

            strike(melon, LONG_SWORD, 39, byServitor, 79);
            verify(death).allow(melon);
            health.verify(() -> Health.setHp(melon, 9));
            strike(melon, LONG_SWORD, 9, byServitor, 80);

            health.verify(() -> Health.setHp(melon, 1));
            verify(speech).say(melon, NpcStringId.THE_END_IS_NEAR);
        }

        @Test
        void bareHands_shouldNotOpenASmallOne() {
            final Attackable melon = play.npc(13272);

            strike(melon, 0, 29, false, 0);

            health.verify(() -> Health.setHp(melon, 1));
            verify(speech).say(melon, NpcStringId.YOU_CAN_T_HURT_ME_LIKE_THAT);
            verifyNoInteractions(death);
        }

        private void assertNoHarm() {
            health.verify(() -> Health.setHp(any(), anyDouble()), never());
            verifyNoInteractions(death);
        }

        /** @param weaponId 0 for none */
        private void strike(Attackable melon, int weaponId, double hp, boolean byServitor, int roll) {
            final Weapon weapon = mock(Weapon.class);
            when(weapon.getId()).thenReturn(weaponId);
            when(player.getActiveWeaponItem()).thenReturn(weaponId == 0 ? null : weapon);
            when(melon.getCurrentHp()).thenReturn(hp);
            rolls.clear();
            rolls.add(roll);
            play.attack(player, melon, byServitor);
        }
    }

    @Nested
    class ThePrize {
        /** The first and the last thing of each list, and how many it holds. */
        @ParameterizedTest(name = "{0}: {2} things from {1} to {3}")
        @CsvSource({
            "13272, 1539, 70, 14, 2034, 50",
            "13273, 1539, 70, 36, 2298, 50",
            "13274, 160, 5, 26, 1886, 50",
            "13276, 187, 20, 21, 1887, 50",
            "13277, 5592, 60, 46, 2333, 50",
            "13278, 5286, 5, 30, 951, 40"
        })
        void prize_shouldBeTheFirstThatHits_roundTheWholeList(
                int melonId, int first, int firstPercent, int size, int last, int lastPercent) {
            final Attackable melon = play.npc(melonId);

            start = 0;
            rolls.add(firstPercent - 1);
            play.kill(player, melon);
            assertOnlyPrize(melon, first);

            start = size - 1;
            rolls.add(lastPercent - 1);
            play.kill(player, melon);
            assertOnlyPrize(melon, last);

            // The last one misses, and the first one comes after it.
            rolls.add(lastPercent);
            rolls.add(firstPercent - 1);
            play.kill(player, melon);
            assertOnlyPrize(melon, first);
        }

        @Test
        void prize_shouldNotCome_whenNothingHits() {
            final Attackable melon = play.npc(13278);

            play.kill(player, melon);

            verifyNoInteractions(drops);
            verify(speech).say(melon, NpcStringId.YOU_GOT_ME);
        }

        private void assertOnlyPrize(Npc melon, int itemId) {
            verify(drops).drop(melon, player, itemId, 1);
            verify(drops).drop(any(), any(), anyInt(), anyLong());
            clearInvocations(drops);
        }
    }

    /** The line is left out; the player has the seed as the target. */
    private void pour(Npc seed, int roll) {
        when(player.getTarget()).thenReturn(seed);
        rolls.add(99);
        rolls.add(roll);
        play.cast(player, seed, skill(NECTAR));
    }

    private static Skill skill(int id) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(id);
        return skill;
    }
}
