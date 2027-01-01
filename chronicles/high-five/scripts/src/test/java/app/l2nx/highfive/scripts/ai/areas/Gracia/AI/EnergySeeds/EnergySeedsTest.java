/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.EnergySeeds;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.zone.type.ScriptZone;
import app.l2nx.highfive.gracia.GraciaSeedsFixture;
import app.l2nx.highfive.gracia.SeedOfDestruction;
import app.l2nx.highfive.gracia.SeedOfDestructionStageBegan;
import app.l2nx.highfive.gracia.SeedOfInfinity;
import app.l2nx.highfive.gracia.SeedOfInfinityStageBegan;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureZoneEnter;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00692_HowtoOpposeEvil.Q00692_HowtoOpposeEvil;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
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
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class EnergySeedsTest {
    private static final int WATER = 18_678;
    private static final int DARKNESS = 18_683;
    private static final int STABILIZED_SEED = 32_542;
    private static final int CENTER_TUMOR = 32_547;
    private static final int TEMPORARY_TELEPORTER = 32_602;
    private static final int COLLECTION = 5_780;

    private static final int DESTRUCTION_ZONE = 60_009;
    private static final int INFINITY_ZONE = 60_010;
    private static final Location GATE_OF_DESTRUCTION = new Location(-248_717, 250_260, 4_337);
    private static final Location GATE_OF_INFINITY = new Location(-183_285, 205_996, -12_896);

    private static final int ALL_OF_INFINITY = 116 + 22 + 1;
    private static final int ALL_OF_ANNIHILATION = 54 + 66 + 79;
    private static final int MISS = 99;
    private static final Duration UNTIL_ALL_ARE_BACK = Duration.ofMinutes(12);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final SeedPlaces places = new SeedPlaces();
    private final Spawns spawns = mock(Spawns.class);
    private final Items items = mock(Items.class);
    private final Quests quests = mock(Quests.class);
    private final Monster monster = mock(Monster.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Movements movements = mock(Movements.class);
    private final Dice dice = new Dice();
    private final Map<Npc, Standing> standing = new LinkedHashMap<>();
    private final Map<Integer, ScriptZone> zones = new LinkedHashMap<>();
    private final List<AutoCloseable> bindings = new ArrayList<>();
    private ScriptPlay play;
    private Player gatherer;

    private record Standing(int npcId, Location place) {}

    /** What is drawn of a hundred is for the test to say, and misses otherwise; of everything else the first or the last comes. */
    private static final class Dice implements RandomGenerator {
        private final Queue<Integer> ofAHundred = new ArrayDeque<>();
        private int otherwise = MISS;
        private boolean drawsTheLast;

        @Override
        public long nextLong() {
            throw new UnsupportedOperationException();
        }

        @Override
        public int nextInt(int bound) {
            if (bound == 100) {
                return ofAHundred.isEmpty() ? otherwise : ofAHundred.remove();
            }
            return nextInt(0, bound);
        }

        @Override
        public int nextInt(int origin, int bound) {
            return drawsTheLast ? bound - 1 : origin;
        }
    }

    @BeforeEach
    void setUp() {
        bindings.add(FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice));
        GraciaSeedsFixture.startAnew();
        stageTheZones();
        stageTheWorld();
        play = new ScriptPlay(new EnergySeeds(
                new SeedOfInfinity(),
                new SeedOfDestruction(spawns),
                spawns,
                items,
                quests,
                ai,
                movements,
                ScriptPlay.timers()));
        bindings.add(play);
        gatherer = play.player();
        isAtStep(0);
    }

    private void stageTheZones() {
        final ZoneManager manager = mock(ZoneManager.class);
        for (int id : List.of(DESTRUCTION_ZONE, INFINITY_ZONE)) {
            final ScriptZone zone = WorldLoopExtension.callInPass(() -> new ScriptZone(id));
            zones.put(id, zone);
            when(manager.getZoneById(id)).thenReturn(zone);
            when(manager.getZoneById(id, ScriptZone.class)).thenReturn(zone);
        }
        final MockedStatic<ZoneManager> managers = mockStatic(ZoneManager.class);
        managers.when(ZoneManager::getInstance).thenReturn(manager);
        bindings.add(managers);
    }

    private void stageTheWorld() {
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> come(call.getArgument(0), call.getArgument(1)));
        when(spawns.findAll(anyInt()))
                .thenAnswer(call -> standing.entrySet().stream()
                        .filter(one -> one.getValue().npcId() == call.<Integer>getArgument(0))
                        .map(Map.Entry::getKey)
                        .toList());
        when(spawns.summonWithoutHome(anyInt(), any())).thenReturn(monster);
        doAnswer(call -> {
                    standing.remove(call.<Npc>getArgument(0));
                    Lives.end(call.<Npc>getArgument(0));
                    return null;
                })
                .when(spawns)
                .despawn(any());
    }

    private Npc come(int npcId, Location place) {
        final Npc npc = play.npc(npcId);
        when(npc.getLocation()).thenReturn(place);
        standing.put(npc, new Standing(npcId, place));
        return npc;
    }

    @AfterEach
    void releaseWorld() throws Exception {
        for (AutoCloseable binding : bindings.reversed()) {
            binding.close();
        }
    }

    private void infinityBegins(int stage) {
        GraciaSeedsFixture.infinityIsAt(stage);
        play.happens(new SeedOfInfinityStageBegan(stage));
    }

    private void destructionBegins(int stage) {
        GraciaSeedsFixture.destructionIsAt(stage);
        play.happens(new SeedOfDestructionStageBegan(stage));
    }

    private void isAtStep(int step) {
        final QuestProgress progress = mock(QuestProgress.class);
        when(progress.isAtStep(step)).thenReturn(true);
        when(quests.of(gatherer, Q00692_HowtoOpposeEvil.class)).thenReturn(progress);
    }

    private void passes(int count) {
        for (int i = 0; i < count; i++) {
            play.pass(Duration.ofMillis(10));
        }
    }

    private List<Integer> idsOfAll() {
        return standing.values().stream().map(Standing::npcId).toList();
    }

    private static boolean isEnergySeed(int npcId) {
        return (npcId >= WATER) && (npcId <= DARKNESS);
    }

    private Npc firstEnergySeedOf(Seed seed) {
        final List<Location> ofTheSeed =
                places.of(seed).stream().map(Place::where).toList();
        return standing.entrySet().stream()
                .filter(one -> isEnergySeed(one.getValue().npcId())
                        && ofTheSeed.contains(one.getValue().place()))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElseThrow();
    }

    private static Skill skill(int id) {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(id);
        return skill;
    }

    private void collect(Npc energy, int... draws) {
        for (int draw : draws) {
            dice.ofAHundred.add(draw);
        }
        play.cast(gatherer, energy, skill(COLLECTION));
        assertThat(dice.ofAHundred).as("draws nobody asked for").isEmpty();
    }

    private void assertEachPlaceOf(Seed seed) {
        assertThat(standing.values())
                .extracting(Standing::place)
                .containsExactlyInAnyOrderElementsOf(
                        places.of(seed).stream().map(Place::where).toList());
    }

    /** Each look at the clock is a millisecond later, and an interval has five of them. */
    private static void fillInPortions() {
        final long[] now = new long[1];
        WorldLoopExtension.runInPass(() -> MassWork.swap(new MassWork(() -> now[0] += 1_000_000)));
    }

    @Nested
    class Growing {
        @Test
        void openSeedOfInfinity_shouldHaveOneAtEachPlace_untilItCloses() {
            infinityBegins(3);
            passes(3);
            assertThat(idsOfAll().stream().filter(EnergySeedsTest::isEnergySeed))
                    .hasSize(116);
            assertThat(idsOfAll().stream().filter(id -> id == STABILIZED_SEED)).hasSize(22);
            assertThat(idsOfAll().stream().filter(id -> id == CENTER_TUMOR)).hasSize(1);
            assertEachPlaceOf(Seed.INFINITY);

            infinityBegins(4);
            passes(3);

            assertThat(standing).isEmpty();
        }

        @Test
        void openSeedOfDestruction_shouldHaveOneAtEachPlace_untilItCloses() {
            destructionBegins(2);
            passes(3);
            assertThat(idsOfAll().stream().filter(EnergySeedsTest::isEnergySeed))
                    .hasSize(100);
            assertThat(idsOfAll().stream().filter(id -> id == TEMPORARY_TELEPORTER))
                    .hasSize(2);
            assertEachPlaceOf(Seed.DESTRUCTION);

            destructionBegins(1);
            passes(3);

            assertThat(standing).isEmpty();
        }

        @Test
        void start_shouldFillTheSeedOfAnnihilation_andLeaveTheClosedOnesEmpty() {
            play.start();
            passes(3);

            assertThat(standing).hasSize(ALL_OF_ANNIHILATION);
            assertThat(idsOfAll()).allMatch(EnergySeedsTest::isEnergySeed);
        }

        @Test
        void start_shouldFillASeedThatIsOpen() {
            GraciaSeedsFixture.infinityIsAt(3);

            play.start();
            passes(3);

            assertThat(standing).hasSize(ALL_OF_ANNIHILATION + ALL_OF_INFINITY);
        }

        @Test
        void place_shouldHaveOneOfItsNpcs_byChance() {
            dice.drawsTheLast = true;
            destructionBegins(2);
            passes(3);

            final Place first = places.of(Seed.DESTRUCTION).getFirst();
            assertThat(standing.values())
                    .contains(new Standing(first.npcIds().getLast(), first.where()))
                    .doesNotContain(new Standing(first.npcIds().getFirst(), first.where()));
        }

        @Test
        void seedThatCloses_shouldLeaveTheOthersAlone() {
            play.start();
            infinityBegins(3);
            passes(3);
            destructionBegins(2);
            passes(3);
            final Npc ofSomebodyElse = come(WATER, new Location(1, 2, 3));

            destructionBegins(1);
            passes(3);

            assertThat(standing)
                    .hasSize(ALL_OF_ANNIHILATION + ALL_OF_INFINITY + 1)
                    .containsKey(ofSomebodyElse);
        }

        @Test
        void openSeed_shouldBeFilledInPortions_andStayEmpty_whenItClosesMeanwhile() {
            fillInPortions();
            infinityBegins(3);
            passes(5);
            assertThat(standing).hasSizeBetween(1, 60);

            infinityBegins(4);
            passes(200);

            assertThat(standing).isEmpty();
        }

        @Test
        void openSeed_shouldHaveOneAtEachPlace_whenItOpensAgainBeforeAllHaveAppeared() {
            fillInPortions();
            infinityBegins(3);
            passes(5);

            infinityBegins(4);
            infinityBegins(3);
            passes(400);

            assertEachPlaceOf(Seed.INFINITY);
        }

        @Test
        void openSeed_shouldHaveOneAtEachPlace_whenItOpensAgainBeforeACollectedOneIsBack() {
            infinityBegins(3);
            passes(3);
            collect(firstEnergySeedOf(Seed.INFINITY));
            assertThat(standing).hasSize(ALL_OF_INFINITY - 1);

            infinityBegins(4);
            infinityBegins(3);
            passes(3);
            play.pass(UNTIL_ALL_ARE_BACK);

            assertEachPlaceOf(Seed.INFINITY);
        }

        @ParameterizedTest(name = "the last draw: {0}, after {1} ms")
        @CsvSource({"false, 480000", "true, 659999"})
        void collectedSeed_shouldBeBackAfterItsTime(boolean drawsTheLast, long millis) {
            infinityBegins(3);
            passes(3);
            dice.drawsTheLast = drawsTheLast;
            collect(firstEnergySeedOf(Seed.INFINITY));

            play.pass(Duration.ofMillis(millis - 1));
            assertThat(standing).hasSize(ALL_OF_INFINITY - 1);
            play.pass(Duration.ofMillis(1));

            assertEachPlaceOf(Seed.INFINITY);
        }

        @Test
        void collectedSeed_shouldNotComeBack_toASeedThatHasClosed() {
            infinityBegins(3);
            passes(3);
            collect(firstEnergySeedOf(Seed.INFINITY));

            infinityBegins(4);
            play.pass(UNTIL_ALL_ARE_BACK);

            assertThat(standing).isEmpty();
        }
    }

    @Nested
    class Collecting {
        private Npc energy;

        private void comesFrom(Seed seed) {
            infinityBegins(3);
            if (seed == Seed.DESTRUCTION) {
                destructionBegins(2);
            }
            play.start();
            passes(3);
            energy = firstEnergySeedOf(seed);
        }

        @ParameterizedTest(name = "{0} gives {1}")
        @CsvSource({
            "18678, 14016",
            "18679, 14015",
            "18680, 14017",
            "18681, 14018",
            "18682, 14020",
            "18683, 14019",
        })
        void gatherer_shouldGetAStoneOfTheElement(int npcId, int stone) {
            infinityBegins(3);
            passes(3);
            final Npc ofTheElement = spawns.findAll(npcId).getFirst();

            collect(ofTheElement);

            assertThat(standing).doesNotContainKey(ofTheElement);
            verify(gatherer).tell(MessageKey.YOUR_COLLECTION_HAS_SUCCEEDED);
            verify(items).give(gatherer, stone, 1);
        }

        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource({"32, 2", "33, 1"})
        void gatherer_shouldGetTwoStones_atAThirdOfTheTimes(int draw, int stones) {
            comesFrom(Seed.INFINITY);
            final int npcId = energy.getId();

            collect(energy, draw);

            assertThat(npcId).isEqualTo(WATER);
            verify(items).give(gatherer, 14_016, stones);
        }

        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource({"INFINITY, 13798", "DESTRUCTION, 13867", "BISTAKON, 15535", "REPTILIKON, 15535", "COKRAKON, 15535"})
        void gatherer_shouldFindSomethingForTheQuest_atItsThirdStep(Seed seed, int find) {
            comesFrom(seed);
            isAtStep(3);

            collect(energy, MISS, 59);

            verify(items).collect(gatherer, find, 1);
            verify(quests).playFound(gatherer);
        }

        @ParameterizedTest(name = "step {0}, draw {1}")
        @CsvSource({"3, 60", "2, ", "4, "})
        void gatherer_shouldFindNothing_atAnotherStepOrWithoutLuck(int step, Integer draw) {
            comesFrom(Seed.INFINITY);
            isAtStep(step);

            collect(energy, draw == null ? new int[] {MISS} : new int[] {MISS, draw});

            verify(items, never()).collect(any(), anyInt(), anyLong());
            verify(quests, never()).playFound(any());
        }

        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource({
            "BISTAKON, false, 22746",
            "BISTAKON, true, 22749",
            "REPTILIKON, false, 22754",
            "REPTILIKON, true, 22756",
            "COKRAKON, false, 22760",
            "COKRAKON, true, 22762"
        })
        void monster_shouldJumpOutOfTheSeed_andAttackTheGatherer(Seed seed, boolean drawsTheLast, int npcId) {
            comesFrom(seed);
            dice.drawsTheLast = drawsTheLast;
            final Location place = energy.getLocation();

            collect(energy, MISS, 49);

            verify(spawns).summonWithoutHome(npcId, place);
            verify(ai).attack(monster, gatherer);
        }

        @Test
        void monster_shouldStayAway_withoutTheLuckOfHalf() {
            comesFrom(Seed.BISTAKON);

            collect(energy, MISS, 50);

            verify(spawns, never()).summonWithoutHome(anyInt(), any());
        }

        @ParameterizedTest
        @ValueSource(strings = {"INFINITY", "DESTRUCTION"})
        void monster_shouldJumpOut_onlyInTheSeedOfAnnihilation(Seed seed) {
            comesFrom(seed);
            dice.otherwise = 0;

            collect(energy);

            verify(spawns, never()).summonWithoutHome(anyInt(), any());
        }

        @Test
        void monster_shouldGoAfterHalfAMinute_orOnceItFightsNoMore() {
            comesFrom(Seed.BISTAKON);
            collect(energy, MISS, 0);
            when(monster.isInCombat()).thenReturn(true);

            play.pass(Duration.ofSeconds(30));
            verify(spawns, never()).despawn(monster);
            when(monster.isInCombat()).thenReturn(false);
            play.pass(Duration.ofSeconds(30).minusMillis(1));
            verify(spawns, never()).despawn(monster);
            play.pass(Duration.ofMillis(1));

            verify(spawns).despawn(monster);
        }

        @Test
        void monster_shouldGoAfterHalfAMinute_whenItDoesNotFight() {
            comesFrom(Seed.BISTAKON);
            collect(energy, MISS, 0);

            play.pass(Duration.ofSeconds(30).minusMillis(1));
            verify(spawns, never()).despawn(monster);
            play.pass(Duration.ofMillis(1));

            verify(spawns).despawn(monster);
        }

        @Test
        void energySeedOfSomebodyElse_shouldVanishAndGiveNothing() {
            energy = come(WATER, new Location(1, 2, 3));

            play.cast(gatherer, energy, skill(COLLECTION));
            play.pass(UNTIL_ALL_ARE_BACK);

            assertThat(standing).isEmpty();
            verifyNoInteractions(items);
            verify(gatherer, never()).tell(any(MessageKey.class));
        }

        @Test
        void energySeed_shouldStay_whenTheSkillIsAnotherOneOrMeantForAnotherOne() {
            comesFrom(Seed.INFINITY);

            play.cast(gatherer, energy, skill(932));
            play.castBeside(gatherer, energy, play.npc(WATER), skill(COLLECTION));

            assertThat(standing).containsKey(energy);
            verifyNoInteractions(items);
        }

        @Test
        void energySeed_shouldGiveOnce_whenTwoCollectIt() {
            comesFrom(Seed.INFINITY);

            collect(energy);
            collect(energy);

            verify(items, times(1)).give(any(), anyInt(), anyLong());
        }

        @Test
        void energySeed_shouldGiveNothing_onceTheSeedIsClosed() {
            comesFrom(Seed.INFINITY);
            GraciaSeedsFixture.infinityIsAt(4);

            play.cast(gatherer, energy, skill(COLLECTION));

            assertThat(standing).doesNotContainKey(energy);
            verifyNoInteractions(items);
        }
    }

    @Nested
    class Clicking {
        @Test
        void temporaryTeleporter_shouldLeadToTheGateInTheOpenWorld() {
            when(gatherer.getInstanceId()).thenReturn(7);

            play.firstTalk(gatherer, play.npc(TEMPORARY_TELEPORTER));

            verify(movements).teleport(gatherer, GATE_OF_DESTRUCTION, 0);
        }

        @Test
        void energySeed_shouldAnswerNothing() {
            play.firstTalk(gatherer, play.npc(WATER));

            assertThat(play.pagesOf(gatherer)).isEmpty();
            verifyNoInteractions(movements);
        }
    }

    @Nested
    class KeptOut {
        private void comeInto(int zoneId, Creature creature) {
            final OnCreatureZoneEnter visit = new OnCreatureZoneEnter(creature, zones.get(zoneId));
            WorldLoopExtension.runInPass(() -> zones.get(zoneId)
                    .getListeners(visit.getType())
                    .forEach(listener -> listener.executeEvent(visit, null)));
        }

        @ParameterizedTest(name = "player {0}, game master {1}, reflection {2}: {3} times")
        @CsvSource({"true, false, 0, 1", "true, true, 0, 0", "true, false, 7, 0", "false, false, 0, 0"})
        void closedSeeds_shouldSendBackPlayersOfTheOpenWorld(
                boolean isPlayer, boolean isGameMaster, int reflection, int times) {
            when(gatherer.isPlayer()).thenReturn(isPlayer);
            when(gatherer.isGM()).thenReturn(isGameMaster);
            when(gatherer.getInstanceId()).thenReturn(reflection);

            comeInto(DESTRUCTION_ZONE, gatherer);
            comeInto(INFINITY_ZONE, gatherer);

            verify(movements, times(times)).teleport(gatherer, GATE_OF_DESTRUCTION);
            verify(movements, times(times)).teleport(gatherer, GATE_OF_INFINITY);
        }

        @Test
        void openSeeds_shouldLetPlayersIn() {
            when(gatherer.isPlayer()).thenReturn(true);

            GraciaSeedsFixture.destructionIsAt(2);
            comeInto(DESTRUCTION_ZONE, gatherer);
            GraciaSeedsFixture.infinityIsAt(3);
            comeInto(INFINITY_ZONE, gatherer);

            verifyNoInteractions(movements);
        }

        @Test
        void closedSeeds_shouldNameTheWayOut_forWhoWasSavedInside() {
            assertThat(wayOutOf(DESTRUCTION_ZONE)).isEqualTo(GATE_OF_DESTRUCTION);
            assertThat(wayOutOf(INFINITY_ZONE)).isEqualTo(GATE_OF_INFINITY);

            GraciaSeedsFixture.destructionIsAt(2);
            assertThat(wayOutOf(DESTRUCTION_ZONE)).isNull();
            GraciaSeedsFixture.infinityIsAt(3);
            assertThat(wayOutOf(INFINITY_ZONE)).isNull();
        }

        private Location wayOutOf(int zoneId) {
            return WorldLoopExtension.callInPass(() -> zones.get(zoneId).wayOutAtEntry(gatherer));
        }
    }
}
