/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Zones.CoreNaia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ServerValue;
import app.l2nx.highfive.script.ServerValuesFixture;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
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
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CoreNaiaTest {
    private static final int ELPY = 25_604;
    private static final int FIRE = 25_605;
    private static final int WATER = 25_606;
    private static final int WIND = 25_607;
    private static final int EARTH = 25_608;
    private static final int EPIDOS_OF_FIRE = 25_610;
    private static final int BASIC = 25_613;

    private static final int DOOR = 18_250_025;
    private static final int POISON = 200_100;
    private static final int PILLAR = 200_101;
    private static final Location PLACE_OF_THE_ELPY = new Location(-45_474, 247_450, -13_994, 49_152);
    private static final Location PLACE_OF_THE_FIRST = new Location(-45_464, 246_768, -14_210, 49_152);

    private static final ServerValue COMES_AT = ServerValue.named("TowerOfNaia", "elpyComesAt");
    private static final long NOW = WorldLoopExtension.WALL_START.toEpochMilli();

    private static final Duration SECOND = Duration.ofSeconds(1);
    private static final Duration LIFE_OF_A_SPORE = Duration.ofMinutes(1);
    private static final Duration LOOK = Duration.ofSeconds(3);

    /** Each is worth 2 of the 120 points that call Epidos. */
    private static final int KILLS_FOR_EPIDOS = 60;

    // A draw is told from the others by its bound.
    private static final int WAY = 6;
    private static final int ELEMENT_OR_LINE = 4;
    private static final int TO_SPEAK = 100;
    private static final int OPPOSITE = 1_000;

    // Per test, so that a date of one test does not come in another.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);
    private final Dice dice = new Dice();
    private final List<Born> born = new ArrayList<>();
    private final Map<Integer, Npc> world = new HashMap<>();
    private final Set<Npc> arrived = new HashSet<>();
    private final Map<Integer, Boolean> zones = new HashMap<>();
    private final Map<Integer, Boolean> openDoors = new HashMap<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private FixedClockBinding clock;
    private ScriptPlay play;
    private Player player;
    private int nextHandle = 1_000;
    private int announced;

    private record Born(int npcId, Location place, Attackable npc) {}

    /** Without a number laid by the test a random element is fire, and nobody speaks. */
    private static final class Dice implements RandomGenerator {
        private final Map<Integer, Deque<Integer>> laid = new HashMap<>();
        private final Map<Integer, Integer> asked = new HashMap<>();
        private int secondsUntilTheElpy = 43_200;

        private void lay(int bound, Integer... draws) {
            laid.computeIfAbsent(bound, _ -> new ArrayDeque<>()).addAll(List.of(draws));
        }

        private int asked(int bound) {
            return asked.getOrDefault(bound, 0);
        }

        @Override
        public long nextLong() {
            throw new AssertionError("a draw the test does not know");
        }

        @Override
        public int nextInt(int bound) {
            assertThat(bound).isIn(WAY, ELEMENT_OR_LINE, TO_SPEAK, OPPOSITE);
            asked.merge(bound, 1, Integer::sum);
            final Integer draw = laid.getOrDefault(bound, new ArrayDeque<>()).poll();
            if (draw != null) {
                return draw;
            }
            return bound == TO_SPEAK ? 99 : 0;
        }

        @Override
        public int nextInt(int origin, int bound) {
            assertThat(List.of(origin, bound)).containsExactly(43_200, 216_001);
            return secondsUntilTheElpy;
        }
    }

    @BeforeEach
    void setUp() {
        ServerValuesFixture.startEmpty();
        clock = FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice);
        stubTheWorld();
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            final Attackable npc = npc(call.getArgument(0));
            born.add(new Born(npc.getId(), call.getArgument(1), npc));
            return npc;
        });
        doAnswer(call -> {
                    final Npc gone = call.getArgument(0);
                    world.remove(gone.getObjectId());
                    Lives.end(gone);
                    return null;
                })
                .when(spawns)
                .despawn(any());
        when(movements.isAtHome(any())).thenAnswer(call -> arrived.contains(call.<Npc>getArgument(0)));
        play = new ScriptPlay(new CoreNaia(ScriptPlay.dates(), movements, ai, spawns, speech, ScriptPlay.timers()));
        player = play.player();
    }

    private void stubTheWorld() {
        final MockedStatic<World> objects = mockStatic(World.class);
        objects.when(() -> World.findObject(anyInt())).thenAnswer(call -> world.get(call.<Integer>getArgument(0)));
        statics.add(objects);

        final ZoneManager manager = mock(ZoneManager.class);
        when(manager.getZoneById(anyInt())).thenAnswer(call -> zone(call.getArgument(0)));
        final MockedStatic<ZoneManager> managers = mockStatic(ZoneManager.class);
        managers.when(ZoneManager::getInstance).thenReturn(manager);
        statics.add(managers);

        final MockedStatic<Doors> doors = mockStatic(Doors.class);
        doors.when(() -> Doors.get(anyInt())).thenAnswer(call -> door(call.getArgument(0)));
        doors.when(() -> Doors.open(any()))
                .thenAnswer(call -> openDoors.put(call.<Door>getArgument(0).getId(), true));
        doors.when(() -> Doors.close(any()))
                .thenAnswer(call -> openDoors.put(call.<Door>getArgument(0).getId(), false));
        statics.add(doors);
    }

    private ZoneType zone(int zoneId) {
        final ZoneType zone = mock(ZoneType.class);
        doAnswer(call -> zones.put(zoneId, call.getArgument(0))).when(zone).setEnabled(anyBoolean());
        return zone;
    }

    private static Door door(int doorId) {
        final Door door = mock(Door.class);
        when(door.getId()).thenReturn(doorId);
        return door;
    }

    @AfterEach
    void tearDown() {
        play.close();
        statics.forEach(MockedStatic::close);
        clock.close();
    }

    private Attackable npc(int npcId) {
        final Attackable npc = play.npc(npcId);
        final int handle = nextHandle++;
        when(npc.getObjectId()).thenReturn(handle);
        world.put(handle, npc);
        return npc;
    }

    /** The server tells of a spawn in the pass after it. */
    private void announce() {
        while (announced < born.size()) {
            play.spawn(born.get(announced++).npc());
        }
    }

    private void pass(Duration time) {
        play.pass(time);
        announce();
    }

    private void slay(Attackable npc) {
        when(npc.isDead()).thenReturn(true);
        play.kill(player, npc);
    }

    /** Of these the challenge has brought none. */
    private void slay(int npcId, int count) {
        for (int i = 0; i < count; i++) {
            slay(npc(npcId));
        }
    }

    private List<Attackable> bornOf(int npcId) {
        return born.stream().filter(one -> one.npcId() == npcId).map(Born::npc).toList();
    }

    private List<Integer> idsAfter(int count) {
        return born.subList(count, born.size()).stream().map(Born::npcId).toList();
    }

    private boolean isGone(Npc npc) {
        return !world.containsKey(npc.getObjectId());
    }

    private void begin() {
        play.start();
        announce();
        slay(bornOf(ELPY).getFirst());
        announce();
    }

    /** The first ten spores are dead, and nobody is told of it. */
    private void beginAlone() {
        begin();
        bornOf(BASIC).forEach(spore -> when(spore.isDead()).thenReturn(true));
    }

    private void assertOver() {
        assertThat(zones).containsEntry(POISON, false).containsEntry(PILLAR, true);
    }

    @Nested
    class Elpy {
        @Test
        void start_shouldBringHerAtOnce_whenNoDateIsStored() {
            play.start();

            assertThat(born).extracting(Born::npcId, Born::place).containsExactly(tuple(ELPY, PLACE_OF_THE_ELPY));
            assertOver();
        }

        @Test
        void start_shouldWaitForTheStoredDate() {
            WorldLoopExtension.runInPass(
                    () -> COMES_AT.set(NOW + Duration.ofHours(1).toMillis()));
            play.start();

            pass(Duration.ofHours(1).minus(SECOND));
            assertThat(born).isEmpty();
            pass(SECOND);

            assertThat(idsAfter(0)).containsExactly(ELPY);
        }

        @Test
        void start_shouldBringHerSoon_whenTheStoredDateHasPassed() {
            WorldLoopExtension.runInPass(() -> COMES_AT.set(NOW - 1));
            play.start();

            pass(SECOND);

            assertThat(idsAfter(0)).containsExactly(ELPY);
        }

        @Test
        void spawn_shouldOpenTheCore() {
            play.start();

            announce();

            assertThat(openDoors).containsExactly(Map.entry(DOOR, true));
            assertThat(zones).containsEntry(POISON, false).containsEntry(PILLAR, false);
        }

        @Test
        void kill_shouldCloseTheCore_andFillItWithPoisonAndSpores() {
            begin();

            assertThat(openDoors).containsExactly(Map.entry(DOOR, false));
            assertThat(zones).containsEntry(POISON, true);
            assertThat(born.subList(1, born.size())).hasSize(10).allSatisfy(spore -> {
                assertThat(spore.npcId()).isEqualTo(BASIC);
                assertThat(spore.place()).isEqualTo(PLACE_OF_THE_FIRST);
            });
        }

        @ParameterizedTest(name = "{0} seconds")
        @ValueSource(ints = {43_200, 216_000})
        void kill_shouldBringHerBack_atADrawnDateThatIsStored(int seconds) {
            dice.secondsUntilTheElpy = seconds;
            begin();
            assertThat(WorldLoopExtension.callInPass(COMES_AT::get)).isEqualTo(NOW + (seconds * 1_000L));

            pass(Duration.ofSeconds(seconds).minus(SECOND));
            assertThat(bornOf(ELPY)).hasSize(1);
            pass(SECOND);

            assertThat(bornOf(ELPY)).hasSize(2);
        }
    }

    @Nested
    class Running {
        @ParameterizedTest(name = "way {0}")
        @CsvSource({
            "0, -46080, 246368, -14183",
            "1, -44816, 246368, -14183",
            "2, -44224, 247440, -14184",
            "3, -44896, 248464, -14183",
            "4, -46064, 248544, -14183",
            "5, -46720, 247424, -14183"
        })
        void spawn_shouldSendTheSporeToOneOfSixPlaces_whoeverHasBroughtIt(int way, int x, int y, int z) {
            begin();
            final Attackable spore = npc(WIND);
            dice.lay(WAY, way);

            play.spawn(spore);

            final Location place = new Location(x, y, z);
            verify(movements).walk(spore);
            verify(spawns).moveSpawnPoint(spore, place);
            verify(movements).moveTo(spore, place);
        }

        @Test
        void basicSpore_shouldVanishAfterAMinute_onceTwoOfAnyElementHaveCome() {
            beginAlone();
            final Attackable basic = npc(BASIC);
            play.spawn(basic);
            final int before = born.size();
            dice.lay(ELEMENT_OR_LINE, 1, 3);

            pass(LIFE_OF_A_SPORE.minus(SECOND));
            assertThat(idsAfter(before)).isEmpty();
            pass(SECOND);

            assertThat(born.subList(before, born.size()))
                    .extracting(Born::npcId, Born::place)
                    .containsExactly(tuple(WATER, PLACE_OF_THE_ELPY), tuple(EARTH, PLACE_OF_THE_ELPY));
            final InOrder order = inOrder(spawns);
            order.verify(spawns).spawn(EARTH, PLACE_OF_THE_ELPY);
            order.verify(spawns).despawn(basic);
        }

        @Test
        void kill_shouldBringTwoOfAnyElement_forABasicSpore() {
            begin();
            final int before = born.size();
            dice.lay(ELEMENT_OR_LINE, 2, 0);

            slay(bornOf(BASIC).getFirst());

            assertThat(idsAfter(before)).containsExactly(WIND, FIRE);
        }

        @ParameterizedTest(name = "{1} after {0}")
        @CsvSource({"25605, 25606", "25606, 25605", "25607, 25608", "25608, 25607"})
        void sporeOfAnElement_shouldVanishAfterAMinute_onceItsOppositeHasCome(int spore, int opposite) {
            beginAlone();
            final Attackable vanishing = npc(spore);
            play.spawn(vanishing);
            final int before = born.size();

            pass(LIFE_OF_A_SPORE);

            assertThat(born.subList(before, born.size()))
                    .extracting(Born::npcId, Born::place)
                    .containsExactly(tuple(opposite, PLACE_OF_THE_ELPY));
            assertThat(isGone(vanishing)).isTrue();
        }

        @Test
        void deadSpore_shouldNotVanish() {
            beginAlone();
            final int before = born.size();

            pass(LIFE_OF_A_SPORE);

            assertThat(idsAfter(before)).isEmpty();
            verify(spawns, never()).despawn(any());
        }
    }

    @Nested
    class GivenUp {
        private void letVanish(int count) {
            for (int i = 0; i < count; i++) {
                play.spawn(npc(FIRE));
            }
            pass(LIFE_OF_A_SPORE);
        }

        @Test
        void challenge_shouldGoOn_when599HaveVanished() {
            beginAlone();
            final int before = born.size();
            letVanish(599);
            assertThat(idsAfter(before)).hasSize(599).containsOnly(WATER);

            slay(WIND, 1);

            assertThat(idsAfter(before)).hasSize(600);
        }

        @Test
        void challenge_shouldHearNoKill_when600HaveVanished_andEndAMinuteLater() {
            beginAlone();
            final int before = born.size();
            letVanish(600);
            assertThat(idsAfter(before)).as("none for the last").hasSize(599);

            slay(WIND, 1);
            slay(BASIC, 1);
            assertThat(idsAfter(before)).hasSize(599);
            pass(LIFE_OF_A_SPORE.minus(SECOND));
            assertThat(bornOf(WATER)).noneMatch(CoreNaiaTest.this::isGone);
            assertThat(zones).containsEntry(POISON, true);
            pass(SECOND);

            assertThat(bornOf(WATER)).allMatch(CoreNaiaTest.this::isGone);
            assertOver();
        }

        @Test
        void end_shouldSpareWhoHasTheHandleOfADecayedSpore() {
            beginAlone();
            letVanish(600);
            final Attackable stranger = npc(ELPY);
            world.put(bornOf(WATER).getFirst().getObjectId(), stranger);

            pass(LIFE_OF_A_SPORE);

            verify(spawns, never()).despawn(stranger);
        }

        @Test
        void kill_shouldMakeUpForOneThatHasVanished() {
            beginAlone();
            final int before = born.size();
            slay(FIRE, 1);
            announce();

            letVanish(599);

            assertThat(idsAfter(before))
                    .as("one for the kill, and one for each of 600")
                    .hasSize(601);
        }
    }

    @Nested
    class Scales {
        @ParameterizedTest(name = "{1} {2}")
        @CsvSource({"0, 25605, Fire", "1, 25606, Water", "2, 25607, Wind", "3, 25608, Earth"})
        void livingSporesOfTheElement_shouldSpeak_atTwentyPoints(int element, int npcId, String name) {
            begin();
            dice.lay(ELEMENT_OR_LINE, element, element, element, element, element, element);
            bornOf(BASIC).subList(0, 3).forEach(CoreNaiaTest.this::slay);
            final List<Attackable> spores = bornOf(npcId);
            when(spores.get(4).isDead()).thenReturn(true);
            npc(npcId);
            final int another = (element + 1) % 4;
            for (int i = 0; i < 9; i++) {
                dice.lay(ELEMENT_OR_LINE, another);
                slay(npcId, 1);
            }
            verifyNoInteractions(speech);
            dice.lay(TO_SPEAK, 49);
            dice.lay(ELEMENT_OR_LINE, 0, 1, 2, 3);

            slay(spores.get(5));

            verify(speech).say(spores.get(0), NpcStringId.IT_S_S1, name);
            verify(speech).say(spores.get(1), NpcStringId.S1_IS_STRONG, name);
            verify(speech).say(spores.get(2), NpcStringId.IT_S_ALWAYS_S1, name);
            verify(speech).say(spores.get(3), NpcStringId.S1_WON_T_DO, name);
            verifyNoMoreInteractions(speech);
        }

        @Test
        void spores_shouldStaySilent_whenTheDrawIs50() {
            begin();
            slay(bornOf(BASIC).getFirst());
            slay(FIRE, 9);
            dice.lay(TO_SPEAK, 50);

            slay(FIRE, 1);

            assertThat(dice.asked(TO_SPEAK)).isEqualTo(1);
            verifyNoInteractions(speech);
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(ints = {FIRE, WATER})
        void spores_shouldGetFiveChancesToSpeak_onEitherSide(int spore) {
            begin();

            slay(spore, 49);
            assertThat(dice.asked(TO_SPEAK)).isEqualTo(4);
            slay(spore, 1);
            assertThat(dice.asked(TO_SPEAK)).as("at 100").isEqualTo(5);
            slay(spore, 10);

            assertThat(dice.asked(TO_SPEAK)).as("not at 120").isEqualTo(5);
        }

        @Test
        void spores_shouldGetNoChanceToSpeak_whenTheScaleIsLevel() {
            begin();

            slay(FIRE, 1);
            slay(WATER, 1);

            assertThat(dice.asked(TO_SPEAK)).isZero();
        }

        @ParameterizedTest(name = "{0}: a draw of {1} brings {2}")
        @CsvSource({
            "25605, 201, 25606",
            "25605, 200, 25608",
            "25606, 201, 25605",
            "25606, 200, 25608",
            "25607, 201, 25608",
            "25608, 201, 25607"
        })
        void kill_shouldBringTheOpposite_whenTheScaleLeansAndTheDrawIsAbove200(int spore, int draw, int next) {
            begin();
            final int before = born.size();
            dice.lay(OPPOSITE, draw);
            dice.lay(ELEMENT_OR_LINE, 3);

            slay(spore, 1);

            assertThat(idsAfter(before)).containsExactly(next);
        }

        @ParameterizedTest(name = "{0} after {1}: {2}")
        @CsvSource({"25605, 25606, 0", "25606, 25605, 1", "25607, 25608, 0", "25608, 25607, 1"})
        void levelScale_shouldLeanForWaterAndEarthOnly(int spore, int before, int draws) {
            begin();
            slay(before, 1);
            final int asked = dice.asked(OPPOSITE);

            slay(spore, 1);

            assertThat(dice.asked(OPPOSITE) - asked).isEqualTo(draws);
        }

        @ParameterizedTest(name = "{0}, with {1} between")
        @CsvSource({"25605, 25607", "25606, 25608", "25607, 25605", "25608, 25606"})
        void killOnTheOtherScale_shouldTakeOnePointBack(int spore, int other) {
            begin();
            slay(spore, KILLS_FOR_EPIDOS - 1);
            slay(other, 1);
            final int before = born.size();

            slay(spore, 1);
            assertThat(idsAfter(before)).as("at 119").hasSize(1);
            slay(spore, 1);

            assertThat(idsAfter(before)).as("at 121").hasSize(1);
        }
    }

    @Nested
    class Gathering {
        private void gather(int spore) {
            slay(spore, KILLS_FOR_EPIDOS - 1);
            announce();
            slay(spore, 1);
        }

        @ParameterizedTest(name = "{0} calls {1}")
        @CsvSource({
            "25605, 25610, -45488, 246768, -14183",
            "25606, 25609, -44767, 247419, -14183",
            "25607, 25612, -46207, 247417, -14183",
            "25608, 25611, -45462, 248174, -14183"
        })
        void livingSpores_shouldWalkToThePlaceOfTheSlain_andBecomeEpidos(int spore, int epidos, int x, int y, int z) {
            begin();
            gather(spore);

            final Location place = new Location(x, y, z);
            final List<Npc> living =
                    world.values().stream().filter(npc -> !npc.isDead()).toList();
            assertThat(living).hasSize(10 + KILLS_FOR_EPIDOS - 1).allSatisfy(one -> {
                verify(ai).pause(one);
                verify(ai).letWander(one, false);
                verify(movements).moveTo(one, place);
                verify(spawns).moveSpawnPoint(one, place);
            });
            arrived.addAll(living);
            final int before = born.size();
            pass(LOOK);
            pass(LOOK);

            assertThat(born.subList(before, born.size()))
                    .extracting(Born::npcId, Born::place)
                    .containsExactly(tuple(epidos, place));
            assertThat(living).allMatch(CoreNaiaTest.this::isGone);
            assertOver();
        }

        @Test
        void look_shouldWaitForTheTenth() {
            begin();
            gather(FIRE);
            final List<Attackable> spores = bornOf(BASIC);
            arrived.addAll(spores.subList(0, 9));

            pass(LOOK);
            assertThat(spores.subList(0, 9)).allMatch(CoreNaiaTest.this::isGone);
            pass(LOOK);
            pass(LOOK);
            assertThat(bornOf(EPIDOS_OF_FIRE)).isEmpty();
            arrived.add(spores.getLast());
            pass(LOOK);
            assertThat(bornOf(EPIDOS_OF_FIRE)).isEmpty();
            pass(LOOK);

            assertThat(bornOf(EPIDOS_OF_FIRE)).hasSize(1);
            assertThat(bornOf(FIRE)).allMatch(CoreNaiaTest.this::isGone);
        }

        @Test
        void look_shouldWaitForNoBasicSporeThatWasSlainOnItsWay() {
            begin();
            gather(FIRE);
            bornOf(FIRE).forEach(CoreNaiaTest.this::slay);
            final List<Attackable> basic = bornOf(BASIC);
            slay(basic.getFirst());
            arrived.addAll(basic.subList(1, 9));

            pass(LOOK);
            pass(LOOK);
            assertThat(bornOf(EPIDOS_OF_FIRE)).isEmpty();
            arrived.add(basic.getLast());
            pass(LOOK);
            pass(LOOK);

            assertThat(bornOf(EPIDOS_OF_FIRE)).hasSize(1);
            assertOver();
        }

        @Test
        void look_shouldCallEpidos_whenNoSporeIsLeft() {
            begin();
            bornOf(BASIC).forEach(CoreNaiaTest.this::slay);
            gather(FIRE);

            bornOf(FIRE).forEach(CoreNaiaTest.this::slay);
            pass(LOOK);

            assertThat(born.getLast().npcId()).isEqualTo(EPIDOS_OF_FIRE);
        }

        @Test
        void epidos_shouldComeAlone_whenASporeWasBornInTheSamePass() {
            begin();
            slay(FIRE, KILLS_FOR_EPIDOS);

            announce();
            arrived.addAll(bornOf(BASIC));
            pass(LOOK);
            pass(LOOK);

            assertThat(bornOf(EPIDOS_OF_FIRE)).hasSize(1);
            assertThat(bornOf(FIRE)).hasSize(KILLS_FOR_EPIDOS - 1).allMatch(CoreNaiaTest.this::isGone);
        }

        @Test
        void kill_shouldBringNobody() {
            begin();
            gather(FIRE);
            final int before = born.size();

            slay(bornOf(BASIC).getFirst());
            slay(bornOf(FIRE).getFirst());

            assertThat(idsAfter(before)).isEmpty();
        }

        @Test
        void spore_shouldNotVanishByItself() {
            begin();
            gather(FIRE);

            pass(LIFE_OF_A_SPORE);

            assertThat(bornOf(BASIC)).noneMatch(CoreNaiaTest.this::isGone);
        }
    }

    @Nested
    class Quiet {
        @Test
        void spores_shouldNeitherWalkNorBringOthers() {
            play.start();
            announce();
            final int before = born.size();
            final Attackable minionOfEpidos = npc(WATER);

            play.spawn(minionOfEpidos);
            slay(minionOfEpidos);
            slay(BASIC, 1);

            assertThat(idsAfter(before)).isEmpty();
            verifyNoInteractions(movements);
        }

        @Test
        void nextChallenge_shouldBeginAtZero() {
            begin();
            slay(FIRE, KILLS_FOR_EPIDOS);
            arrived.addAll(bornOf(BASIC));
            pass(LOOK);
            pass(LOOK);
            assertThat(bornOf(EPIDOS_OF_FIRE)).hasSize(1);

            pass(Duration.ofHours(12));
            slay(bornOf(ELPY).getLast());
            final int before = born.size();
            slay(FIRE, KILLS_FOR_EPIDOS - 1);
            assertThat(idsAfter(before)).hasSize(KILLS_FOR_EPIDOS - 1);
            slay(FIRE, 1);

            assertThat(idsAfter(before)).as("they gather").hasSize(KILLS_FOR_EPIDOS - 1);
        }
    }
}
