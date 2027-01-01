/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.BeastFarm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.pet.TamedBeasts;
import app.l2nx.highfive.pet.TamedBeasts.Beast;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class BeastFarmTest {
    private static final int GOLDEN = 9_049;
    private static final int CRYSTAL = 9_050;
    private static final int BLESSED_GOLDEN = 9_051;
    private static final int BLESSED_CRYSTAL = 9_052;
    private static final int S_GRADE_GOLDEN = 9_053;
    private static final int S_GRADE_CRYSTAL = 9_054;
    private static final int SPICE_CAPSULE = 9_055;
    private static final int GOLDEN_SPICE = 15_474;
    private static final int CRYSTAL_SPICE = 15_475;

    private static final int EATS = 2;
    private static final Location PLACE = new Location(52_000, -83_000, -2_900, 16_384);

    private final Drops drops = mock(Drops.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Scenes scenes = mock(Scenes.class);
    private final Spawns spawns = mock(Spawns.class);
    private final TamedBeasts tamedBeasts = mock(TamedBeasts.class);

    private final Deque<Integer> rolls = new ArrayDeque<>();
    private int nature;

    private final FixedClockBinding clock = FixedClockBinding.bind(
            new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> new Dice());
    private final MockedStatic<Replication> around = mockStatic(Replication.class);
    private final ScriptPlay play = new ScriptPlay(new BeastFarm(drops, ai, scenes, spawns, tamedBeasts));
    private final Player feeder = play.player();
    private final Player stranger = play.player();

    /** The arrays hold the beast fed with golden spice and the one fed with crystal spice. */
    @RequiredArgsConstructor
    private enum Kind {
        KOOKABURRA(
                18_873,
                new int[] {18_874, 18_875},
                new int[] {18_876, 18_877},
                new int[] {18_878, 18_879},
                18_869,
                "Alpine Kookaburra"),
        COUGAR(
                18_880,
                new int[] {18_881, 18_882},
                new int[] {18_883, 18_884},
                new int[] {18_885, 18_886},
                18_870,
                "Alpine Cougar"),
        BUFFALO(
                18_887,
                new int[] {18_888, 18_889},
                new int[] {18_890, 18_891},
                new int[] {18_892, 18_893},
                18_871,
                "Alpine Buffalo"),
        GRENDEL(
                18_894,
                new int[] {18_895, 18_896},
                new int[] {18_897, 18_898},
                new int[] {18_899, 18_900},
                18_872,
                "Alpine Grendel");

        private final int baby;
        private final int[] young;
        private final int[] adult;
        private final int[] fullGrown;
        private final int tamed;
        private final String title;
    }

    private final class Dice implements RandomGenerator {
        @Override
        public long nextLong() {
            throw new AssertionError("the script draws a number without a bound");
        }

        @Override
        public int nextInt(int bound) {
            return switch (bound) {
                case 100 -> rolls.remove();
                case 6 -> nature;
                default -> throw new AssertionError("nothing on the farm is drawn out of " + bound);
            };
        }
    }

    @BeforeEach
    void setUp() {
        when(feeder.getObjectId()).thenReturn(1);
        when(stranger.getObjectId()).thenReturn(2);
    }

    @AfterEach
    void tearDown() {
        play.close();
        around.close();
        clock.close();
    }

    private static Stream<Arguments> thoseThatGrow() {
        return Arrays.stream(Kind.values())
                .flatMap(kind -> Stream.of(
                        arguments(kind.baby, GOLDEN, null, kind.young[0]),
                        arguments(kind.baby, CRYSTAL, null, kind.young[1]),
                        arguments(kind.baby, BLESSED_GOLDEN, "32 75", kind.young[0]),
                        arguments(kind.baby, BLESSED_CRYSTAL, "32 75", kind.young[1]),
                        arguments(kind.baby, S_GRADE_GOLDEN, "32 75", kind.young[0]),
                        arguments(kind.baby, S_GRADE_CRYSTAL, "32 75", kind.young[1]),
                        arguments(kind.baby, S_GRADE_GOLDEN, "32 74", kind.fullGrown[0]),
                        arguments(kind.baby, S_GRADE_CRYSTAL, "32 74", kind.fullGrown[1]),
                        arguments(kind.young[0], GOLDEN, "39", kind.adult[0]),
                        arguments(kind.young[1], CRYSTAL, "39", kind.adult[1]),
                        arguments(kind.adult[0], GOLDEN, "20 24", kind.fullGrown[0]),
                        arguments(kind.adult[1], CRYSTAL, "20 24", kind.fullGrown[1])));
    }

    @ParameterizedTest(name = "{0} by {1} with {2} into {3}")
    @MethodSource("thoseThatGrow")
    void beast_shouldGrow_andAttackItsFeeder(int beastId, int skillId, String drawn, int grownId) {
        final Npc grown = play.npc(grownId);
        when(spawns.spawn(grownId, PLACE)).thenReturn(grown);

        final Npc beast = feed(beastId, skillId, drawn);

        verify(spawns).despawn(beast);
        verify(ai).attack(grown, feeder, 99_999);
        verify(scenes).select(feeder, grown);
        verifyNoInteractions(tamedBeasts, drops);
    }

    private static Stream<Arguments> thoseThatAreTamed() {
        return Arrays.stream(Kind.values())
                .flatMap(kind -> Stream.of(
                        arguments(kind.baby, BLESSED_GOLDEN, "32 74", kind, GOLDEN_SPICE),
                        arguments(kind.baby, BLESSED_CRYSTAL, "32 74", kind, CRYSTAL_SPICE),
                        arguments(kind.adult[0], GOLDEN, "19", kind, GOLDEN_SPICE),
                        arguments(kind.adult[1], CRYSTAL, "19", kind, CRYSTAL_SPICE)));
    }

    @ParameterizedTest(name = "{0} by {1} with {2}: {3}")
    @MethodSource("thoseThatAreTamed")
    void beast_shouldBeTamed_andEatThePlainSpice(int beastId, int skillId, String drawn, Kind kind, int food) {
        final Npc beast = feed(beastId, skillId, drawn);

        verify(spawns).despawn(beast);
        verifyNoMoreInteractions(spawns);
        verifyTamed(kind.tamed, food, kind.title + " of Focus", 6432, 6668);
        verifyNoInteractions(ai, scenes, drops);
    }

    @ParameterizedTest(name = "{1}")
    @CsvSource({
        "0, Alpine Cougar of Focus, 6432 6668",
        "1, Alpine Cougar of Guiding, 6433 6670",
        "2, Alpine Cougar of Swifth, 6434 6667",
        "3, Berserker Alpine Cougar, 6671",
        "4, Alpine Cougar of Protect, 6669 6672",
        "5, Alpine Cougar of Vigor, 6431 6666"
    })
    void tamedBeast_shouldHaveTheNatureThatIsDrawn(int drawnNature, String name, String abilities) {
        nature = drawnNature;

        feed(Kind.COUGAR.baby, BLESSED_GOLDEN, "32 74");

        verifyTamed(
                Kind.COUGAR.tamed,
                GOLDEN_SPICE,
                name,
                Arrays.stream(abilities.split(" ")).mapToInt(Integer::parseInt).toArray());
    }

    private static Stream<Arguments> babiesWithABetterSpice() {
        return Arrays.stream(Kind.values())
                .flatMap(kind -> Stream.of(BLESSED_GOLDEN, BLESSED_CRYSTAL, S_GRADE_GOLDEN, S_GRADE_CRYSTAL)
                        .map(skillId -> arguments(kind.baby, skillId)));
    }

    @ParameterizedTest(name = "{0} by {1}")
    @MethodSource("babiesWithABetterSpice")
    void baby_shouldAttackItsFeeder_whenABetterSpiceDoesNotWork(int beastId, int skillId) {
        final Npc beast = feed(beastId, skillId, "33");

        verify(ai).attack(beast, feeder, 1);
        verifyNoInteractions(spawns, scenes, tamedBeasts, drops);
    }

    private static Stream<Arguments> thoseThatStayAsTheyAre() {
        return Arrays.stream(Kind.values())
                .flatMap(kind -> Stream.of(
                        arguments(kind.young[0], GOLDEN, "40"),
                        arguments(kind.young[1], CRYSTAL, "40"),
                        arguments(kind.adult[0], GOLDEN, "20 25"),
                        arguments(kind.adult[1], CRYSTAL, "20 25"),
                        arguments(kind.young[0], CRYSTAL, null),
                        arguments(kind.young[1], GOLDEN, null),
                        arguments(kind.adult[0], CRYSTAL, null),
                        arguments(kind.adult[1], GOLDEN, null)));
    }

    @ParameterizedTest(name = "{0} by {1} with {2}")
    @MethodSource("thoseThatStayAsTheyAre")
    void beast_shouldOnlyEat_whenTheSpiceDoesNotWork(int beastId, int skillId, String drawn) {
        feed(beastId, skillId, drawn);

        verifyNoInteractions(ai, spawns, scenes, tamedBeasts, drops);
    }

    private static Stream<Arguments> fullGrownOnes() {
        return Arrays.stream(Kind.values())
                .flatMap(kind -> Arrays.stream(kind.fullGrown).boxed())
                .flatMap(beastId -> Stream.of(
                        arguments(beastId, GOLDEN, GOLDEN_SPICE), arguments(beastId, CRYSTAL, CRYSTAL_SPICE)));
    }

    @ParameterizedTest(name = "{0} by {1}")
    @MethodSource("fullGrownOnes")
    void fullGrownBeast_shouldSpitTheSpiceOut(int beastId, int skillId, int spice) {
        final Npc beast = feed(beastId, skillId, null);

        verify(feeder).tell(ScriptText.BEAST_SPAT_OUT_FEED);
        verify(drops).drop(beast, feeder, spice, 1);
        verifyNoInteractions(ai, spawns, scenes, tamedBeasts);
    }

    @Test
    void beast_shouldNotEat_whatIsMeantForAnotherOne() {
        play.castBeside(feeder, play.npc(Kind.COUGAR.baby), play.npc(Kind.COUGAR.baby), skill(GOLDEN));

        around.verifyNoInteractions();
        verifyNoInteractions(ai, spawns, scenes, tamedBeasts, drops);
    }

    @Test
    void beast_shouldNotEat_whenTheSkillIsNoSpice() {
        play.cast(feeder, play.npc(Kind.COUGAR.baby), skill(SPICE_CAPSULE));

        around.verifyNoInteractions();
        verifyNoInteractions(ai, spawns, scenes, tamedBeasts, drops);
    }

    private static Stream<Arguments> thoseThatHaveARaiser() {
        return Arrays.stream(Kind.values())
                .flatMap(kind -> Stream.of(
                        arguments(kind.young[0], GOLDEN, "39", kind.adult[0]),
                        arguments(kind.young[1], CRYSTAL, "39", kind.adult[1]),
                        arguments(kind.adult[0], GOLDEN, "20 24", kind.fullGrown[0]),
                        arguments(kind.adult[1], CRYSTAL, "20 24", kind.fullGrown[1])));
    }

    @ParameterizedTest(name = "{0} by {1}")
    @MethodSource("thoseThatHaveARaiser")
    void beast_shouldGrowOnlyForItsRaiser(int beastId, int skillId, String drawn, int grownId) {
        final Npc beast = raised(beastId);
        final Npc grown = play.npc(grownId);
        when(spawns.spawn(grownId, PLACE)).thenReturn(grown);

        feed(stranger, beast, skillId, null);

        around.verify(() -> Replication.emit(beast, GestureShown.of(beast, EATS)));
        verifyNoInteractions(ai, spawns, scenes, tamedBeasts, drops);

        feed(feeder, beast, skillId, drawn);

        verify(spawns).despawn(beast);
        verify(ai).attack(grown, feeder, 99_999);
    }

    @ParameterizedTest(name = "{0} by {1}")
    @MethodSource("thoseThatHaveARaiser")
    void beast_shouldOnlyEat_whenNobodyHasRaisedIt(int beastId, int skillId) {
        final Npc beast = beast(beastId);

        feed(feeder, beast, skillId, null);

        around.verify(() -> Replication.emit(beast, GestureShown.of(beast, EATS)));
        verifyNoInteractions(ai, spawns, scenes, tamedBeasts, drops);
    }

    @Test
    void beast_shouldGrowOnce_whenItIsFedTwice() {
        final Npc baby = beast(Kind.COUGAR.baby);
        final int youngId = Kind.COUGAR.young[0];
        final Npc young = play.npc(youngId);
        when(spawns.spawn(youngId, PLACE)).thenReturn(young);
        doAnswer(_ -> when(baby.isDecayed()).thenReturn(true)).when(spawns).despawn(baby);

        feed(feeder, baby, GOLDEN, null);
        feed(stranger, baby, GOLDEN, null);

        around.verify(() -> Replication.emit(baby, GestureShown.of(baby, EATS)));
        verify(spawns).spawn(youngId, PLACE);
        verify(ai).attack(young, feeder, 99_999);
        verifyNoMoreInteractions(ai);
    }

    @Test
    void beast_shouldNotEat_whenItIsDead() {
        final Npc baby = beast(Kind.COUGAR.baby);
        when(baby.isDead()).thenReturn(true);

        feed(feeder, baby, GOLDEN, null);

        around.verifyNoInteractions();
        verifyNoInteractions(ai, spawns, scenes, tamedBeasts, drops);
    }

    /** The feeder feeds a beast of this kind; they have raised it themselves. */
    private Npc feed(int beastId, int skillId, String drawn) {
        final Npc beast = raised(beastId);

        feed(feeder, beast, skillId, drawn);

        around.verify(() -> Replication.emit(beast, GestureShown.of(beast, EATS)));
        return beast;
    }

    private void feed(Player player, Npc beast, int skillId, String drawn) {
        if (drawn != null) {
            Arrays.stream(drawn.split(" ")).map(Integer::valueOf).forEach(rolls::add);
        }

        play.cast(player, beast, skill(skillId));

        assertThat(rolls).isEmpty();
    }

    /** A young or an adult beast that the feeder has raised from a baby; any other as it stands in the world. */
    private Npc raised(int beastId) {
        for (Kind kind : Kind.values()) {
            for (int line = 0; line < 2; line++) {
                if (beastId == kind.young[line]) {
                    return raise(kind.baby, GOLDEN + line, null, beastId);
                }
                if (beastId == kind.adult[line]) {
                    return raise(kind.young[line], GOLDEN + line, "39", beastId);
                }
            }
        }
        return beast(beastId);
    }

    private Npc raise(int beastId, int skillId, String drawn, int nextId) {
        final Npc next = beast(nextId);
        when(spawns.spawn(nextId, PLACE)).thenReturn(next);
        feed(beastId, skillId, drawn);
        clearInvocations(ai, spawns, scenes);
        return next;
    }

    private Npc beast(int beastId) {
        final Npc beast = play.npc(beastId);
        when(beast.getLocation()).thenReturn(PLACE);
        return beast;
    }

    private static Skill skill(int skillId) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(skillId);
        return skill;
    }

    private void verifyTamed(int tamedId, int food, String name, int... abilities) {
        final List<SkillHolder> expected = Arrays.stream(abilities)
                .mapToObj(skillId -> new SkillHolder(skillId, 1))
                .toList();
        verify(tamedBeasts)
                .tame(
                        feeder,
                        PLACE,
                        Beast.builder()
                                .npcId(tamedId)
                                .food(food)
                                .name(name)
                                .abilities(expected)
                                .build());
    }
}
