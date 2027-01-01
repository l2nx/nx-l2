/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.PrimevalIsle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.PartyDraw;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PrimevalIsleTest {
    // A loop per test: plants and ambushes leave their timers scheduled.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private static final int VELOCIRAPTOR = 22_196;
    private static final int PREY = 22_200;
    private static final int ORNITHOMIMUS = 22_742;
    private static final int DEINONYCHUS = 22_743;
    private static final int TYRANNOSAURUS = 22_215;
    private static final int GHOST = 22_216;
    private static final int EGG = 18_344;
    private static final int SAILREN = 29_065;
    private static final int STONE = 14_828;

    private static final SkillHolder HASTE = new SkillHolder(5079, 1);
    private static final SkillHolder FIRST = new SkillHolder(5081, 2);
    private static final SkillHolder SECOND = new SkillHolder(5082, 2);
    private static final SkillHolder STUN_FROM_AFAR = new SkillHolder(5120, 1);
    private static final SkillHolder STUN = new SkillHolder(5083, 4);
    private static final SkillHolder SILENCE = new SkillHolder(5081, 4);
    private static final SkillHolder SPINNING_SLASH = new SkillHolder(5082, 4);

    private final Spawns spawns = mock(Spawns.class);
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Speech speech = mock(Speech.class);
    private final Neighbours neighbours = mock(Neighbours.class);
    private final Bag bag = new Bag();
    private final Creature enemy = mock(Creature.class);
    private final Deque<Integer> rolls = new ArrayDeque<>();
    private final Deque<Boolean> coins = new ArrayDeque<>();
    private final List<SkillHolder> cast = new ArrayList<>();
    private final List<AutoCloseable> bindings = new ArrayList<>();
    private MockedStatic<World> world;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        final RandomGenerator dice = new RandomGenerator() {
            @Override
            public long nextLong() {
                throw new AssertionError("a draw the test does not know");
            }

            @Override
            public int nextInt(int bound) {
                assertThat(bound).isEqualTo(100);
                return rolls.remove();
            }

            @Override
            public boolean nextBoolean() {
                return coins.remove();
            }
        };
        bind(FixedClockBinding.bind(WorldLoopExtension.callInPass(ClockBridge::clock), () -> dice));
        world = bind(mockStatic(World.class));
        when(casting.canCast(any(), any())).thenReturn(true);
        when(casting.cast(any(), any())).thenAnswer(call -> cast.add(call.getArgument(1)));
        doAnswer(call -> cast.add(call.getArgument(2))).when(casting).cast(any(), any(), any());
        play = bind(new ScriptPlay(
                new PrimevalIsle(ScriptPlay.timers(), spawns, movements, ai, casting, speech, neighbours, bag)));
        player = play.player();
        when(player.getObjectId()).thenReturn(1_000);
        when(player.isInventoryUnder80(false)).thenReturn(true);
        world.when(() -> World.getPlayer(1_000)).thenReturn(player);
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

    private Attackable npc(int npcId) {
        final Attackable npc = play.npc(npcId);
        when(npc.getMaxHp()).thenReturn(200);
        when(npc.getCurrentHp()).thenReturn(200.0);
        when(ai.enemyOf(npc)).thenReturn(enemy);
        return npc;
    }

    private Attackable npcWith(int npcId, Object... data) {
        final Attackable npc = npc(npcId);
        final StatSet parameters = new StatSet();
        for (int i = 0; i < data.length; i += 2) {
            parameters.set((String) data[i], data[i + 1]);
        }
        npc.getTemplate().setParameters(parameters);
        return npc;
    }

    private Attackable monster(int npcId, int agType) {
        return npcWith(
                npcId,
                "ag_type",
                agType,
                "ProbPhysicalSpecial1",
                10,
                "ProbPhysicalSpecial2",
                20,
                "SelfRangeBuff1",
                HASTE,
                "PhysicalSpecial1",
                FIRST,
                "PhysicalSpecial2",
                SECOND);
    }

    private static void wound(Attackable npc, double percent) {
        when(npc.getCurrentHp()).thenReturn(percent * 2);
    }

    private void roll(String next) {
        rolls.clear();
        Stream.of(next.split(" "))
                .filter(number -> !number.isEmpty())
                .map(Integer::valueOf)
                .forEach(rolls::add);
    }

    private static List<Integer> numbers(String skills) {
        return Stream.of(skills.split(" "))
                .filter(number -> !number.isEmpty())
                .map(Integer::valueOf)
                .toList();
    }

    private List<Integer> castNumbers() {
        return cast.stream().map(SkillHolder::getSkillId).toList();
    }

    private static void respawn(Attackable npc) {
        WorldLoopExtension.runInPass(() -> Lives.end(npc));
    }

    /** One that turns away from its enemies still knows who has wounded it. */
    private void verifyItForgotTheHateAlone(Attackable npc, int times) {
        verify(ai, times(times)).forgetHate(npc);
        verify(ai, never()).giveUp(any());
    }

    @Nested
    class Monsters {
        @ParameterizedTest(name = "the kind {0}, a roll of {1}: runs away {2}")
        @CsvSource({"22743, '29', true", "22743, '30', false", "22742, '', true", "22203, '', false"})
        void monster_shouldRunAwayFromAPlayer(int npcId, String dice, boolean flees) {
            final Attackable monster = monster(npcId, 0);
            final Location place = new Location(4, 5, 6);
            when(player.getLocation()).thenReturn(place);
            roll(dice);

            play.see(monster, player);

            assertThat(rolls).isEmpty();
            verifyItForgotTheHateAlone(monster, flees ? 1 : 0);
            verify(movements, times(flees ? 1 : 0)).fleeFrom(monster, place, 3_000);
            assertThat(cast).isEmpty();
        }

        @Test
        void ornithomimus_shouldRunAwayOnce_inEachOfItsLives() {
            final Attackable ornithomimus = monster(ORNITHOMIMUS, 0);

            play.see(ornithomimus, player);
            play.see(ornithomimus, player);
            verify(movements).fleeFrom(any(), any(), anyInt());

            respawn(ornithomimus);
            play.see(ornithomimus, player);
            verify(movements, times(2)).fleeFrom(any(), any(), anyInt());
        }

        @ParameterizedTest(name = "{0} % HP before, rolls {1}, ready {2}: {3}")
        @CsvSource({
            "100, '10', true, 5081",
            "100, '11 20', true, 5082",
            "100, '11 21', true, ''",
            "100, '10', false, ''",
            "51, '11 21', true, ''",
            "50, '20', true, 5081",
            "50, '21 40', true, 5082",
            "50, '21 41', true, ''"
        })
        void monster_shouldGreetAPlayerWithOneOfItsSkills(double hp, String dice, boolean ready, String skill) {
            final Attackable monster = monster(VELOCIRAPTOR, 1);
            wound(monster, hp);
            play.attack(player, monster, false);
            when(casting.canCast(any(), any())).thenReturn(ready);
            roll(dice);

            play.see(monster, player);

            assertThat(rolls).isEmpty();
            assertThat(castNumbers()).isEqualTo(numbers(skill));
            verify(casting, times(skill.isEmpty() ? 0 : 1)).cast(eq(monster), eq(player), any());
        }

        @Test
        void monster_shouldLeaveAlone_whoIsNoPlayer_orWhoeverComes_whenItIsNotOfThatKind() {
            play.see(monster(VELOCIRAPTOR, 1), npc(PREY));
            play.see(monster(VELOCIRAPTOR, 0), player);

            verifyNoInteractions(casting, movements);
        }

        @ParameterizedTest(name = "{0} % HP, rolls {1}: {2}")
        @CsvSource({
            "31, '', ''",
            "30, '20 40', '5079 5081 5082'",
            "30, '21 40', '5079 5082'",
            "30, '20 41', '5079 5081'",
            "30, '21 41', '5079'"
        })
        void monster_shouldStrengthenItself_whenItIsBadlyWounded(double hp, String dice, String skills) {
            final Attackable monster = monster(VELOCIRAPTOR, 1);
            wound(monster, hp);
            roll(dice);

            play.attack(player, monster, false);

            assertThat(castNumbers()).isEqualTo(numbers(skills));
            final int strengthened = skills.isEmpty() ? 0 : 1;
            verifyItForgotTheHateAlone(monster, strengthened);
            verify(movements, times(strengthened)).run(monster);
            verify(casting, times(cast.size() - strengthened)).cast(eq(monster), eq(enemy), any());
        }

        @Test
        void monster_shouldStrengthenItselfOnce_inEachOfItsLives() {
            final Attackable monster = monster(VELOCIRAPTOR, 1);
            wound(monster, 30);
            when(ai.enemyOf(monster)).thenReturn(null);

            play.attack(player, monster, false);
            play.attack(player, monster, false);
            assertThat(cast).containsExactly(HASTE);

            respawn(monster);
            play.attack(player, monster, false);
            assertThat(cast).containsExactly(HASTE, HASTE);
        }

        @Test
        void monster_shouldTryAgainWithTheNextBlow_untilItsHasteIsReady() {
            final Attackable monster = monster(VELOCIRAPTOR, 1);
            wound(monster, 30);
            when(casting.canCast(monster, HASTE)).thenReturn(false);
            roll("99 99 99 99");

            play.attack(player, monster, false);
            assertThat(cast).isEmpty();
            when(casting.canCast(monster, HASTE)).thenReturn(true);
            play.attack(player, monster, false);

            assertThat(cast).containsExactly(HASTE);
            verifyItForgotTheHateAlone(monster, 2);
        }
    }

    @Nested
    class Tyrannosaurs {
        private Attackable tyrannosaur;

        @BeforeEach
        void setUp() {
            tyrannosaur = npc(TYRANNOSAURUS);
        }

        @Test
        void tyrannosaur_shouldBiteAPlantEater_andLeaveTheOthersAlone() {
            final Attackable prey = npc(PREY);

            play.see(tyrannosaur, npc(VELOCIRAPTOR));
            play.see(tyrannosaur, player);
            verifyNoInteractions(casting, movements);

            play.see(tyrannosaur, prey);
            verify(casting).cast(tyrannosaur, prey, new SkillHolder(6172, 1));
            verify(movements).run(tyrannosaur);
        }

        @Test
        void tyrannosaur_shouldWonder_andAttackSixSecondsLater() {
            when(player.isInsideRadius3D(tyrannosaur, 800)).thenReturn(true);

            play.approach(player, tyrannosaur, true);
            play.approach(player, tyrannosaur, false);

            verify(speech).wonder(tyrannosaur);
            verifyItForgotTheHateAlone(tyrannosaur, 1);
            play.pass(Duration.ofMillis(5_999));
            verifyNoInteractions(casting);
            play.pass(Duration.ofMillis(1));
            verify(casting).cast(tyrannosaur, player, STUN_FROM_AFAR);
            verify(ai).attack(tyrannosaur, player);

            play.approach(player, tyrannosaur, false);
            verify(speech, times(2)).wonder(tyrannosaur);
        }

        @ParameterizedTest(name = "has left the game: {0}")
        @ValueSource(booleans = {true, false})
        void tyrannosaur_shouldLieInWaitAgain_whenItsPreyIsGone(boolean leftTheGame) {
            if (leftTheGame) {
                world.when(() -> World.getPlayer(1_000)).thenReturn(null);
                when(player.isInsideRadius3D(tyrannosaur, 800)).thenReturn(true);
            }

            play.approach(player, tyrannosaur, false);
            play.pass(Duration.ofSeconds(6));

            verifyNoInteractions(casting);
            verify(ai, never()).attack(any(), any());
            play.approach(player, tyrannosaur, false);
            verify(speech, times(2)).wonder(tyrannosaur);
        }

        @Test
        void tyrannosaur_shouldBeginFresh_afterARespawn() {
            play.approach(player, tyrannosaur, false);
            respawn(tyrannosaur);

            play.approach(player, tyrannosaur, false);

            verify(speech, times(2)).wonder(tyrannosaur);
        }

        /** Of the four skills each with a roll of its own. */
        @ParameterizedTest(name = "has noticed somebody {0}, rolls {1}: {2}")
        @CsvSource({
            "false, '0 0 0 0', '5120 5083 5081 5082'",
            "false, '1 1 1 1', ''",
            "true, '10 5 3 5', '5120 5083 5081 5082'",
            "true, '11 6 4 6', ''"
        })
        void blowFromNear_shouldBringSkillsAtWhomItHatesMost(boolean noticed, String dice, String skills) {
            strikeFrom(100, noticed, dice);

            assertThat(rolls).isEmpty();
            assertThat(castNumbers()).isEqualTo(numbers(skills));
            verify(casting, times(cast.size())).cast(eq(tyrannosaur), eq(enemy), any());
        }

        @ParameterizedTest(name = "has noticed somebody {0}, a roll of {1}: {2}")
        @CsvSource({"false, '0', '5120'", "false, '1', ''", "true, '10', '5120'", "true, '11', ''"})
        void blowFromAfar_shouldBringAStunAtWhoStruck(boolean noticed, String dice, String skills) {
            strikeFrom(100.1, noticed, dice);

            assertThat(rolls).isEmpty();
            assertThat(castNumbers()).isEqualTo(numbers(skills));
            verify(casting, times(cast.size())).cast(tyrannosaur, player, STUN_FROM_AFAR);
        }

        @Test
        void blow_shouldBringOnlySkillsThatAreReady() {
            when(casting.canCast(any(), any())).thenReturn(false);
            when(casting.canCast(tyrannosaur, SILENCE)).thenReturn(true);

            strikeFrom(100, false, "0 0 0 0");

            assertThat(cast).containsExactly(SILENCE);
        }

        @ParameterizedTest(name = "has noticed somebody {0}, {1} % HP: {2}")
        @CsvSource({"true, 30, true", "true, 31, false", "false, 30, false"})
        void blow_shouldMakeABadlyWoundedOneBerserk_whileItHasNoticedSomebody(
                boolean noticed, double hp, boolean berserk) {
            wound(tyrannosaur, hp);

            strikeFrom(200, noticed, "99");

            assertThat(cast).isEqualTo(berserk ? List.of(new SkillHolder(5087, 2)) : List.of());
        }

        private void strikeFrom(double distance, boolean noticed, String dice) {
            if (noticed) {
                play.approach(player, tyrannosaur, false);
            }
            when(tyrannosaur.calculateDistance3D(player)).thenReturn(distance);
            roll(dice);
            play.attack(player, tyrannosaur, false);
        }

        @Test
        void ghost_shouldVanishAfterItsTime_onceItsFightIsOver() {
            final Attackable ghost = npcWith(GHOST, "CollectGhost", 1, "CollectGhostDespawnTime", 180);
            play.spawn(ghost);
            play.pass(Duration.ofMinutes(179));
            verify(spawns, never()).despawn(any());
            when(ghost.isInCombat()).thenReturn(true);
            play.pass(Duration.ofMinutes(1));
            when(ghost.isInCombat()).thenReturn(false);
            play.pass(Duration.ofMinutes(29));
            verify(spawns, never()).despawn(any());

            play.pass(Duration.ofMinutes(1));

            verify(spawns).despawn(ghost);
        }

        @Test
        void tyrannosaur_shouldStay_whenItsDataDoNotCallItAGhost() {
            play.spawn(npcWith(GHOST, "CollectGhostDespawnTime", 1));

            play.pass(Duration.ofHours(4));

            verify(spawns, never()).despawn(any());
        }
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({"18345, 5085", "18346, 5086"})
    void sprigant_shouldStingEvery15Seconds_whileItLives(int npcId, int skill) {
        final Attackable sprigant = npc(npcId);
        play.spawn(sprigant);

        play.pass(Duration.ofSeconds(14));
        assertThat(cast).isEmpty();
        play.pass(Duration.ofSeconds(1));
        play.pass(Duration.ofSeconds(15));
        assertThat(cast).containsExactly(new SkillHolder(skill, 1), new SkillHolder(skill, 1));

        when(sprigant.isDead()).thenReturn(true);
        play.pass(Duration.ofSeconds(15));
        assertThat(cast).hasSize(2);
    }

    @Nested
    class Eggs {
        private Attackable egg;
        private Attackable first;
        private Attackable second;

        @BeforeEach
        void setUp() {
            egg = npc(EGG);
            first = npc(VELOCIRAPTOR);
            second = npc(VELOCIRAPTOR);
            doAnswer(call -> {
                        final Consumer<Attackable> action = call.getArgument(3);
                        List.of(first, second).forEach(action);
                        return null;
                    })
                    .when(neighbours)
                    .forEach(eq(egg), eq(500), eq(Attackable.class), any());
        }

        @Test
        void egg_shouldCallOneInTwo_atTheFirstBlowThatHits() {
            roll("81 80");
            coins.addAll(List.of(true, false));

            play.attack(player, egg, false);
            verifyNoInteractions(ai);
            play.attack(player, egg, false);
            verify(ai).attack(first, player);
            verify(ai, never()).attack(eq(second), any());

            play.attack(player, egg, false);
            verify(neighbours).forEach(any(), anyInt(), any(), any());
        }

        @Test
        void monsters_shouldAttackTheSummon_whenItHasStruck() {
            final Summon summon = mock(Summon.class);
            when(player.getSummon()).thenReturn(summon);
            roll("0");
            coins.addAll(List.of(false, true));

            play.attack(player, egg, true);

            verify(ai).attack(second, summon);
        }
    }

    @Nested
    class Stones {
        @ParameterizedTest(name = "a roll of {0}: {1}")
        @CsvSource({"2, 1", "3, 0"})
        void egg_shouldHoldAStone_threeTimesInAHundred(int roll, int stones) {
            roll(String.valueOf(roll));

            play.kill(player, EGG);

            assertThat(bag.count(player, STONE)).isEqualTo(stones);
        }

        @Test
        void ornithomimus_shouldHoldAStone_onlyWhenItHasFled() {
            final Attackable ornithomimus = monster(ORNITHOMIMUS, 0);
            play.kill(player, ornithomimus);
            assertThat(bag.content()).isEmpty();

            play.see(ornithomimus, player);
            roll("2");
            play.kill(player, ornithomimus);

            assertThat(bag.count(player, STONE)).isOne();
        }

        @Test
        void deinonychus_shouldHoldNone() {
            play.kill(player, DEINONYCHUS);

            assertThat(bag.content()).isEmpty();
        }

        @Test
        void sailren_shouldLeaveAStone_toOneOfTheParty() {
            final Player drawn = play.player();
            when(drawn.isInventoryUnder80(false)).thenReturn(true);
            final Attackable sailren = npc(SAILREN);
            try (MockedStatic<PartyDraw> party = mockStatic(PartyDraw.class)) {
                party.when(() -> PartyDraw.draw(eq(player), eq(sailren), any())).thenReturn(drawn);

                play.kill(player, sailren);
            }

            assertThat(bag.count(drawn, STONE)).isOne();
            verify(drawn)
                    .tell(ScreenLineShown.of(
                            NpcStringId.LIFE_STONE_FROM_THE_BEGINNING_ACQUIRED, Duration.ofSeconds(6)));
            verify(player, never()).tell(any(ScreenLineShown.class));
        }

        @ParameterizedTest(name = "has a pet already: {0}")
        @ValueSource(booleans = {false, true})
        void stone_shouldCallItsPetAtOnce_unlessThePlayerHasOne(boolean hasPet) {
            when(player.hasPet()).thenReturn(hasPet);
            roll("0");

            play.kill(player, EGG);

            assertThat(bag.used()).isEqualTo(hasPet ? List.of() : List.of(STONE));
        }

        @Test
        void stone_shouldNotBeFound_whenTheBagIsNearlyFull() {
            when(player.isInventoryUnder80(false)).thenReturn(false);
            roll("0");

            play.kill(player, EGG);

            assertThat(bag.content()).isEmpty();
            verify(player)
                    .tell(ScreenLineShown.of(
                            NpcStringId
                                    .WHEN_INVENTORY_WEIGHT_NUMBER_ARE_MORE_THAN_80_THE_LIFE_STONE_FROM_THE_BEGINNING_CANNOT_BE_ACQUIRED,
                            Duration.ofSeconds(6)));
        }
    }
}
