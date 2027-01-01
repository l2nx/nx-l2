/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances.SeedOfDestruction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.session.outbound.Broadcast;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.chat.view.ScreenLineShown.Position;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.zone.type.ScriptZone;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.ListenersContainer;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureZoneEnter;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Scene;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.apache.commons.lang3.ArrayUtils;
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
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

/** The groups of the template stand for themselves with a few of their NPCs; {@code SeedOfDestructionTemplateTest} knows all of them. */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.GRACIA")
class SeedOfDestructionTest {
    private static final int TEMPLATE = 110;
    private static final int ROOM_OF_THE_THRONE = 25_253;
    private static final int ALENOS = 32_526;
    private static final int MOVING_DEVICE = 32_601;
    private static final int SOLDIER_OF_THE_SQUARE = 32_528;
    private static final int OBELISK = 18_776;
    private static final int GREAT_DEVICE = 18_777;
    private static final int DEVICE_OF_THE_THRONE = 18_778;
    private static final int PORTAL = 18_696;
    private static final int TIAT = 29_163;
    private static final int BODYGUARD = 29_162;
    private static final int[] WARRIORS = {
        22_536, 22_537, 22_538, 22_539, 22_540, 22_541, 22_542, 22_543, 22_544, 22_547, 22_550, 22_551, 22_552, 22_596
    };

    private static final Map<String, int[]> GROUPS = Map.ofEntries(
            Map.entry("entranceHall", new int[] {22_541, 22_596}),
            Map.entry("entranceRoom", new int[] {22_544, MOVING_DEVICE}),
            Map.entry("entranceWalls", new int[] {22_549}),
            Map.entry("square", new int[] {OBELISK, SOLDIER_OF_THE_SQUARE, MOVING_DEVICE}),
            Map.entry("squareMonsters", new int[] {22_540, 22_547}),
            Map.entry("squareHalf", new int[] {22_540}),
            Map.entry("corridorWalls", new int[] {22_593}),
            Map.entry("corridors", new int[] {GREAT_DEVICE, GREAT_DEVICE, GREAT_DEVICE, 22_546}),
            Map.entry("scoutWalls", new int[] {22_549}),
            Map.entry("scoutPass", new int[] {22_538}),
            Map.entry("beforeTheFortress", new int[] {22_536}),
            Map.entry("fortressWalls", new int[] {DEVICE_OF_THE_THRONE, DEVICE_OF_THE_THRONE, 22_549}),
            Map.entry("fortress", new int[] {22_597}),
            Map.entry("throne", new int[] {TIAT, BODYGUARD, 22_543}),
            Map.entry("portals", new int[] {PORTAL, PORTAL}),
            Map.entry("morePortals", new int[] {PORTAL, PORTAL, PORTAL, PORTAL}));

    private static final int[] DOORS_TO_THE_SQUARE = {12_240_001, 12_240_002};
    private static final int[] DOORS_TO_THE_CORRIDORS = {
        12_240_003, 12_240_004, 12_240_011, 12_240_012, 12_240_019, 12_240_020
    };
    private static final int DOOR_TO_THE_FORTRESS = 12_240_027;
    private static final int DOOR_TO_THE_THRONE = 12_240_031;
    private static final int[] SHIELDS_OF_THE_CORRIDORS = {
        12_240_005, 12_240_006, 12_240_007, 12_240_008, 12_240_009, 12_240_010, 12_240_013, 12_240_014, 12_240_015,
        12_240_016, 12_240_017, 12_240_018, 12_240_021, 12_240_022, 12_240_023, 12_240_024, 12_240_025, 12_240_026
    };
    private static final int[] GATES_OF_THE_FORTRESS = {12_240_028, 12_240_029, 12_240_030};
    /** As their data say. */
    private static final Set<Integer> OPEN_AT_FIRST = Set.of(
            12_240_003,
            12_240_004,
            12_240_011,
            12_240_012,
            12_240_019,
            12_240_020,
            DOOR_TO_THE_FORTRESS,
            DOOR_TO_THE_THRONE);

    private static final Location ENTRANCE = new Location(-242_759, 219_981, -9_986);
    private static final Location SQUARE = new Location(-245_802, 220_528, -12_104);
    private static final Location THRONE = new Location(-250_400, 207_271, -11_961, 16_285);
    private static final int A_MOMENT = 1;
    private static final int UNTIL_TIAT_APPEARS = 55_000;
    private static final int BETWEEN_TWO_WARRIORS = 30_000;

    // A loop per test: a run leaves its timers scheduled.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private record Called(int run, String group) {}

    private final app.l2nx.highfive.gracia.SeedOfDestruction seed =
            mock(app.l2nx.highfive.gracia.SeedOfDestruction.class);
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Scenes scenes = mock(Scenes.class);
    private final Scene film = mock(Scene.class);
    private final RandomGenerator dice = mock(RandomGenerator.class);
    private final ListenersContainer visits = new ListenersContainer();
    private final ScriptZone roomOfTheThrone = mock(ScriptZone.class);

