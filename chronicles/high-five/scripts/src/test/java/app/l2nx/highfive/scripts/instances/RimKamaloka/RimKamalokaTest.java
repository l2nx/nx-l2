/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.instances.RimKamaloka;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.PcCafeSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.PcCafePoints;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableAttack;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.Builder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.PC_CAFE")
class RimKamalokaTest {
    private static final int PATHFINDER = 32_484;
    private static final int REWARDER = 32_485;
    private static final int RUN = 300_001;
    private static final int ESSENCE = 13_002;
    private static final Location BEFORE_THE_PATHFINDER = new Location(18_200, 146_000, -3_088);
    private static final Path PAGES = Path.of("data/scripts/instances/RimKamaloka");
    private static final Duration HUNT = Duration.ofMinutes(20);
    private static final Duration A_SECOND = Duration.ofSeconds(1);

    private static final String LINK = "3";
    private static final int TEMPLATE = 49;
    private static final int LEVEL = 40;
    private static final int KANABION = 22_461;
    private static final int DOPPLER = 22_462;
    private static final int VOIDER = 22_463;

    private static final int CALLS_THE_FIRST = 0;
    private static final int CALLS_NOBODY = 99;

    private static final List<Row> ROWS = List.of(
            row(46, 25, new Location(10025, -219868, -8021), 22452, 2, List.of(10839, 10838, 10837, 10836, 12824)),
            row(47, 30, new Location(15617, -219883, -8021), 22455, 3, List.of(10838, 10837, 10836, 10840, 12825)),
            row(48, 35, new Location(22742, -220079, -7802), 22458, 3, List.of(10841, 10842, 10843, 10844, 12826)),
            row(49, 40, new Location(8559, -212987, -7802), 22461, 5, List.of(10842, 10843, 10844, 10845, 12827)),
            row(50, 45, new Location(15867, -212994, -7802), 22464, 7, List.of(10846, 10847, 10848, 10849, 12828)),
            row(51, 50, new Location(23038, -213052, -8007), 22467, 8, List.of(10847, 10848, 10849, 10850, 12829)),
            row(52, 55, new Location(9139, -205132, -8007), 22470, 10, List.of(10851, 10852, 10853, 10854, 12830)),
            row(53, 60, new Location(15943, -205740, -8008), 22473, 12, List.of(10852, 10853, 10854, 10855, 12831)),
            row(54, 65, new Location(22343, -206237, -7991), 22476, 13, List.of(10856, 10857, 10858, 10859, 12832)),
            row(55, 70, new Location(41496, -219694, -8759), 22479, 15, List.of(10857, 10858, 10859, 10860, 12833)),
            row(56, 75, new Location(48137, -219716, -8759), 22482, 17, List.of(10861, 12834, 10862, 10863, 10864)));

    /** The timers of a run outlive its test. */
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final InstanceManager manager = mock(InstanceManager.class);
    private final Instance reflection = mock(Instance.class);
    private final Spawns spawns = mock(Spawns.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Movements movements = mock(Movements.class);
    private final Bag bag = new Bag();
    private final Life life = Lives.begin();
    private final List<Attackable> called = new ArrayList<>();
    private final List<AutoCloseable> bindings = new ArrayList<>();

    private InstanceWorld run;

    private int roll = CALLS_NOBODY;
    private MockedStatic<Reentries> locks;
    private ScriptPlay play;
    private Player player;

    @Builder(toBuilder = true)
    private record Row(int template, int level, Location entry, int kanabion, int essences, List<Integer> prizes) {
        private String link() {
            return String.valueOf(template - 46);
        }

        @Override
        public String toString() {
            return "level " + level;
        }
    }

    private static Row row(int template, int level, Location entry, int kanabion, int essences, List<Integer> prizes) {
        return Row.builder()
                .template(template)
                .level(level)
                .entry(entry)
                .kanabion(kanabion)
                .essences(essences)
                .prizes(prizes)
                .build();
    }

    static Stream<Row> rows() {
        return ROWS.stream();
    }

    @BeforeEach
    void setUp() {
        bindings.add(FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), this::dice));
        stageTheReflection();
        when(spawns.spawn(anyInt(), any(), eq(RUN))).thenAnswer(call -> {
            final Attackable npc = inside(call.getArgument(0));
            called.add(npc);
            return npc;
        });

