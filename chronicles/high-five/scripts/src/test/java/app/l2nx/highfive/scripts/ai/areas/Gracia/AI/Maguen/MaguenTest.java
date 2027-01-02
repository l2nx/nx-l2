/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.Maguen;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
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
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSkillFinished;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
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
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class MaguenTest {
    private static final int MAGUEN = 18_839;
    private static final int NEMO = 32_735;
    private static final int ELITE = 22_750;
    private static final int COLLECTOR = 15_487;
    private static final int MACHINE = 9_060;
    private static final int BISTAKON = 6_367;
    private static final int COKRAKON = 6_368;
    private static final int REPTILIKON = 6_369;
    private static final int NOTHING = 4;
    private static final Location HERE = new Location(1, 2, 3);
    private static final Duration A_MOMENT = Duration.ofMillis(1);
    private static final Duration A_SECOND = Duration.ofSeconds(1);

    // A loop per test: a Maguen leaves its timers scheduled.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final RandomGenerator dice = mock(RandomGenerator.class);
    private final Spawns spawns = mock(Spawns.class);
    private final Movements movements = mock(Movements.class);
    private final Casting casting = mock(Casting.class);
    private final Death death = mock(Death.class);
    private final Scenes scenes = mock(Scenes.class);
    private final Items items = mock(Items.class);
    private final List<Npc> maguens = new ArrayList<>();
    private FixedClockBinding clock;
    private MockedStatic<Replication> sights;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        clock = FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice);
        sights = mockStatic(Replication.class);
        play = new ScriptPlay(new Maguen(ScriptPlay.timers(), spawns, movements, casting, death, scenes, items));
        when(spawns.summonNear(eq(MAGUEN), any())).thenAnswer(_ -> {
            final Npc maguen = play.npc(MAGUEN);
            maguens.add(maguen);
            return maguen;
        });
        when(spawns.findAll(MAGUEN)).thenReturn(maguens);
        player = player("Leona", 1);
    }

    @AfterEach
    void tearDown() {
        play.close();
        sights.close();
        clock.close();
    }

    private Player player(String name, int handle) {
        final Player made = play.player();
        when(made.getName()).thenReturn(name);
        when(made.getObjectId()).thenReturn(handle);
        when(made.isInventoryUnder90(false)).thenReturn(true);
        WorldLoopExtension.runInPass(() -> Lives.begin(made));
        return made;
    }

    private Attackable npc(int npcId) {
        final Attackable npc = play.npc(npcId);
        when(npc.getLocation()).thenReturn(HERE);
        return npc;
    }

    private static Party party(Player... members) {
        final Party party = mock(Party.class);
        when(party.getMemberCount()).thenReturn(members.length);
        doAnswer(call -> call.<Collection<Player>>getArgument(0).addAll(List.of(members)))
                .when(party)
                .collectMembers(any());
        Stream.of(members).forEach(member -> when(member.getParty()).thenReturn(party));
        return party;
    }

    private Npc practise() {
        play.click(player, npc(NEMO), "summonMaguen");
        return maguens.getLast();
    }

    /** Not for practice. */
    private Npc meetAWildOne() {
        party(player);
        play.kill(player, npc(ELITE));
        return maguens.getLast();
    }

    /** Its body still lies there. */
    private static void hasDied(Npc maguen) {
        when(maguen.isDead()).thenReturn(true);
    }

    private static Skill skill(int skillId) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(skillId);
        return skill;
    }

    private static ScreenLineShown line(NpcStringId text) {
        return ScreenLineShown.of(text, Duration.ofSeconds(4));
    }

    /** What the player has gathered, by the kinds in their order. */
    private void has(int bistakon, int cokrakon, int reptilikon) {
        when(casting.levelOn(player, BISTAKON)).thenReturn(bistakon);
        when(casting.levelOn(player, COKRAKON)).thenReturn(cokrakon);
        when(casting.levelOn(player, REPTILIKON)).thenReturn(reptilikon);
    }

    private void allPlasmasAreTaken(int times) {
        for (int plasma : List.of(BISTAKON, COKRAKON, REPTILIKON)) {
            verify(casting, times(times)).end(player, new SkillHolder(plasma, 1));
        }
    }

    @Nested
    class Elites {
        @ParameterizedTest
        @ValueSource(ints = {22_750, 22_751, 22_752, 22_753, 22_757, 22_758, 22_759, 22_763, 22_764, 22_765})
        void maguen_shouldComeBesideTheBody_andRunAfterItsPlayer(int eliteId) {
            party(player);

            play.kill(player, npc(eliteId));

            verify(spawns).summonNear(MAGUEN, HERE);
            final Npc maguen = maguens.getLast();
            verify(scenes).changeTitle(maguen, "Leona");
            verify(movements).run(maguen);
            verify(movements).follow(maguen, player);
            verify(player).tell(line(NpcStringId.MAGUEN_APPEARANCE));
        }

        @Test
        void maguen_shouldNotCome_forAPlayerAlone() {
            play.kill(player, npc(ELITE));

            assertThat(maguens).isEmpty();
        }

        @ParameterizedTest(name = "a party of {0}, drawn {1}: {2}")
        @CsvSource({"2, 29, 1", "2, 30, 0", "9, 99, 1", "9, 100, 0"})
        void maguen_shouldComeByChance_moreOftenForMore(int members, int drawn, int expected) {
            party(Stream.concat(
                            Stream.of(player),
                            IntStream.range(1, members).mapToObj(number -> player("mate" + number, 1 + number)))
                    .toArray(Player[]::new));
            when(dice.nextInt(1_000)).thenReturn(drawn);

            play.kill(player, npc(ELITE));

            assertThat(maguens).hasSize(expected);
        }

        @ParameterizedTest(name = "the killer {0} away")
        @CsvSource({"1999.9, 1", "2000, 0"})
        void maguen_shouldComeNearTheKillerAlone(double distance, int expected) {
            party(player);
            final Attackable elite = npc(ELITE);
            when(elite.calculateDistance3D(player)).thenReturn(distance);

            play.kill(player, elite);

            assertThat(maguens).hasSize(expected);
        }

        /** The killer has three of the four lots. */
        @Test
        void maguen_shouldComeForTheOneThatIsDrawn() {
            final Player mate = player("Marcus", 2);
            party(player, mate);
            when(dice.nextInt(4)).thenReturn(3);

            play.kill(player, npc(ELITE));

            verify(movements).follow(maguens.getLast(), mate);
        }
    }

    @Nested
    class Steps {
        private void shows(Npc maguen, int... looks) {
            final InOrder order = inOrder(scenes);
            for (int look : looks) {
                order.verify(scenes).changeLook(maguen, look);
            }
            verify(scenes, times(looks.length)).changeLook(eq(maguen), anyInt());
            clearInvocations(scenes);
        }

        private void makes(Npc maguen, int gesture, int times) {
            sights.verify(() -> Replication.emit(maguen, GestureShown.of(maguen, gesture)), times(times));
        }

        @Test
        void maguen_shouldLookForItsPlayerEverySecond_untilItIsNear() {
            final Npc maguen = practise();
            when(maguen.calculateDistance3D(player)).thenReturn(100.0);
            clearInvocations(scenes);
            play.pass(A_SECOND);
            play.pass(A_SECOND);

            when(maguen.calculateDistance3D(player)).thenReturn(99.9);
            play.pass(A_SECOND);
            play.pass(Duration.ofSeconds(4).minus(A_MOMENT));
            shows(maguen);
            verify(movements, never()).stay(any());
            play.pass(A_MOMENT);

            shows(maguen, 1);
            verify(movements).stay(maguen);
        }

        @ParameterizedTest(name = "drawn {0}, {1} and {2}: {3}, {4} and {5} ms")
        @CsvSource({"0, 0, 0, 5000, 4600, 4200", "299, 599, 899, 5299, 5199, 5099"})
        void maguen_shouldShowThreePlasmas_thenNothing_andDie(
                int firstDraw, int secondDraw, int thirdDraw, int first, int second, int third) {
            when(dice.nextInt(300)).thenReturn(firstDraw);
            when(dice.nextInt(600)).thenReturn(secondDraw);
            when(dice.nextInt(900)).thenReturn(thirdDraw);
            // A plasma and a gesture, three times, and the last gesture.
            when(dice.nextInt(3)).thenReturn(0, 1, 1, 2, 2, 0, 1);
            final Npc maguen = practise();
            clearInvocations(scenes);
            play.pass(A_SECOND);
            play.pass(Duration.ofSeconds(4));
            shows(maguen, 1);
            makes(maguen, 2, 1);

            play.pass(Duration.ofMillis(first).minus(A_MOMENT));
            shows(maguen);
            play.pass(A_MOMENT);
            shows(maguen, NOTHING, 2);
            makes(maguen, 3, 1);

            play.pass(Duration.ofMillis(second).minus(A_MOMENT));
            shows(maguen);
            play.pass(A_MOMENT);
            shows(maguen, NOTHING, 3);
            makes(maguen, 1, 1);

            play.pass(Duration.ofMillis(third).minus(A_MOMENT));
            shows(maguen);
            play.pass(A_MOMENT);
            shows(maguen, NOTHING);
            makes(maguen, 2, 2);

            play.pass(Duration.ofMillis(499));
            verifyNoInteractions(death);
            play.pass(A_MOMENT);
            verify(death).kill(maguen, null);
        }

        @Test
        void maguen_shouldGoAfterAMinute_whoeverIsThere() {
            final Npc maguen = practise();
            when(maguen.calculateDistance3D(player)).thenReturn(100.0);
            WorldLoopExtension.runInPass(() -> Lives.end(player));

            play.pass(Duration.ofMinutes(1).minus(A_MOMENT));
            verify(spawns, never()).despawn(any());
            play.pass(A_MOMENT);

            verify(spawns).despawn(maguen);
        }

        @Test
        void maguen_shouldShowNothing_onceItsPlayerHasLeft() {
            final Npc maguen = practise();
            clearInvocations(scenes);
            play.pass(A_SECOND);

            WorldLoopExtension.runInPass(() -> Lives.end(player));
            play.pass(Duration.ofSeconds(4));

            shows(maguen);
        }
    }

    @Nested
    class Catch {
        private Npc maguen;

        /** @param plasma 0 for the first */
        private void showsAPlasma(int plasma) {
            when(dice.nextInt(3)).thenReturn(plasma);
            show(meetAWildOne());
        }

        private void show(Npc one) {
            maguen = one;
            play.pass(A_SECOND);
            play.pass(Duration.ofSeconds(4));
        }

        private void use(Player caster, int skillId) {
            play.cast(caster, maguen, skill(skillId));
        }

        private void isCast(int times) {
            verify(casting, times(times)).cast(eq(maguen), any(), any());
        }

        /** Nemo: one of each type, or several of the same. */
        @ParameterizedTest(name = "plasma {0} beside {1}, {2} and {3}")
        @CsvSource({
            "0, 0, 0, 0, 6367, 1",
            "0, 1, 0, 0, 6367, 2",
            "0, 2, 0, 0, 6367, 3",
            "0, 0, 1, 1, 6367, 1",
            "1, 0, 0, 0, 6368, 1",
            "1, 1, 0, 1, 6368, 1",
            "1, 0, 2, 0, 6368, 3",
            "2, 1, 1, 0, 6369, 1",
            "2, 0, 0, 2, 6369, 3"
        })
        void machine_shouldGatherTheShownPlasma_besideTheOthers(
                int plasma, int bistakon, int cokrakon, int reptilikon, int skillId, int level) {
            showsAPlasma(plasma);
            has(bistakon, cokrakon, reptilikon);

            use(player, MACHINE);

            verify(casting).cast(maguen, player, new SkillHolder(skillId, level));
            verify(casting, never()).end(any(), any());
        }

        @Test
        void machine_shouldGatherNothing_andTheMaguenDie_whenThreeAreThereAlready() {
            showsAPlasma(0);
            has(3, 0, 0);

            use(player, MACHINE);

            isCast(0);
            allPlasmasAreTaken(1);
            play.pass(A_SECOND);
            verify(death).kill(maguen, null);
        }

        @Test
        void machine_shouldCatchOnce_andEndTheShow() {
            showsAPlasma(0);
            use(player, MACHINE);
            clearInvocations(scenes);

            use(player, MACHINE);
            play.pass(Duration.ofSeconds(20));

            isCast(1);
            verifyNoInteractions(scenes, death);
        }

        @Test
        void machine_shouldCatchNothing_ofAnotherPlayer_norAnotherSkill() {
            showsAPlasma(0);

            use(player("Marcus", 2), MACHINE);
            use(player, 1);

            isCast(0);
            verify(casting, never()).end(any(), any());
        }

        /** Nemo: it is no real Maguen, so nothing is collected. */
        @ParameterizedTest(name = "beside {0}, {1} and {2}")
        @CsvSource({"0, 0, 0", "2, 0, 0", "0, 1, 1"})
        void practice_shouldShowTheCatch_andLeaveThePlasmasOfThePlayerAsTheyAre(
                int bistakon, int cokrakon, int reptilikon) {
            when(dice.nextInt(3)).thenReturn(0);
            show(practise());
            has(bistakon, cokrakon, reptilikon);
            clearInvocations(scenes);

            use(player, MACHINE);

            sights.verify(() -> Replication.emit(maguen, SkillAnimationPlayed.of(maguen, player, BISTAKON, 1, 0)));
            verify(scenes).changeLook(maguen, NOTHING);
            play.pass(A_SECOND.minus(A_MOMENT));
            verifyNoInteractions(death);
            play.pass(A_MOMENT);
            verify(death).kill(maguen, null);
            isCast(0);
            verify(casting, never()).end(any(), any());
        }

        @Test
        void machine_shouldCatchNothing_whileNothingIsShown() {
            maguen = practise();
            play.pass(A_SECOND);
            use(player, MACHINE);
            for (Duration step : List.of(
                    Duration.ofSeconds(4),
                    Duration.ofMillis(5_000),
                    Duration.ofMillis(4_600),
                    Duration.ofMillis(4_200))) {
                play.pass(step);
            }

            use(player, MACHINE);

            isCast(0);
        }
    }

    @Nested
    class Scales {
        private static final List<Integer> BLESSINGS = List.of(6_343, 6_365, 6_366);

        private void finish(Npc maguen) {
            final OnNpcSkillFinished finished = OnNpcSkillFinished.builder()
                    .caster(maguen)
                    .target(player)
                    .skill(skill(BISTAKON))
                    .build();
            WorldLoopExtension.runInPass(() -> maguen.getTemplate()
                    .getListeners(EventType.ON_NPC_SKILL_FINISHED)
                    .forEach(listener -> listener.executeEvent(finished, null)));
        }

        /** None of the collars, of the blessings the lower one. */
        private Npc weigh(int bistakon, int cokrakon, int reptilikon) {
            when(dice.nextInt(10_000)).thenReturn(1);
            final Npc maguen = meetAWildOne();
            has(bistakon, cokrakon, reptilikon);
            clearInvocations(player, scenes);
            finish(maguen);
            verify(scenes).changeLook(maguen, NOTHING);
            return maguen;
        }

        private void isBlessed(Npc maguen, int blessing, int level) {
            verify(casting).cast(maguen, player, new SkillHolder(blessing, level));
            verify(casting).cast(eq(maguen), any(), any());
        }

        private void diesAfter(Npc maguen, Duration wait) {
            play.pass(wait.minus(A_MOMENT));
            verifyNoInteractions(death);
            play.pass(A_MOMENT);
            verify(death).kill(maguen, null);
        }

        @ParameterizedTest(name = "{0}, {1} and {2}: {4}")
        @CsvSource({
            "3, 0, 0, 6367, 6343, ENOUGH_MAGUEN_PLASMA_BISTAKON_HAVE_GATHERED",
            "0, 3, 0, 6368, 6365, ENOUGH_MAGUEN_PLASMA_COKRAKON_HAVE_GATHERED",
            "0, 0, 3, 6369, 6366, ENOUGH_MAGUEN_PLASMA_LEPTILIKON_HAVE_GATHERED",
            "3, 1, 0, 6367, 6343, ENOUGH_MAGUEN_PLASMA_BISTAKON_HAVE_GATHERED",
            "0, 1, 3, 6369, 6366, ENOUGH_MAGUEN_PLASMA_LEPTILIKON_HAVE_GATHERED"
        })
        void threeOfAKind_shouldBecomeItsBlessing_besideOthersToo(
                int bistakon, int cokrakon, int reptilikon, int plasma, int blessing, NpcStringId text) {
            final Npc maguen = weigh(bistakon, cokrakon, reptilikon);

            verify(player).tell(line(text));
            verify(casting).end(player, new SkillHolder(plasma, 1));
            verify(casting).end(any(), any());
            isBlessed(maguen, blessing, 1);
            diesAfter(maguen, Duration.ofSeconds(3));
        }

        @ParameterizedTest
        @ValueSource(ints = {0, 1, 2})
        void oneOfEach_shouldBecomeAnyOfTheBlessings(int drawn) {
            when(dice.nextInt(3)).thenReturn(drawn);

            final Npc maguen = weigh(1, 1, 1);

            verify(player).tell(line(NpcStringId.THE_PLASMAS_HAVE_FILLED_THE_AEROSCOPE_AND_ARE_HARMONIZED));
            allPlasmasAreTaken(1);
            isBlessed(maguen, BLESSINGS.get(drawn), 1);
            diesAfter(maguen, Duration.ofSeconds(3));
        }

        /** Two Maguens may give one each at the same time. */
        @ParameterizedTest(name = "{0}, {1} and {2}")
        @CsvSource({"2, 1, 1", "1, 2, 1", "1, 1, 2"})
        void oneOfEach_shouldBecomeABlessing_withOneToSpare(int bistakon, int cokrakon, int reptilikon) {
            final Npc maguen = weigh(bistakon, cokrakon, reptilikon);

            verify(player).tell(line(NpcStringId.THE_PLASMAS_HAVE_FILLED_THE_AEROSCOPE_AND_ARE_HARMONIZED));
            allPlasmasAreTaken(1);
            isBlessed(maguen, BLESSINGS.getFirst(), 1);
        }

        @ParameterizedTest(name = "{0}, {1} and {2}")
        @CsvSource({"2, 1, 0", "0, 2, 1", "1, 0, 2", "2, 2, 0", "0, 2, 2"})
        void threeAndMoreOfTwoKinds_shouldBurst_andTheMaguenDie(int bistakon, int cokrakon, int reptilikon) {
            final Npc maguen = weigh(bistakon, cokrakon, reptilikon);

            verify(player)
                    .tell(
                            line(
                                    NpcStringId
                                            .THE_PLASMAS_HAVE_FILLED_THE_AEROSCOPE_BUT_THEY_ARE_RAMMING_INTO_EACH_OTHER_EXPLODING_AND_DYING));
            allPlasmasAreTaken(1);
            verify(casting, never()).cast(eq(maguen), any(), any());
            verifyNoInteractions(items);
            diesAfter(maguen, A_SECOND);
        }

        @ParameterizedTest(name = "{0}, {1} and {2}")
        @CsvSource({"0, 0, 0", "2, 0, 0", "1, 1, 0"})
        void lessThanThree_shouldStay_andTheMaguenDie(int bistakon, int cokrakon, int reptilikon) {
            final Npc maguen = weigh(bistakon, cokrakon, reptilikon);

            verifyNoMoreInteractions(player);
            verify(casting, never()).end(any(), any());
            verify(casting, never()).cast(eq(maguen), any(), any());
            diesAfter(maguen, A_SECOND);
        }

        /** The blessing is a skill too, and it ends before the Maguen does. */
        @Test
        void maguen_shouldDieOnce_atTheTimeThatWasPlannedFirst() {
            final Npc maguen = weigh(3, 0, 0);
            has(0, 0, 0);
            play.pass(Duration.ofMillis(1_500));

            finish(maguen);

            diesAfter(maguen, Duration.ofMillis(1_500));
            play.pass(A_SECOND);
            verify(death).kill(maguen, null);
        }

        @ParameterizedTest(name = "drawn {0}: level {1}")
        @CsvSource({"69, 1", "70, 2"})
        void blessing_shouldBeOfTheSecondLevelByChance(int drawn, int level) {
            when(dice.nextInt(100)).thenReturn(drawn);

            isBlessed(weigh(3, 0, 0), 6_343, level);
        }

        @ParameterizedTest(name = "drawn {0} and {1}: {2}")
        @CsvSource(
                nullValues = "-",
                value = {"0, 0, 15489", "0, 1, 15488", "0, 19, 15488", "1, 0, -"})
        void collar_shouldComeWithABlessingByChance(int drawn, int kind, Integer itemId) {
            final Npc maguen = meetAWildOne();
            has(0, 3, 0);
            when(dice.nextInt(10_000)).thenReturn(drawn);
            when(dice.nextInt(20)).thenReturn(kind);

            finish(maguen);

            if (itemId == null) {
                verify(items, never()).give(any(), anyInt(), anyLong());
            } else {
                verify(items).give(player, itemId, 1);
                verifyNoMoreInteractions(items);
            }
        }
    }

    @Nested
    class Nemo {
        private void summon(Player asking) {
            play.click(asking, npc(NEMO), "summonMaguen");
        }

        private String lastPageOf(Player asking) {
            return play.pagesOf(asking).getLast();
        }

        @Test
        void nemo_shouldTellAboutTheMaguens() {
            final Attackable nemo = npc(NEMO);

            play.firstTalk(player, nemo);
            play.click(player, nemo, "32735-01.html");

            assertThat(play.pagesOf(player)).containsExactly("32735.html", "32735-01.html");
        }

        @ParameterizedTest(name = "has one {0}, room in the bag {1}")
        @CsvSource({
            "true, true, 32735-03.html, 0",
            "true, false, 32735-03.html, 0",
            "false, false, 32735-04.html, 0",
            "false, true, 32735-02.html, 1"
        })
        void nemo_shouldGiveOneCollector(boolean hasOne, boolean hasRoom, String page, int given) {
            when(items.has(player, COLLECTOR)).thenReturn(hasOne);
            when(player.isInventoryUnder90(false)).thenReturn(hasRoom);

            play.click(player, npc(NEMO), "giveCollector");

            assertThat(play.pagesOf(player)).containsExactly(page);
            verify(items, times(given)).give(player, COLLECTOR, 1);
        }

        @Test
        void nemo_shouldCallAMaguenBesideHim_andAnotherOnceTheFirstHasGone() {
            summon(player);
            assertThat(lastPageOf(player)).isEqualTo("32735-05.html");
            verify(spawns).summonNear(MAGUEN, HERE);

            summon(player);
            assertThat(lastPageOf(player)).isEqualTo("32735-06.html");
            assertThat(maguens).hasSize(1);

            hasDied(maguens.getFirst());
            summon(player);
            assertThat(lastPageOf(player)).isEqualTo("32735-05.html");
        }

        @Test
        void nemo_shouldCall18_theWildOnesAside() {
            meetAWildOne();
            for (int number = 1; number <= 18; number++) {
                final Player other = player("guest" + number, 100 + number);
                summon(other);
                assertThat(lastPageOf(other)).isEqualTo("32735-05.html");
            }

            summon(player);
            assertThat(lastPageOf(player)).isEqualTo("32735-06.html");
            hasDied(maguens.get(1));
            summon(player);

            assertThat(lastPageOf(player)).isEqualTo("32735-05.html");
        }

        @ParameterizedTest
        @CsvSource({"32735.html, 32735-01.html", "32735-01.html, giveCollector", "32735-01.html, summonMaguen"})
        void page_shouldLeadToTheScript(String page, String link) throws IOException {
            assertThat(Files.readString(Path.of("data/scripts/ai/areas/Gracia/AI/Maguen", page)))
                    .contains("Script Maguen " + link + "\"")
                    .doesNotContain("Script Nemo");
        }
    }
}