    private final List<Called> called = new ArrayList<>();
    private final Map<Called, List<Npc>> brought = new HashMap<>();
    /** What the arrival of each NPC takes, of a clock that stands still otherwise. */
    private Duration arrival = Duration.ZERO;

    private long nanos;
    /** By the run and the number of the door. */
    private final Map<List<Integer>, Door> doors = new HashMap<>();

    private final Set<Door> openDoors = new HashSet<>();
    private final List<AutoCloseable> bindings = new ArrayList<>();
    private MockedStatic<Reentries> locks;
    private DungeonStage stage;
    private ScriptPlay play;
    private Spawns spawns;
    private Player leader;
    private Player member;

    @BeforeEach
    void setUp() {
        bindings.add(
                FixedClockBinding.bind(new ManualGameClock(WorldLoopExtension.WALL_START, ZoneOffset.UTC), () -> dice));
        bindings.add(ChangedSetting.of(GameSettings.GRACIA, "destruction.min-players=2"));
        final MassWork previous = MassWork.swap(new MassWork(() -> nanos));
        bindings.add(() -> MassWork.swap(previous));
        locks = bind(mockStatic(Reentries.class));
        final MockedStatic<Doors> doorMoves = bind(mockStatic(Doors.class));
        doorMoves.when(() -> Doors.open(any())).thenAnswer(call -> openDoors.add(call.getArgument(0)));
        doorMoves.when(() -> Doors.close(any())).thenAnswer(call -> openDoors.remove(call.<Door>getArgument(0)));
        when(roomOfTheThrone.addListener(any())).thenAnswer(added -> visits.addListener(added.getArgument(0)));
        final ZoneManager zones = mock(ZoneManager.class);
        when(zones.getZoneById(ROOM_OF_THE_THRONE)).thenReturn(roomOfTheThrone);
        final MockedStatic<ZoneManager> zoneManager = bind(mockStatic(ZoneManager.class));
        zoneManager.when(ZoneManager::getInstance).thenReturn(zones);
        when(scenes.forPlayers(any())).thenReturn(film);
        when(seed.stage()).thenReturn(1);

        stage = bind(new DungeonStage());
        spawns = stage.spawns();
        play = stage.play(new SeedOfDestruction(
                seed, new Reflections(), ScriptPlay.timers(), spawns, movements, ai, casting, scenes, new Parties()));
        doAnswer(call -> stand(stage.bring(call.getArgument(0), call.getArgument(2))))
                .when(spawns)
                .spawn(anyInt(), any(), anyInt());
        final InstanceManager manager = InstanceManager.getInstance();
        final List<Instance> fortresses = List.of(fortress(manager), fortress(manager));
        when(manager.createDynamicInstance(TEMPLATE)).thenReturn(fortresses.getFirst(), fortresses.getLast());
        leader = stage.player("Leona");
        member = stage.player("Marcus");
    }

    private <T extends AutoCloseable> T bind(T binding) {
        bindings.add(binding);
        return binding;
    }

    private Instance fortress(InstanceManager manager) {
        final Instance fortress = manager.createDynamicInstance(TEMPLATE);
        final int run = fortress.getId();
        doAnswer(call -> {
                    final Called group = new Called(run, call.getArgument(0));
                    final TimerScope turns = call.getArgument(1);
                    final Consumer<Npc> each = call.getArgument(2);
                    final List<Npc> npcs = new ArrayList<>();
                    called.add(group);
                    brought.put(group, npcs);
                    IntStream.of(GROUPS.get(group.group()))
                            .forEach(npcId -> turns.inTurn(() -> {
                                final Npc npc = stand(stage.bring(npcId, run));
                                npcs.add(npc);
                                each.accept(npc);
                                nanos += arrival.toNanos();
                            }));
                    return null;
                })
                .when(fortress)
                .spawnGroupInTurn(anyString(), any(), any());
        IntStream.rangeClosed(12_240_001, 12_240_031).forEach(id -> {
            final Door door = mock(Door.class);
            when(door.isOpen()).thenAnswer(_ -> openDoors.contains(door));
            if (OPEN_AT_FIRST.contains(id)) {
                openDoors.add(door);
            }
            doors.put(List.of(run, id), door);
            when(fortress.getDoor(id)).thenReturn(door);
        });
        return fortress;
    }

    private static Attackable stand(Attackable npc) {
        final int id = npc.getId();
        final Spawn place = mock(Spawn.class);
        when(npc.isSpawned()).thenReturn(true);
        when(npc.isAttackable()).thenReturn((id != MOVING_DEVICE) && (id != SOLDIER_OF_THE_SQUARE));
        when(npc.getSpawn()).thenReturn(place);
        when(npc.getMaxHp()).thenReturn(1_001);
        return npc;
    }

    @AfterEach
    void tearDown() throws Exception {
        for (AutoCloseable binding : bindings.reversed()) {
            binding.close();
        }
    }