        play = new ScriptPlay(new RimKamaloka(new Reflections(), ScriptPlay.timers(), spawns, ai, movements, bag));
        player = person();
        final MockedStatic<World> world = mockStatic(World.class);
        world.when(() -> World.getPlayer(player.getObjectId())).thenReturn(player);
        bindings.add(world);
        locks = mockStatic(Reentries.class);
        bindings.add(locks);
    }

    private RandomGenerator dice() {
        return new RandomGenerator() {
            @Override
            public long nextLong() {
                return 0;
            }

            @Override
            public int nextInt(int bound) {
                return roll;
            }
        };
    }

    private void stageTheReflection() {
        when(reflection.getId()).thenReturn(RUN);
        when(manager.createDynamicInstance(anyInt())).thenAnswer(call -> {
            when(reflection.getTemplateId()).thenReturn(call.getArgument(0));
            when(manager.getInstance(RUN)).thenReturn(reflection);
            return reflection;
        });
        doAnswer(call -> {
                    run = call.getArgument(0);
                    return null;
                })
                .when(manager)
                .addWorld(any());
        when(manager.getWorld(RUN)).thenAnswer(_ -> run);
        when(manager.getPlayerWorld(any()))
                .thenAnswer(call -> (run != null) && run.isAllowed(call.getArgument(0)) ? run : null);
        when(manager.lifeOf(RUN)).thenReturn(life);
        when(manager.timersOf(RUN)).thenAnswer(_ -> ScriptPlay.timers().with(life));
        final MockedStatic<InstanceManager> instances = mockStatic(InstanceManager.class);
        instances.when(InstanceManager::getInstance).thenReturn(manager);
        bindings.add(instances);
    }

    private Player person() {
        final Player person = play.player();
        final PlayerAppearance appearance = mock(PlayerAppearance.class);
        final GameClient client = mock(GameClient.class, RETURNS_DEEP_STUBS);
        when(appearance.getVisibleName()).thenReturn("Player");
        when(person.getAppearance()).thenReturn(appearance);
        when(person.getClient()).thenReturn(client);
        when(person.getObjectId()).thenReturn(1);
        when(person.getLevel()).thenReturn(LEVEL);
        when(person.getX()).thenReturn(BEFORE_THE_PATHFINDER.getX());
        when(person.getY()).thenReturn(BEFORE_THE_PATHFINDER.getY());
        when(person.getZ()).thenReturn(BEFORE_THE_PATHFINDER.getZ());
        doAnswer(call -> when(person.getInstanceId()).thenReturn(call.getArgument(1)))
                .when(person)
                .teleToLocation(any(), anyInt(), anyInt());
        WorldLoopExtension.runInPass(() -> Lives.begin(person));
        return person;
    }

    @AfterEach
    void tearDown() throws Exception {
        for (AutoCloseable binding : bindings.reversed()) {
            binding.close();
        }
        play.close();
    }

    private void enter() {
        play.click(player, PATHFINDER, LINK);
    }

    private void leaveForNow() {
        when(player.getInstanceId()).thenReturn(0);
    }

    private Attackable inside(int npcId) {
        final Attackable npc = play.npc(npcId);
        when(npc.getInstanceId()).thenReturn(RUN);
        when(npc.getMaxHp()).thenReturn(1_000);
        return npc;
    }

    private void strike(Attackable npc, int damage) {
        final OnAttackableAttack blow = new OnAttackableAttack(player, npc, damage, null, false);
        WorldLoopExtension.runInPass(() -> npc.getTemplate()
                .getListeners(EventType.ON_ATTACKABLE_ATTACK)
                .forEach(listener -> listener.executeEvent(blow, null)));
        play.pass(Duration.ZERO);
    }

    private void kill(int count, int npcId) {
        for (int i = 0; i < count; i++) {
            play.kill(player, inside(npcId));
        }
    }

    private void passSeconds(int seconds) {
        for (int i = 0; i < seconds; i++) {
            play.pass(A_SECOND);
        }
    }

    private void assertNobodyWasLetIn() {
        verify(manager, never()).createDynamicInstance(anyInt());
        verify(player, never()).teleToLocation(any(), anyInt(), anyInt());
    }

    private static MessageShown wrongLevel() {
        return MessageShown.builder(MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY)
                .player("Player")
                .build();
    }

    @Nested
    class Entry {
        static Stream<Arguments> levelsLetIn() {
            return rows().flatMap(row -> Stream.of(-5, 5).map(offset -> arguments(row, row.level() + offset)));
        }

        static Stream<Arguments> levelsRefused() {
            return rows().flatMap(row -> Stream.of(-6, 6).map(offset -> arguments(row, row.level() + offset)));
        }

        @ParameterizedTest(name = "{0} at level {1}")
        @MethodSource("levelsLetIn")
        void link_shouldLeadToTheMonstersOfItsLevel(Row row, int level) {
            when(player.getLevel()).thenReturn(level);

            play.click(player, PATHFINDER, row.link());

            verify(manager).createDynamicInstance(row.template());
            verify(player).teleToLocation(row.entry(), RUN, 0);
            verify(reflection).spawnGroup("kanabions");
            verify(reflection).setExitLoc(BEFORE_THE_PATHFINDER);
        }

        @ParameterizedTest(name = "{0} at level {1}")
        @MethodSource("levelsRefused")
        void otherLevel_shouldBeRefused_withAPage(Row row, int level) {
            when(player.getLevel()).thenReturn(level);

            play.click(player, PATHFINDER, row.link());

            assertNobodyWasLetIn();
            verify(player).tell(wrongLevel());
            assertThat(play.pagesOf(player)).containsExactly("npc_rim_maker004.htm");
        }

        @Test
        void memberOfAParty_shouldBeRefused() {
            when(player.isInParty()).thenReturn(true);

            enter();

            assertNobodyWasLetIn();
            verify(player).tell(MessageKey.YOU_CANNOT_ENTER_DUE_TO_THE_PARTY_HAVING_EXCEEDED_THE_LIMIT);
        }

        @ParameterizedTest(name = "played the template {0} today")
        @ValueSource(ints = {46, 47, 48, 49, 50, 51, 52, 53, 54, 55, 56})
        void runOfTheDay_shouldCountForEveryLevel(int template) {
            locks.when(() -> Reentries.lockedNow(player)).thenReturn(List.of(template));

            enter();

            assertNobodyWasLetIn();
            verify(player)
                    .tell(MessageShown.builder(MessageKey.C1_MAY_NOT_RE_ENTER_YET)
                            .player("Player")
                            .build());
        }

        @Test
        void gameMaster_shouldBeAskedForNeitherLevelNorLock() {
            when(player.isGM()).thenReturn(true);
            when(player.getLevel()).thenReturn(1);
            locks.when(() -> Reentries.lockedNow(player)).thenReturn(List.of(TEMPLATE));

            enter();

            verify(manager).createDynamicInstance(TEMPLATE);
        }

        @Test
        void playerWithARun_shouldComeBackIntoIt() {
            enter();
            leaveForNow();
            // Asked only of who begins a run.
            when(player.isInParty()).thenReturn(true);
            locks.when(() -> Reentries.lockedNow(player)).thenReturn(List.of(TEMPLATE));

            enter();

            verify(manager, times(1)).createDynamicInstance(anyInt());
            verify(reflection, times(1)).spawnGroup("kanabions");
            verify(player, times(2)).teleToLocation(new Location(8559, -212987, -7802), RUN, 0);
        }

        @Test
        void playerWithARun_shouldBeAskedForTheLevelAgain() {
            enter();
            leaveForNow();
            when(player.getLevel()).thenReturn(LEVEL + 6);

            enter();

            verify(player, times(1)).teleToLocation(any(), anyInt(), anyInt());
            verify(player).tell(wrongLevel());
        }
    }

    @Nested
    class Price {
        private ChangedSetting<PcCafeSettings> cafe;

        @BeforeEach
        void turnPointsOn() {
            cafe = ChangedSetting.of(GameSettings.PC_CAFE, "enabled=true");
        }

        @AfterEach
        void restoreConfig() {
            cafe.close();
        }

        private void has(int points) {
            WorldLoopExtension.runInPass(() -> PcCafePoints.set(player, points));
        }

        private int points() {
            return WorldLoopExtension.<Integer>callInPass(() -> PcCafePoints.of(player));
        }

        @Test
        void newRun_shouldCostAThousandPoints() {
            has(1_000);

            enter();

            verify(manager).createDynamicInstance(TEMPLATE);
            assertThat(points()).isZero();
        }

        @Test
        void oneTooFew_shouldBeRefused_withAPage() {
            has(999);

            enter();

            assertNobodyWasLetIn();
            assertThat(play.pagesOf(player)).containsExactly("npc_rim_maker003.htm");
            assertThat(points()).isEqualTo(999);
        }

        @Test
        void refusal_shouldCostNothing() {
            has(1_000);
            locks.when(() -> Reentries.lockedNow(player)).thenReturn(List.of(46));

            enter();

            assertNobodyWasLetIn();
            assertThat(points()).isEqualTo(1_000);
        }

        @Test
        void wayBackIntoTheRun_shouldCostNothing() {
            has(2_500);
            enter();
            leaveForNow();

            enter();

            assertThat(points()).isEqualTo(1_500);
        }

        @ParameterizedTest(name = "castle {0}")
        @ValueSource(ints = {1, 2, 4, 6, 8, 9})
        void pageOfTheLevels_shouldNameThePrice(int castle) throws IOException {
            assertThat(pageOfTheLevels(castle))
                    .contains("(You can only enter Rim Kamaloka once a day; 1000 PC Cafe points are required.)");
        }

        @ParameterizedTest(name = "castle {0}")
        @ValueSource(ints = {1, 2, 4, 6, 8, 9})
        void pageOfTheLevels_shouldNameNoPrice_whenPointsAreOff(int castle) throws IOException {
            cafe.to("enabled=false");

            assertThat(pageOfTheLevels(castle)).contains("(You can only enter Rim Kamaloka once a day.)");
        }

        private String pageOfTheLevels(int castle) throws IOException {
            final String page = "npc_rim_maker002_" + castle + ".htm";
            play.write(page, Files.readString(PAGES.resolve(page)));
            final Attackable pathfinder = play.npc(PATHFINDER);
            final Castle residence = mock(Castle.class);
            when(residence.getResidenceId()).thenReturn(castle);
            when(pathfinder.getCastle()).thenReturn(residence);

            play.click(player, pathfinder, "challenge");

            return play.pagesOf(player).getLast();
        }
    }

    @Nested
    class Hunt {
        @BeforeEach
        void begin() {
            enter();
        }

        @ParameterizedTest(name = "{0}, roll {1}: {2}")
        @CsvSource({
            "22461, 0, 22462",
            "22461, 4, 22462",
            "22461, 5,",
            "22462, 4, 22462",
            "22462, 5, 22463",
            "22462, 9, 22463",
            "22462, 10,",
            "22463, 4, 22463",
            "22463, 5,"
        })
        void strongFirstBlow_shouldCall(int npcId, int rolled, Integer expected) {
            roll = rolled;

            strike(inside(npcId), 410);

            assertCalled(expected);
        }

        @ParameterizedTest(name = "{0}, roll {1}: {2}")
        @CsvSource({
            "22461, 14, 22462",
            "22461, 15,",
            "22462, 9, 22462",
            "22462, 10, 22463",
            "22462, 19, 22463",
            "22462, 20,",
            "22463, 19, 22463",
            "22463, 20,"
        })
        void kill_shouldCall(int npcId, int rolled, Integer expected) {
            roll = rolled;

            play.kill(player, inside(npcId));

            assertCalled(expected);
        }

        @ParameterizedTest(name = "{0}, roll {1}: {2}")
        @CsvSource({
            "22461, 29, 22462",
            "22461, 30, 22463",
            "22461, 39, 22463",
            "22461, 40,",
            "22462, 29, 22462",
            "22462, 30, 22463",
            "22462, 59, 22463",
            "22462, 60,",
            "22463, 49, 22463",
            "22463, 50,"
        })
        void killWithAnOverhit_shouldCall(int npcId, int rolled, Integer expected) {
            roll = rolled;
            final Attackable npc = inside(npcId);
            when(npc.isOverhit()).thenReturn(true);

            play.kill(player, npc);

            assertCalled(expected);
        }

        private void assertCalled(Integer npcId) {
            assertThat(called)
                    .extracting(Attackable::getId)
                    .containsExactlyElementsOf(Stream.ofNullable(npcId).toList());
        }

        @Test
        void blowOfFortyPercent_shouldCallNobody() {
            roll = CALLS_THE_FIRST;

            strike(inside(KANABION), 400);

            assertThat(called).isEmpty();
        }

        @Test
        void secondBlow_shouldCallNobody_untilTheNextLifeOfTheMonster() {
            roll = CALLS_THE_FIRST;
            final Attackable kanabion = inside(KANABION);
            strike(kanabion, 1);
            strike(kanabion, 900);
            assertThat(called).isEmpty();

            WorldLoopExtension.runInPass(() -> Lives.end(kanabion));
            strike(kanabion, 900);

            assertThat(called).hasSize(1);
        }

        @Test
        void called_shouldStandAboveTheOther_andAttackThePlayer() {
            roll = CALLS_THE_FIRST;
            final Attackable kanabion = inside(KANABION);
            when(kanabion.getX()).thenReturn(9_514);
            when(kanabion.getY()).thenReturn(-212_478);
            when(kanabion.getZ()).thenReturn(-7_803);
            when(kanabion.getHeading()).thenReturn(1_234);

            play.kill(player, kanabion);

            verify(spawns).spawn(DOPPLER, new Location(9_514, -212_478, -7_783, 1_234), RUN);
            verify(ai).attack(called.getFirst(), player, 9_999);
        }

        @Test
        void called_shouldVanish_whenNobodyHasHitItForTenSeconds() {
            roll = CALLS_THE_FIRST;
            kill(1, KANABION);
            final Attackable doppler = called.getFirst();

            passSeconds(6);
            roll = CALLS_NOBODY;
            strike(doppler, 1);
            passSeconds(10);
            verify(spawns, never()).despawn(any());

            passSeconds(1);
            verify(spawns).despawn(doppler);
        }

        @Test
        void called_shouldStayAsACorpse() {
            roll = CALLS_THE_FIRST;
            kill(1, KANABION);
            when(called.getFirst().isDead()).thenReturn(true);

            passSeconds(12);

            verify(spawns, never()).despawn(any());
        }

        @Test
        void monsterOfTheTemplate_shouldStay_whenNobodyHitsIt() {
            strike(inside(KANABION), 1);

            passSeconds(12);

            verify(spawns, never()).despawn(any());
        }
    }

    @Nested
    class End {
        @BeforeEach
        void begin() {
            enter();
        }

        private Attackable rewarder() {
            play.pass(HUNT);
            return inside(REWARDER);
        }

        @Test
        void runOfTheDay_shouldBeTakenAfterTenMinutes_alsoOfWhoHasLeft() {
            leaveForNow();

            play.pass(Duration.ofMinutes(10).minusSeconds(1));
            locks.verify(() -> Reentries.lockAll(any()), never());

            play.pass(A_SECOND);
            locks.verify(() -> Reentries.lockAll(run));
        }

        @Test
        void hunt_shouldEndAfterTwentyMinutes_withTheWorker() {
            play.pass(HUNT.minusSeconds(1));
            verify(reflection, never()).removeNpcs();

            play.pass(A_SECOND);

            final InOrder steps = inOrder(reflection);
            steps.verify(reflection).removeNpcs();
            steps.verify(reflection).spawnGroup("rewarder");
        }

        @Test
        void killToldAfterTheEnd_shouldNeitherCallNorCount() {
            kill(10, KANABION);
            final Attackable worker = rewarder();
            roll = CALLS_THE_FIRST;

            kill(10, DOPPLER);

            assertThat(called).isEmpty();
            play.click(player, worker, "Reward");
            assertThat(bag.content()).containsEntry(10_842, 1L);
        }

        @Test
        void worker_shouldPayNothing_belowTenKanabions() {
            kill(9, KANABION);
            kill(20, VOIDER);

            play.click(player, rewarder(), "Reward");

            assertThat(bag.content()).isEmpty();
            assertThat(play.pagesOf(player)).containsExactly("npc_rim_gift_giver003.htm");
        }

        @Test
        void worker_shouldPayOnce() {
            kill(10, KANABION);
            final Attackable worker = rewarder();

            play.click(player, worker, "Reward");
            play.click(player, worker, "Reward");

            assertThat(bag.content()).isEqualTo(Map.of(ESSENCE, 5L, 10_842, 1L));
            assertThat(play.pagesOf(player)).containsExactly("npc_rim_gift_giver003.htm", "npc_rim_gift_giver003.htm");
        }

        @Test
        void worker_shouldPayNobodyElse() {
            kill(10, KANABION);
            final Player stranger = play.player();

            play.click(stranger, rewarder(), "Reward");

            assertThat(bag.content()).isEmpty();
        }

        @Test
        void wayOut_shouldLeadToWhereThePlayerStood() {
            play.click(player, rewarder(), "Exit");

            verify(movements).teleport(player, BEFORE_THE_PATHFINDER, 0);
        }
    }

    static Stream<Arguments> prizes() {
        return rows().flatMap(row -> IntStream.rangeClosed(1, 5).mapToObj(grade -> arguments(row, grade)));
    }

    @ParameterizedTest(name = "{0}, grade {1}")
    @MethodSource("prizes")
    void prize_shouldFollowLevelAndGrade(Row row, int grade) {
        when(player.getLevel()).thenReturn(row.level());
        play.click(player, PATHFINDER, row.link());
        kill(10, row.kanabion());
        final int points = (grade - 1) * 10;
        final int voiders = points / 3;
        kill(points - (2 * voiders), row.kanabion() + 1);
        kill(voiders, row.kanabion() + 2);
        play.pass(HUNT);

        play.click(player, inside(REWARDER), "Reward");

        assertThat(bag.content())
                .isEqualTo(Map.of(ESSENCE, (long) row.essences(), row.prizes().get(grade - 1), 1L));
        verify(player)
                .tell(ServerTextShown.builder(ScriptText.KAMALOKA_GRADE)
                        .number(grade)
                        .build());
    }
}