    private void channel(Player... raiders) {
        final Party party = stage.party(raiders[0], Stream.of(raiders).skip(1).toArray(Player[]::new));
        final CommandChannel channel = mock(CommandChannel.class);
        when(channel.isLeader(raiders[0])).thenReturn(true);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(raiders)))
                .when(channel)
                .collectMembers(any());
        when(party.isInCommandChannel()).thenReturn(true);
        when(party.getCommandChannel()).thenReturn(channel);
    }

    private void ask(Player player) {
        play.talk(player, ALENOS);
        // The others come in turns.
        pass(A_MOMENT);
    }

    private int enter() {
        return enter(leader, member);
    }

    private int enter(Player... raiders) {
        channel(raiders);
        ask(raiders[0]);
        assertThat(raiders[0].getInstanceId()).isPositive();
        return raiders[0].getInstanceId();
    }

    private void pass(int millis) {
        stage.pass(Duration.ofMillis(millis));
    }

    private static Instance fortressOf(int run) {
        return InstanceManager.getInstance().getInstance(run);
    }

    private List<Attackable> npcs(int run, int... npcIds) {
        return stage.npcs(npcIds).filter(npc -> npc.getInstanceId() == run).toList();
    }

    /** The last of its kind that has come. */
    private Attackable last(int run, int npcId) {
        return npcs(run, npcId).getLast();
    }

    private List<String> groups(int run) {
        return called.stream()
                .filter(group -> group.run() == run)
                .map(Called::group)
                .toList();
    }

    private List<Npc> group(int run, String name) {
        return brought.get(new Called(run, name));
    }

    private void killAll(int run, String group) {
        group(run, group).forEach(npc -> stage.kill(leader, (Attackable) npc));
    }

    private void comeToTheSquare(int run) {
        killAll(run, "entranceHall");
        pass(A_MOMENT);
    }

    private void comeToTheCorridors(int run) {
        comeToTheSquare(run);
        breakTheObelisk(run);
    }

    private void breakTheObelisk(int run) {
        play.attack(leader, last(run, OBELISK), false);
        stage.kill(leader, last(run, OBELISK));
        pass(A_MOMENT);
    }

    private void comeToTheFortress(int run) {
        comeToTheCorridors(run);
        destroyAll(run, GREAT_DEVICE);
    }

    private void comeToTheThrone(int run) {
        comeToTheFortress(run);
        destroyAll(run, DEVICE_OF_THE_THRONE);
    }

    private void destroyAll(int run, int deviceId) {
        npcs(run, deviceId).forEach(device -> stage.kill(leader, device));
        pass(A_MOMENT);
    }

    private void comeToTiat(int run, Player first) {
        comeToTheThrone(run);
        step(first);
        pass(UNTIL_TIAT_APPEARS);
    }

    /** Into the room of the throne. */
    private void step(Player player) {
        when(player.isPlayer()).thenReturn(true);
        WorldLoopExtension.runInPass(() -> visits.getListeners(EventType.ON_CREATURE_ZONE_ENTER)
                .forEach(listener -> listener.executeEvent(new OnCreatureZoneEnter(player, roomOfTheThrone), null)));
    }

    private void wound(Attackable npc, double leaves) {
        when(npc.getCurrentHp()).thenReturn(leaves);
        play.attack(leader, npc, false);
    }

    private void assertDoors(int run, boolean areOpen, int... ids) {
        for (int id : ids) {
            assertThat(openDoors.contains(doors.get(List.of(run, id))))
                    .as("door %d is open", id)
                    .isEqualTo(areOpen);
        }
    }

    private static List<NpcStringId> linesTo(Player player) {
        final ArgumentCaptor<Broadcast> told = ArgumentCaptor.forClass(Broadcast.class);
        verify(player.getPort(), atLeast(0)).emitShared(told.capture());
        return told.getAllValues().stream()
                .map(Broadcast::event)
                .flatMap(event -> Stream.of(NpcStringId.values())
                        .filter(line -> event.equals(
                                ScreenLineShown.of(line, Duration.ofSeconds(5)).at(Position.MIDDLE_CENTER))))
                .toList();
    }

    @Nested
    class Entry {
        @Test
        void channel_shouldBeWelcomedEachOnce_andStandBeforeTheHall() {
            final int run = enter();

            assertThat(fortressOf(run).getTemplateId()).isEqualTo(TEMPLATE);
            for (Player raider : List.of(leader, member)) {
                verify(raider).tell(ScriptText.WELCOME_TO_SEED_OF_DESTRUCTION);
                verify(raider).teleToLocation(ENTRANCE, run, 0);
            }
            assertThat(groups(run)).containsExactly("entranceHall", "entranceRoom", "entranceWalls");
            assertDoors(run, false, DOORS_TO_THE_SQUARE);
            assertDoors(run, false, DOORS_TO_THE_CORRIDORS);
            assertDoors(run, false, DOOR_TO_THE_FORTRESS, DOOR_TO_THE_THRONE);
            locks.verify(() -> Reentries.lockRunOf(any()), never());
        }

        @Test
        void leader_shouldReadWhatIsMissing() {
            assertRefused(MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER, leader);

            stage.party(leader, member);
            assertRefused(
                    MessageKey.YOU_CANNOT_ENTER_BECAUSE_YOU_ARE_NOT_ASSOCIATED_WITH_THE_CURRENT_COMMAND_CHANNEL,
                    leader);

            channel(leader, member);
            assertRefused(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER, member);
        }

        private void assertRefused(MessageKey reason, Player asking) {
            ask(asking);

            verify(asking).tell(reason);
            assertThat(called).isEmpty();
        }

        @ParameterizedTest(name = "{0} players: {1}")
        @CsvSource({"35, false", "36, true", "45, true", "46, false"})
        void channel_shouldBeOf36To45Players(int players, boolean enters) {
            bind(ChangedSetting.of(GameSettings.GRACIA, new String[0]));
            channel(Stream.concat(
                            Stream.of(leader),
                            IntStream.range(1, players).mapToObj(number -> stage.player("raider" + number)))
                    .toArray(Player[]::new));

            ask(leader);

            assertThat(leader.getInstanceId() > 0).isEqualTo(enters);
            verify(leader, times(enters ? 0 : 1))
                    .tell(MessageKey.YOU_CANNOT_ENTER_DUE_TO_THE_PARTY_HAVING_EXCEEDED_THE_LIMIT);
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "below level 75, C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY",
            "far from the leader, C1_IS_IN_A_LOCATION_WHICH_CANNOT_BE_ENTERED_THEREFORE_IT_CANNOT_BE_PROCESSED",
            "in a run since the last reset, C1_MAY_NOT_RE_ENTER_YET"
        })
        void member_shouldKeepEverybodyOut_whenIt(String is, MessageKey reason) {
            when(member.getLevel()).thenReturn(is.startsWith("below") ? 74 : 75);
            when(member.getX()).thenReturn(is.startsWith("far") ? 1_001 : 1_000);
            locks.when(() -> Reentries.lockedNow(member))
                    .thenReturn(is.startsWith("in a run") ? List.of(TEMPLATE) : List.of());
            channel(leader, member);

            ask(leader);

            verify(leader).tell(MessageShown.builder(reason).player("Marcus").build());
            assertThat(leader.getInstanceId()).isZero();
        }

        @Test
        void gameMaster_shouldEnterAlone() {
            when(leader.isGM()).thenReturn(true);

            ask(leader);

            assertThat(leader.getInstanceId()).isPositive();
        }

        @Test
        void member_shouldComeBackToTheRun_withoutMakingItAnew() {
            final int run = enter();
            stage.put(member, 0);

            ask(member);

            assertThat(member.getInstanceId()).isEqualTo(run);
            assertThat(groups(run)).hasSize(3);
            verify(member).tell(ScriptText.WELCOME_TO_SEED_OF_DESTRUCTION);
        }

        @Test
        void alenos_shouldLeadIntoTheOpenSeed_whileItIsOpen() {
            when(seed.stage()).thenReturn(2);
            when(seed.isOpen()).thenReturn(true);

            ask(leader);

            verify(movements).teleport(leader, new Location(-245_800, 220_488, -12_112), 0);
            assertThat(called).isEmpty();
        }

        @Test
        void alenos_shouldDoNothing_atAnotherStageOfTheSeed() {
            when(seed.stage()).thenReturn(3);

            ask(leader);

            verifyNoInteractions(movements);
            verify(leader, never()).tell(any(MessageKey.class));
            assertThat(called).isEmpty();
        }
    }

    @Nested
    class Stages {
        @Test
        void square_shouldOpen_withTheLastOfTheHall() {
            final int run = enter();
            final List<Npc> hall = group(run, "entranceHall");
            killAll(run, "entranceRoom");
            stage.kill(leader, (Attackable) hall.getFirst());
            assertDoors(run, false, DOORS_TO_THE_SQUARE);

            stage.kill(leader, (Attackable) hall.getLast());

            assertDoors(run, true, DOORS_TO_THE_SQUARE);
            assertThat(groups(run).subList(3, 5)).containsExactly("square", "squareMonsters");
            for (Player raider : List.of(leader, member)) {
                assertThat(linesTo(raider))
                        .containsExactly(NpcStringId.THE_ENEMIES_HAVE_ATTACKED_EVERYONE_COME_OUT_AND_FIGHT_URGH);
            }
        }

        @ParameterizedTest(name = "of the square {0} have fallen: {1}")
        @CsvSource({"none, squareMonsters", "all but one, squareMonsters", "all, squareHalf"})
        void obelisk_shouldCallMonsters_atTheFirstBlow(String fallen, String comes) {
            final int run = enter();
            comeToTheSquare(run);
            final List<Npc> monsters = group(run, "squareMonsters");
            monsters.stream()
                    .limit(
                            switch (fallen) {
                                case "none" -> 0;
                                case "all" -> monsters.size();
                                default -> monsters.size() - 1;
                            })
                    .forEach(npc -> stage.kill(leader, (Attackable) npc));
            final int before = groups(run).size();

            play.attack(leader, last(run, OBELISK), false);
            play.attack(leader, last(run, OBELISK), false);

            assertThat(groups(run).subList(before, groups(run).size())).containsExactly(comes);
        }

        @Test
        void corridors_shouldOpen_whenEverybodyOfThemIsThere() {
            final int run = enter();
            comeToTheCorridors(run);

            assertThat(groups(run)).endsWith("squareMonsters", "corridorWalls", "corridors");
            assertDoors(run, true, DOORS_TO_THE_CORRIDORS);
            assertThat(linesTo(member))
                    .contains(NpcStringId.OBELISK_HAS_COLLAPSED_DON_T_LET_THE_ENEMIES_JUMP_AROUND_WILDLY_ANYMORE);
            final InOrder order = inOrder(fortressOf(run), spawns, leader.getPort());
            order.verify(fortressOf(run)).spawnGroupInTurn(eq("corridors"), any(), any());
            order.verify(spawns).layTrap(18_720, new Location(-245_888, 213_056, -12_376), run);
            order.verify(spawns).layTrap(18_758, new Location(-242_176, 206_976, -12_768), run);
            order.verify(leader.getPort()).emitShared(any());
            verify(spawns, times(26)).layTrap(anyInt(), any(), anyInt());
        }

        @Test
        void fortress_shouldOpen_withTheThirdDevice_whenEverybodyOfItIsThere() {
            final int run = enter();
            comeToTheCorridors(run);
            final List<Attackable> devices = npcs(run, GREAT_DEVICE);
            final int before = groups(run).size();
            devices.stream().limit(2).forEach(device -> stage.kill(leader, device));
            pass(A_MOMENT);
            assertThat(groups(run)).hasSize(before);

            assertDoors(run, false, DOOR_TO_THE_FORTRESS);
            stage.kill(leader, devices.getLast());
            pass(A_MOMENT);

            assertThat(groups(run).subList(before, groups(run).size()))
                    .containsExactly(
                            "squareHalf", "scoutWalls", "scoutPass", "beforeTheFortress", "fortressWalls", "fortress");
            assertDoors(run, true, DOOR_TO_THE_FORTRESS);
            assertThat(linesTo(member))
                    .contains(NpcStringId.ENEMIES_ARE_TRYING_TO_DESTROY_THE_FORTRESS_EVERYONE_DEFEND_THE_FORTRESS);
            final InOrder order = inOrder(fortressOf(run), leader.getPort());
            order.verify(fortressOf(run)).spawnGroupInTurn(eq("fortress"), any(), any());
            order.verify(leader.getPort()).emitShared(any());
        }

        @Test
        void throne_shouldOpen_withTheSecondDevice() {
            final int run = enter();
            comeToTheFortress(run);
            final List<Attackable> devices = npcs(run, DEVICE_OF_THE_THRONE);

            stage.kill(leader, devices.getFirst());
            assertDoors(run, false, DOOR_TO_THE_THRONE);
            stage.kill(leader, devices.getLast());

            assertDoors(run, true, DOOR_TO_THE_THRONE);
        }

        @Test
        void gates_shouldBeBreakable_fromTheStageTheyBar() {
            final int run = enter();
            comeToTheSquare(run);
            assertBreakable(run);
            assertBreakable(run + 1);

            breakTheObelisk(run);
            assertBreakable(run, SHIELDS_OF_THE_CORRIDORS);

            destroyAll(run, GREAT_DEVICE);
            assertBreakable(run, ArrayUtils.addAll(SHIELDS_OF_THE_CORRIDORS, GATES_OF_THE_FORTRESS));
            assertBreakable(run + 1);
        }

        private void assertBreakable(int run, int... expected) {
            final int[] actual = IntStream.rangeClosed(12_240_001, 12_240_031)
                    .filter(id -> Mockito.mockingDetails(doors.get(List.of(run, id))).getInvocations().stream()
                            .anyMatch(call -> call.getMethod().getName().equals("setIsAttackableDoor")))
                    .toArray();
            assertThat(actual).containsExactly(expected);
        }

        /** Whoever comes takes all the time there is for it in a pass, so the next one comes with the next turn. */
        private void comeOneByOne() {
            arrival = Duration.ofMillis(5);
        }

        private void nextTurn() {
            pass(10);
        }

        @Test
        void square_shouldStayShut_whileOneOfTheHallIsStillToCome() {
            comeOneByOne();
            final int run = enter();
            final List<Npc> hall = group(run, "entranceHall");
            assertThat(hall).hasSize(1);
            stage.kill(leader, (Attackable) hall.getFirst());

            nextTurn();
            nextTurn();
            assertThat(hall).hasSize(2);
            assertDoors(run, false, DOORS_TO_THE_SQUARE);
            stage.kill(leader, (Attackable) hall.getLast());
            IntStream.range(0, 5).forEach(_ -> nextTurn());

            assertDoors(run, true, DOORS_TO_THE_SQUARE);
        }

        @Test
        void corridors_shouldStayShut_untilTheLastOfThemIsThere() {
            final int run = enter();
            comeToTheSquare(run);
            comeOneByOne();
            play.attack(leader, last(run, OBELISK), false);
            stage.kill(leader, last(run, OBELISK));

            for (int turn = 0; group(run, "corridors").size() < GROUPS.get("corridors").length; turn++) {
                assertThat(turn).as("turns until the corridors are full").isLessThan(1_000);
                assertDoors(run, false, DOORS_TO_THE_CORRIDORS);
                nextTurn();
            }
            nextTurn();

            assertDoors(run, true, DOORS_TO_THE_CORRIDORS);
        }

        @Test
        void nobodyElse_shouldCome_whenTheRunClosesInBetween() {
            final int run = enter();
            comeToTheSquare(run);
            comeOneByOne();
            breakTheObelisk(run);
            nextTurn();
            nextTurn();
            assertThat(group(run, "corridorWalls")).hasSize(1);

            WorldLoopExtension.runInPass(
                    () -> Lives.end(InstanceManager.getInstance().lifeOf(run)));
            IntStream.range(0, 5).forEach(_ -> nextTurn());

            assertThat(group(run, "corridors")).isEmpty();
            verify(spawns, never()).layTrap(anyInt(), any(), anyInt());
            assertDoors(run, false, DOORS_TO_THE_CORRIDORS);
            assertThat(linesTo(leader)).hasSize(1);
        }

        @Test
        void npcs_shouldStandAsTheirGroupDoes() {
            final int run = enter();
            comeToTiat(run, leader);
            wound(last(run, TIAT), 1);
            pass(A_MOMENT);

            assertThat(groups(run)).containsAll(GROUPS.keySet());
            GROUPS.keySet().forEach(group -> {
                final boolean isFixed = group.endsWith("Walls") || group.endsWith("ortals") || group.equals("square");
                group(run, group)
                        .forEach(
                                npc -> verify(movements, times(isFixed ? 1 : 0)).immobilize(npc));
            });
        }

        @Test
        void npcs_shouldNoticeSilentMovement_butThoseWhoFightNobody() {
            final int run = enter();
            comeToTiat(run, leader);

            groups(run)
                    .forEach(group -> group(run, group)
                            .forEach(npc -> verify(spawns, times(npc.isAttackable() ? 1 : 0))
                                    .noticeSilentMove(npc)));
        }

        @Test
        void obeliskAndDevices_shouldDoNothingByThemselves_eachTimeTheyAppear() {
            final int run = enter();
            comeToTheFortress(run);

            npcs(run, OBELISK, GREAT_DEVICE, DEVICE_OF_THE_THRONE)
                    .forEach(npc -> verify(ai).pause(npc));
            verify(ai, times(6)).pause(any());
        }
    }

    @Nested
    class MovingDevice {
        @Test
        void page_shouldFollowTheStage() {
            final int run = enter();
            final Attackable device = last(run, MOVING_DEVICE);

            play.firstTalk(leader, device);
            comeToTheSquare(run);
            play.firstTalk(leader, device);
            killAll(run, "squareMonsters");
            play.firstTalk(leader, device);
            comeToTiat(run, leader);
            play.firstTalk(leader, device);
            win(run);
            play.firstTalk(leader, device);

            assertThat(play.pagesOf(leader))
                    .containsExactly("npcdefault.htm", "32601-1.htm", "32601-2.htm", "32601-2.htm", "32601-3.htm");
        }

        @Test
        void link_shouldLeadToTheSquare_whileItIsNotCleared() {
            final int run = enter();
            final Attackable device = last(run, MOVING_DEVICE);

            play.talk(leader, device);
            comeToTheSquare(run);
            verify(movements, never()).teleport(any(), any());
            play.talk(leader, device);
            verify(movements).teleport(leader, SQUARE);
            killAll(run, "squareMonsters");
            play.talk(leader, device);
            breakTheObelisk(run);
            play.talk(leader, device);

            verify(movements).teleport(any(), any());
            assertThat(play.pagesOf(leader)).containsExactly("npcdefault.htm", "32601-2.htm", "32601-2.htm");
        }

        @Test
        void link_shouldLeadOut_whenTheRunIsWon() {
            final int run = enter();
            final Attackable device = last(run, MOVING_DEVICE);
            comeToTiat(run, leader);
            win(run);

            play.talk(leader, device);

            verify(movements).teleportNear(leader, new Location(-248_717, 250_260, 4_337));
            assertIsAMember(leader);
        }
    }

    private static void assertIsAMember(Player raider) {
        assertThat(WorldLoopExtension.callInPass(
                        () -> InstanceManager.getInstance().getPlayerWorld(raider)))
                .isNotNull();
    }

    private void win(int run) {
        stage.kill(leader, last(run, TIAT));
        pass(250);
    }

    @Nested
    class Throne {
        @Test
        void tiat_shouldAppear55SecondsAfterTheFirstPlayer_alsoWhenThisOneHasLeft() {
            final int run = enter();
            comeToTheThrone(run);
            final int before = groups(run).size();

            step(leader);
            step(member);
            verify(scenes).forPlayers(List.of(leader, member));
            verify(film).movie(Movie.SC_BOSS_TIAT_OPENING);
            stage.logOut(leader);
            pass(UNTIL_TIAT_APPEARS - 1);
            assertThat(groups(run)).hasSize(before);
            pass(1);

            assertThat(groups(run).subList(before, groups(run).size())).containsExactly("throne", "portals");
            pass(UNTIL_TIAT_APPEARS);
            assertThat(npcs(run, TIAT)).hasSize(1);
        }

        @Test
        void throne_shouldWaitForItsStage() {
            final int run = enter();
            comeToTheFortress(run);
            step(leader);
            pass(UNTIL_TIAT_APPEARS);
            verifyNoInteractions(film);
            assertThat(groups(run)).doesNotContain("throne");

            destroyAll(run, DEVICE_OF_THE_THRONE);
            step(leader);
            pass(UNTIL_TIAT_APPEARS);

            assertThat(groups(run)).endsWith("throne", "portals");
        }

        @Test
        void throne_shouldBelongToTheRunOnly() {
            comeToTheThrone(enter());

            step(stage.player("Petra"));

            verifyNoInteractions(film);
        }

        /** The warriors run to Tiat. */
        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource({"0, 22536", "13, 22596"})
        void portal_shouldBringAWarriorEvery30Seconds(int draw, int warriorId) {
            final int run = enter();
            comeToTiat(run, leader);
            when(dice.nextInt(WARRIORS.length)).thenReturn(draw);
            final int before = npcs(run, WARRIORS).size();
            final List<Npc> portals = group(run, "portals");

            pass(BETWEEN_TWO_WARRIORS - 1);
            assertThat(npcs(run, WARRIORS)).hasSize(before);
            pass(1);

            portals.forEach(portal -> verify(spawns).spawn(warriorId, portal.getSpawn(), run));
            final List<Attackable> warriors = npcs(run, WARRIORS).subList(before, before + portals.size());
            warriors.forEach(warrior -> {
                verify(spawns).noticeSilentMove(warrior);
                verify(movements).runTo(warrior, new Location(-250_403, 207_273, -11_952, 16_384));
            });
            pass(BETWEEN_TWO_WARRIORS);
            assertThat(npcs(run, WARRIORS)).hasSize(before + 4);
        }

        @Test
        void portal_shouldBringNobody_afterItsDeath() {
            final int run = enter();
            comeToTiat(run, leader);
            final int before = npcs(run, WARRIORS).size();

            group(run, "portals").forEach(portal -> stage.dieUntold((Attackable) portal));
            pass(BETWEEN_TWO_WARRIORS);

            assertThat(npcs(run, WARRIORS)).hasSize(before);
        }

        private void bringWarriors(int times) {
            for (int time = 0; time < times; time++) {
                pass(BETWEEN_TWO_WARRIORS);
            }
        }

        @Test
        void portals_shouldBring100WarriorsAtMost_and100MoreWhenTiatCalls() {
            final int run = enter();
            comeToTiat(run, leader);
            final int before = npcs(run, WARRIORS).size();

            bringWarriors(49);
            assertThat(npcs(run, WARRIORS)).hasSize(before + 98);
            group(run, "portals").stream().skip(1).forEach(portal -> stage.dieUntold((Attackable) portal));
            bringWarriors(5);
            assertThat(npcs(run, WARRIORS)).hasSize(before + 100);

            wound(last(run, TIAT), 1);
            pass(BETWEEN_TWO_WARRIORS);
            assertThat(npcs(run, WARRIORS)).hasSize(before + 105);
        }

        @ParameterizedTest(name = "one is {0}, the other one {1}: {2} warriors")
        @CsvSource({"dead, alive, 2", "outside, alive, 2", "alive, dead, 2", "dead, outside, 0"})
        void portals_shouldBringWarriors_whileSomebodyLivesInside(String one, String other, int warriors) {
            final int run = enter();
            comeToTiat(run, leader);
            final int before = npcs(run, WARRIORS).size();
            become(one, leader);
            become(other, member);

            pass(BETWEEN_TWO_WARRIORS);

            assertThat(npcs(run, WARRIORS)).hasSize(before + warriors);
        }

        private void become(String state, Player raider) {
            when(raider.isDead()).thenReturn(state.equals("dead"));
            if (state.equals("outside")) {
                stage.put(raider, 0);
            }
        }

        @Test
        void tiat_shouldCallTheWarriorsOnce_belowHalfOfHerHealth() {
            final int run = enter();
            comeToTiat(run, leader);
            final Attackable tiat = last(run, TIAT);

            wound(tiat, 500);
            verifyNoInteractions(casting);
            wound(tiat, 499);
            wound(tiat, 1);

            final ArgumentCaptor<SkillHolder> skills = ArgumentCaptor.forClass(SkillHolder.class);
            verify(casting, times(2)).cast(eq(tiat), skills.capture());
            assertThat(skills.getAllValues())
                    .extracting(SkillHolder::getSkillId)
                    .containsExactly(5_818, 181);
            assertThat(linesTo(member)).contains(NpcStringId.COME_OUT_WARRIORS_PROTECT_SEED_OF_DESTRUCTION);
            assertThat(groups(run)).containsOnlyOnce("morePortals").endsWith("morePortals");
        }

        @Test
        void bodyguard_shouldComeBackToItsPlace_asAGuardOfTheRaid() {
            final int run = enter();
            comeToTiat(run, leader);
            final Attackable guard = last(run, BODYGUARD);

            stage.kill(leader, guard);

            final Attackable next = last(run, BODYGUARD);
            assertThat(next).isNotSameAs(guard);
            verify(spawns).spawn(BODYGUARD, guard.getSpawn(), run);
            verify(spawns).joinRaid(next);
            verify(spawns).noticeSilentMove(next);
            verify(ai).letWander(next, false);
        }
    }

    @Nested
    class Victory {
        @Test
        void death_shouldCountAndTakeTheRunOfTheWeek_beforeTheNewsOfIt() {
            final int run = enter();
            comeToTiat(run, leader);
            final Attackable tiat = last(run, TIAT);

            stage.dieUntold(tiat);
            stage.close(fortressOf(run));
            play.kill(leader, tiat);

            verify(seed).countTiat();
            locks.verify(() -> Reentries.lockRunOf(tiat));
        }

        @Test
        void death_shouldTakeNoRun_beforeTheStageOfTheThrone() {
            final int run = enter();
            comeToTheFortress(run);

            stage.kill(leader, (Attackable) spawns.spawn(TIAT, THRONE, run));

            verify(seed, never()).countTiat();
            locks.verify(() -> Reentries.lockRunOf(any()), never());
            verify(fortressOf(run), never()).removeNpcs();
        }

        @Test
        void kill_shouldEmptyTheFortress_andLeaveAWayOutWhereTiatStood() {
            final int run = enter();
            comeToTiat(run, leader);
            final Instance fortress = fortressOf(run);

            stage.kill(leader, last(run, TIAT));
            verify(seed).countTiat();
            verify(fortress).removeNpcs();
            verify(fortress).setDuration(300_000);
            verify(fortress).setEmptyDestroyTime(0);
            pass(249);
            verify(film, never()).movie(Movie.SC_BOSS_TIAT_ENDING_SUCCES);
            pass(1);

            verify(film).movie(Movie.SC_BOSS_TIAT_ENDING_SUCCES);
            assertThat(audiences()).isEqualTo(List.of(List.of(leader, member), List.of(leader, member)));
            final InOrder order = inOrder(fortress, spawns);
            order.verify(fortress, times(2)).removeNpcs();
            order.verify(spawns).spawn(MOVING_DEVICE, THRONE, run);
        }

        @SuppressWarnings("unchecked")
        private List<Collection<Player>> audiences() {
            final ArgumentCaptor<Collection<Player>> audiences = ArgumentCaptor.forClass(Collection.class);
            verify(scenes, atLeast(0)).forPlayers(audiences.capture());
            return audiences.getAllValues();
        }

        /** The news of a kill comes a while after the death. */
        @Test
        void bodyguard_shouldNotComeBack_whenItsKillIsToldAfterTheVictory() {
            final int run = enter();
            comeToTiat(run, leader);
            final Attackable guard = last(run, BODYGUARD);
            stage.dieUntold(guard);
            win(run);

            play.kill(leader, guard);

            assertThat(npcs(run, BODYGUARD)).containsExactly(guard);
        }

        @Test
        void portal_shouldBringNobody_onceTheRunIsWon() {
            final int run = enter();
            comeToTiat(run, leader);
            final int before = npcs(run, WARRIORS).size();

            win(run);
            pass(BETWEEN_TWO_WARRIORS);

            assertThat(npcs(run, WARRIORS)).hasSize(before);
        }
    }

    @Test
    void runs_shouldBeNothingToEachOther() {
        final Player otherLeader = stage.player("Ruth");
        final int run = enter();
        final int other = enter(otherLeader, stage.player("Simon"));
        assertThat(other).isNotEqualTo(run);

        comeToTiat(run, leader);
        wound(last(run, TIAT), 1);

        assertThat(groups(other)).containsExactly("entranceHall", "entranceRoom", "entranceWalls");
        assertDoors(other, false, DOORS_TO_THE_SQUARE);
        assertDoors(other, false, DOOR_TO_THE_FORTRESS, DOOR_TO_THE_THRONE);
        assertThat(linesTo(otherLeader)).isEmpty();

        comeToTiat(other, otherLeader);
        wound(last(other, TIAT), 1);
        assertThat(groups(other)).endsWith("morePortals");
        win(other);

        assertThat(groups(run)).endsWith("morePortals");
        verify(fortressOf(run), never()).removeNpcs();
    }
}
