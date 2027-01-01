/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.instances.DarkCloudMansion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.Parting;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import it.unimi.dsi.fastutil.ints.IntCollection;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
import java.util.stream.Stream;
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
import org.mockito.MockedStatic;
import org.mockito.stubbing.Stubber;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class DarkCloudMansionTest {
    private static final int YIYEN = 32_282;
    private static final int SYMBOL_OF_TRUTH = 32_291;
    private static final int MONOLITH = 32_324;
    private static final int COLUMN = 22_402;
    private static final int FIRST_SAMPLE = 18_371;
    private static final int LAST_SAMPLE = 18_377;
    private static final int CRYSTAL = 9_690;

    private static final int TEMPLATE = 9;
    private static final int RUN = 300_001;
    private static final Location ENTRANCE = new Location(146_534, 180_464, -6_117);
    private static final Location OUTSIDE = new Location(139_968, 150_367, -3_111);
    private static final int WALLS = 7;

    private static final int PERCENT = 100;

    private static final int ORDERS_OF_THE_STONES = 15;
    private static final int PLACES_OF_THE_GOLEMS = 7;
    private static final int PATTERNS_OF_A_ROW = 5;
    private static final int PATTERNS_OF_THE_SAMPLES = 9;

    private static final Map<String, List<Integer>> GROUPS = Map.of(
            "start", List.of(22_272, 22_272),
            "hall", List.of(22_273, 22_273, 22_273, 22_273, 22_274, 22_274, 22_274, 22_272),
            "firstRoom", List.of(22_264, 22_264, 22_264, 22_264),
            "monoliths", Collections.nCopies(6, MONOLITH),
            "thirdRoom", List.of(22_273, 22_273, 22_273, 22_274, 22_274, 22_272));

    private final InstanceManager manager = mock(InstanceManager.class);
    private final Instance instance = mock(Instance.class);
    private final Life life = Lives.begin();
    private final Spawns spawns = mock(Spawns.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Death death = mock(Death.class);
    private final Speech speech = mock(Speech.class);
    private final Bag bag = new Bag();
    private final List<MockedStatic<?>> statics = new ArrayList<>();

    private final Map<Integer, Integer> draws = new HashMap<>();

    private final Map<Integer, Player> players = new HashMap<>();
    private final Map<Integer, Attackable> npcs = new HashMap<>();
    private final List<Attackable> inOrder = new ArrayList<>();
    private final Map<Npc, Location> places = new HashMap<>();
    private final List<String> happened = new ArrayList<>();
    private final List<ViewEvent> toldToTheParty = new ArrayList<>();
    private final List<ViewEvent> shown = new ArrayList<>();
    private int lastHandle = 1_000;
    private FixedClockBinding clock;
    private InstanceWorld run;
    private ScriptPlay play;
    private Player leader;
    private Player mate;

    @BeforeEach
    void setUp() {
        final RandomGenerator dice = mock(RandomGenerator.class);
        when(dice.nextInt(anyInt())).thenAnswer(call -> draws.getOrDefault(call.<Integer>getArgument(0), 0));
        clock = FixedClockBinding.bind(new ManualGameClock(WorldLoopExtension.WALL_START, ZoneOffset.UTC), () -> dice);
        stageTheReflection();
        stageTheDoors();
        stageTheWorld();
        stageTheServices();
        play = new ScriptPlay(new DarkCloudMansion(new Reflections(), new Parties(), bag, spawns, ai, death, speech));
        leader = person("Leader");
        mate = person("Mate");
    }

    private void stageTheReflection() {
        open(InstanceManager.class).when(InstanceManager::getInstance).thenReturn(manager);
        open(Reentries.class);
        when(manager.createDynamicInstance(TEMPLATE)).thenReturn(instance);
        when(manager.getInstance(RUN)).thenReturn(instance);
        when(manager.getWorld(RUN)).thenAnswer(_ -> run);
        when(manager.lifeOf(RUN)).thenReturn(life);
        when(manager.timersOf(RUN)).thenAnswer(_ -> ScriptPlay.timers().with(life));
        doAnswer(call -> run = call.getArgument(0)).when(manager).addWorld(any());

        when(instance.getId()).thenReturn(RUN);
        when(instance.getTemplateId()).thenReturn(TEMPLATE);
        when(instance.spawnGroup(anyString())).thenAnswer(call -> {
            final String group = call.getArgument(0);
            happened.add(group);
            return GROUPS.getOrDefault(group, List.of()).stream()
                    .map(this::appear)
                    .toList();
        });
        doAnswer(call -> {
                    final IntCollection inside = call.getArgument(0);
                    players.values().stream()
                            .filter(player -> player.getInstanceId() == RUN)
                            .forEach(player -> inside.add(player.getObjectId()));
                    return null;
                })
                .when(instance)
                .collectPlayers(any());
    }

    private void stageTheDoors() {
        final Map<Integer, Door> doors = new HashMap<>();
        when(instance.getDoor(anyInt()))
                .thenAnswer(call -> doors.computeIfAbsent(call.getArgument(0), _ -> mock(Door.class)));
        open(Doors.class).when(() -> Doors.open(any())).then(call -> {
            doors.forEach((id, door) -> {
                if (door == call.getArgument(0)) {
                    happened.add(id.toString());
                }
            });
            return null;
        });
    }

    private void stageTheWorld() {
        final MockedStatic<Replication> replication = open(Replication.class);
        replication
                .when(() -> Replication.tell(any(Iterable.class), any(ViewEvent.class)))
                .then(call -> toldToTheParty.add(call.getArgument(1)));
        replication.when(() -> Replication.emit(any(), any())).then(call -> shown.add(call.getArgument(1)));
        open(Parting.class).when(() -> Parting.sendAway(any(), any(), any())).then(call -> {
            call.<List<Player>>getArgument(0).forEach(call.<Consumer<Player>>getArgument(2));
            return null;
        });
        final MockedStatic<World> world = open(World.class);
        world.when(() -> World.getPlayer(anyInt())).then(call -> players.get(call.<Integer>getArgument(0)));
        world.when(() -> World.findObject(anyInt())).then(call -> npcs.get(call.<Integer>getArgument(0)));
    }

    private void stageTheServices() {
        when(spawns.spawn(anyInt(), any(), eq(RUN))).thenAnswer(call -> {
            final Attackable npc = appear(call.getArgument(0));
            places.put(npc, call.getArgument(1));
            return npc;
        });
        onNpc(npc -> {
                    npcs.remove(npc.getObjectId());
                    inOrder.remove(npc);
                    when(npc.isDecayed()).thenReturn(true);
                    Lives.end(npc);
                })
                .when(spawns)
                .despawn(any());
        onNpc(npc -> when(npc.isCoreAIDisabled()).thenReturn(true)).when(ai).pause(any());
        onNpc(npc -> when(npc.isCoreAIDisabled()).thenReturn(false)).when(ai).resume(any());
        onNpc(npc -> when(npc.isInvul()).thenReturn(true)).when(death).prevent(any());
    }

    private static Stubber onNpc(Consumer<Npc> effect) {
        return doAnswer(call -> {
            effect.accept(call.getArgument(0));
            return null;
        });
    }

    @AfterEach
    void close() {
        play.close();
        statics.forEach(MockedStatic::close);
        clock.close();
    }

    private <T> MockedStatic<T> open(Class<T> type) {
        final MockedStatic<T> opened = mockStatic(type);
        statics.add(opened);
        return opened;
    }

    private Attackable appear(int npcId) {
        final Attackable npc = play.npc(npcId);
        final int handle = ++lastHandle;
        when(npc.getObjectId()).thenReturn(handle);
        when(npc.getInstanceId()).thenReturn(RUN);
        npcs.put(handle, npc);
        inOrder.add(npc);
        return npc;
    }

    private Player person(String name) {
        final Player person = play.player();
        final int handle = ++lastHandle;
        players.put(handle, person);
        when(person.getObjectId()).thenReturn(handle);
        when(person.getLevel()).thenReturn(78);
        doAnswer(call -> when(person.getInstanceId()).thenReturn(call.getArgument(1)))
                .when(person)
                .teleToLocation(any(), anyInt(), anyInt());

        final PlayerAppearance appearance = mock(PlayerAppearance.class);
        when(appearance.getVisibleName()).thenReturn(name);
        when(person.getAppearance()).thenReturn(appearance);
        final GameClient client = mock(GameClient.class, RETURNS_DEEP_STUBS);
        when(client.getFloodProtectors().admits(any())).thenReturn(true);
        when(person.getClient()).thenReturn(client);
        return person;
    }

    private static void unite(Player... members) {
        final Party party = mock(Party.class);
        when(party.getMembers()).thenReturn(List.of(members));
        when(party.isLeader(members[0])).thenReturn(true);
        Stream.of(members).forEach(member -> {
            when(member.isInParty()).thenReturn(true);
            when(member.getParty()).thenReturn(party);
        });
    }

    private void enter() {
        unite(leader, mate);
        play.talk(leader, YIYEN);
    }

    private List<Attackable> standing(int firstId, int lastId) {
        return inOrder.stream()
                .filter(npc -> !npc.isDead() && (npc.getId() >= firstId) && (npc.getId() <= lastId))
                .toList();
    }

    private List<Attackable> guards() {
        return standing(22_264, 22_274);
    }

    private List<Attackable> golems() {
        return standing(18_369, 18_370);
    }

    private List<Attackable> stones() {
        return standing(MONOLITH, MONOLITH);
    }

    private List<Attackable> samples() {
        return standing(FIRST_SAMPLE, LAST_SAMPLE);
    }

    private void slay(Attackable npc) {
        when(npc.isDead()).thenReturn(true);
        play.kill(leader, npc);
    }

    private void strike(Attackable npc) {
        play.attack(leader, npc, false);
    }

    private void clearTheRoom() {
        guards().forEach(this::slay);
    }

    private List<String> news() {
        final List<String> news = List.copyOf(happened);
        happened.clear();
        return news;
    }

    private void comeToTheMonoliths() {
        enter();
        IntStream.range(0, 4).forEach(_ -> clearTheRoom());
    }

    private void comeToTheColumns() {
        comeToTheMonoliths();
        touchByNumber("123456");
        clearTheRoom();
        clearTheRoom();
    }

    private void comeToTheGuardsBehindTheWalls() {
        comeToTheColumns();
        IntStream.range(0, WALLS).forEach(row -> slay(column(row, 0)));
    }

    private void comeToTheSamples() {
        comeToTheGuardsBehindTheWalls();
        clearTheRoom();
    }

    private void touchByNumber(String numbers) {
        final List<Attackable> stones = stones();
        for (int number = 1; number <= stones.size(); number++) {
            play.firstTalk(leader, stones.get(numbers.indexOf(Character.forDigit(number, 10))));
        }
    }

    private Attackable column(int row, int number) {
        final Location place = new Location(148_660 + (125 * number), 179_280 - (125 * row), -6_115, 16_215);
        return inOrder.stream()
                .filter(npc -> (npc.getId() == COLUMN) && places.get(npc).equals(place))
                .findFirst()
                .orElseThrow();
    }

    @Nested
    class Entry {
        private void isRefusedFor(MessageKey reason) {
            assertThat(toldToTheParty)
                    .containsExactly(MessageShown.builder(reason).player("Mate").build());
            nobodyEntered();
        }

        private void nobodyEntered() {
            verify(manager, never()).createDynamicInstance(anyInt());
            players.values().forEach(player -> verify(player, never()).teleToLocation(any(), anyInt(), anyInt()));
        }

        @Test
        void entry_shouldLeadBothToTheFirstRoom() {
            enter();

            verify(leader).teleToLocation(ENTRANCE, RUN, 0);
            verify(mate).teleToLocation(ENTRANCE, RUN, 0);
            assertThat(news()).containsExactly("start");
        }

        @Test
        void entry_shouldBeRefused_withoutAParty() {
            play.talk(leader, YIYEN);

            verify(leader).tell(MessageKey.YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER);
            nobodyEntered();
        }

        @Test
        void entry_shouldBeRefused_whenAnotherOneLeads() {
            unite(leader, mate);

            play.talk(mate, YIYEN);

            verify(mate).tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            nobodyEntered();
        }

        @Test
        void entry_shouldBeRefused_forThree() {
            unite(leader, mate, person("Third"));

            play.talk(leader, YIYEN);

            verify(leader).tell(MessageKey.YOU_CANNOT_ENTER_DUE_TO_THE_PARTY_HAVING_EXCEEDED_THE_LIMIT);
            nobodyEntered();
        }

        @Test
        void entry_shouldBeRefused_belowLevel78() {
            when(mate.getLevel()).thenReturn(77);

            enter();

            isRefusedFor(MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY);
        }

        @Test
        void entry_shouldBeRefused_whenTheOtherOneIsFarAway() {
            when(mate.getX()).thenReturn(1_001);

            enter();

            isRefusedFor(MessageKey.C1_IS_IN_A_LOCATION_WHICH_CANNOT_BE_ENTERED_THEREFORE_IT_CANNOT_BE_PROCESSED);
        }
    }

    @Nested
    class Rooms {
        @Test
        void rooms_shouldOpenOneAfterTheOther() {
            enter();
            assertThat(news()).containsExactly("start");
            clearTheRoom();
            assertThat(news()).containsExactlyInAnyOrder("24230001", "hall");
            clearTheRoom();
            assertThat(news()).containsExactlyInAnyOrder("24230002", "firstRoom");
            clearTheRoom();
            assertThat(news()).containsExactlyInAnyOrder("symbolOfFaith", "hall");
            clearTheRoom();
            assertThat(news()).containsExactlyInAnyOrder("24230005", "monoliths");
            touchByNumber("123456");
            assertThat(news()).containsExactlyInAnyOrder("symbolOfAdversity", "hall");
            clearTheRoom();
            assertThat(news()).containsExactlyInAnyOrder("24230003", "thirdRoom");
            clearTheRoom();
            assertThat(news()).containsExactly("24230004");
            assertThat(standing(COLUMN, COLUMN)).hasSize(35);
            for (int row = 0; row < (WALLS - 1); row++) {
                slay(column(row, 0));
                assertThat(news()).containsExactly(String.valueOf(24_230_007 + row));
            }
            slay(column(6, 0));
            assertThat(news()).containsExactlyInAnyOrder("24230013", "symbolOfAdventure", "thirdRoom");
            clearTheRoom();
            assertThat(news()).containsExactly("24230006");
            final List<Attackable> samples = samples();
            assertThat(samples).hasSize(7);
            List.of(0, 2, 4).forEach(real -> strike(samples.get(real)));
            play.pass(Duration.ofMillis(1_500));
            assertThat(news()).containsExactly("symbolOfTruth");
        }

        @Test
        void room_shouldStayShut_untilTheKillOfTheLastOneIsTold() {
            enter();
            news();
            final List<Attackable> both = guards();
            both.forEach(guard -> when(guard.isDead()).thenReturn(true));

            play.kill(leader, both.getLast());
            assertThat(news()).isEmpty();
            play.kill(leader, both.getFirst());

            assertThat(news()).contains("24230001");
        }
    }

    @Nested
    class Monoliths {
        @ParameterizedTest(name = "order {0}")
        @CsvSource({
            "0,  123456", "1,  654321", "2,  456321", "3,  263514", "4,  415623",
            "5,  351624", "6,  613452", "7,  561243", "8,  526341", "9,  152634",
            "10, 123654", "11, 643152", "12, 352416", "13, 324516", "14, 543162"
        })
        void stones_shouldVanish_afterTheLastOfTheirOrder(int order, String numbers) {
            draws.put(ORDERS_OF_THE_STONES, order);
            comeToTheMonoliths();
            final Attackable first = stones().get(numbers.indexOf('1'));
            news();

            touchByNumber(numbers);

            assertThat(stones()).isEmpty();
            assertThat(golems()).isEmpty();
            assertThat(shown).hasSize(6).startsWith(SkillAnimationPlayed.of(first, 5441, 1, 1));
            assertThat(news()).contains("symbolOfAdversity");
            assertThat(play.pagesOf(leader)).isEmpty();
        }

        @ParameterizedTest(name = "place {0}")
        @CsvSource({
            "0, 18369, 148060, 181389",
            "1, 18370, 147910, 181173",
            "2, 18369, 147810, 181334",
            "3, 18370, 147713, 181179",
            "4, 18369, 147569, 181410",
            "5, 18370, 147810, 181517",
            "6, 18369, 147805, 181281"
        })
        void wrongStone_shouldCallAGolem_thatDoesNotWander(int place, int golemId, int x, int y) {
            draws.put(PLACES_OF_THE_GOLEMS, place);
            comeToTheMonoliths();

            play.firstTalk(leader, stones().get(1));

            verify(spawns).spawn(golemId, new Location(x, y, -6_117), RUN);
            verify(ai).letWander(golems().getFirst(), false);
            assertThat(shown).isEmpty();
        }

        @Test
        void wrongStone_shouldCallNoSecondGolem_untilTheKillOfTheFirstIsTold() {
            comeToTheMonoliths();
            final Attackable stone = stones().get(1);
            play.firstTalk(leader, stone);
            final Attackable golem = golems().getFirst();
            final boolean isKillHeard =
                    WorldLoopExtension.callInPass(() -> golem.getTemplate().hasListener(EventType.ON_ATTACKABLE_KILL));

            play.firstTalk(leader, stone);
            assertThat(golems()).containsExactly(golem);
            when(golem.isDead()).thenReturn(true);
            when(golem.isKillUntold()).thenReturn(isKillHeard);
            play.firstTalk(leader, stone);
            assertThat(golems()).isEmpty();
            when(golem.isKillUntold()).thenReturn(false);
            play.firstTalk(leader, stone);

            assertThat(golems()).hasSize(1);
        }

        @Test
        void stone_shouldBeWrongTheSecondTime_andEachHasAGolemOfItsOwn() {
            comeToTheMonoliths();
            final List<Attackable> stones = stones();

            play.firstTalk(leader, stones.get(0));
            play.firstTalk(leader, stones.get(0));
            play.firstTalk(leader, stones.get(2));
            assertThat(golems()).hasSize(2);
            stones.subList(1, 6).forEach(stone -> play.firstTalk(leader, stone));

            assertThat(stones()).isEmpty();
        }

        @Test
        void clickOnAStone_shouldDoNothing_whenTheLastOneHasBeenTouchedMeanwhile() {
            comeToTheMonoliths();
            final List<Attackable> stones = stones();
            touchByNumber("123456");
            news();

            play.firstTalk(leader, stones.getFirst());

            assertThat(golems()).isEmpty();
            assertThat(news()).isEmpty();
        }
    }

    @Nested
    class Columns {
        @ParameterizedTest(name = "pattern {0}")
        @CsvSource({"0, 11010", "1, 01101", "2, 10110", "3, 01011", "4, 10101"})
        void columns_shouldStandInRows_andTheFalseOnesCannotBeHurt(int pattern, String real) {
            draws.put(PATTERNS_OF_A_ROW, pattern);

            comeToTheColumns();

            for (int row = 0; row < WALLS; row++) {
                for (int number = 0; number < real.length(); number++) {
                    final Attackable column = column(row, number);
                    assertThat(column.isInvul()).isEqualTo(real.charAt(number) == '0');
                    assertThat(column.isCoreAIDisabled()).isTrue();
                }
            }
        }

        @Test
        void struckColumn_shouldWakeOnce_andAttackThePlayer() {
            comeToTheColumns();
            final Attackable column = column(0, 0);

            strike(column);
            strike(column);

            verify(ai).resume(column);
            verify(ai).attack(column, leader, 1);
            assertThat(guards()).isEmpty();
        }

        @ParameterizedTest(name = "draw {0}")
        @CsvSource({"11, 1", "12, 0"})
        void falseColumn_shouldCallAGuardToThePlayer_withTwelvePercent(int draw, int called) {
            comeToTheColumns();
            draws.put(PERCENT, draw);
            when(leader.getX()).thenReturn(1);
            when(leader.getY()).thenReturn(2);
            when(leader.getZ()).thenReturn(3);

            strike(column(0, 2));

            verify(spawns, times(called)).spawn(22_272, new Location(1, 2, 3), RUN);
            assertThat(guards()).hasSize(called);
        }

        @Test
        void columnOfALaterRow_shouldOpenItsWall_onceTheOneBeforeIsOpen() {
            comeToTheColumns();
            news();

            slay(column(1, 0));
            assertThat(news()).isEmpty();
            slay(column(0, 0));

            assertThat(news()).containsExactly("24230007", "24230008");
            slay(column(0, 1));
            assertThat(news()).isEmpty();
        }

        @Test
        void lastWalls_shouldEndTheRoomOnce_whenTheLastRowFallsBeforeTheOneBefore() {
            comeToTheColumns();
            IntStream.range(0, WALLS - 2).forEach(row -> slay(column(row, 0)));
            news();

            slay(column(6, 0));
            assertThat(news()).isEmpty();
            slay(column(5, 0));
            assertThat(news()).containsExactly("24230012", "24230013", "symbolOfAdventure", "thirdRoom");
            slay(column(6, 1));

            assertThat(news()).isEmpty();
        }

        @Test
        void columns_shouldSleepOn_onceEveryWallIsOpen() {
            comeToTheGuardsBehindTheWalls();
            final Attackable column = column(3, 2);
            final List<Attackable> guards = guards();

            strike(column);

            verify(ai, never()).resume(column);
            assertThat(guards()).isEqualTo(guards);
        }
    }

    @Nested
    class Samples {
        private Attackable real(int number) {
            return latest(FIRST_SAMPLE + List.of(0, 2, 4).get(number));
        }

        private Attackable fake(int number) {
            return latest(FIRST_SAMPLE + List.of(1, 3, 5, 6).get(number));
        }

        private Attackable latest(int npcId) {
            return standing(npcId, npcId).getLast();
        }

        @ParameterizedTest(name = "pattern {0}")
        @CsvSource({
            "0, 1010100",
            "1, 0010110",
            "2, 0001011",
            "3, 1011000",
            "4, 1100010",
            "5, 0101010",
            "6, 0001110",
            "7, 1010010",
            "8, 0110001"
        })
        void samples_shouldStandInARow_threeOfThemTrue(int pattern, String real) {
            draws.put(PATTERNS_OF_THE_SAMPLES, pattern);

            comeToTheSamples();

            final List<Attackable> samples = samples();
            assertThat(samples).hasSize(real.length());
            for (int number = 0; number < real.length(); number++) {
                final Attackable sample = samples.get(number);
                assertThat(sample.getId()).isEqualTo(FIRST_SAMPLE + number);
                assertThat(places.get(sample))
                        .isEqualTo(new Location(148_720 + (65 * number), 182_145, -6_117, 48_810));
                assertThat(sample.isCoreAIDisabled()).isTrue();
                verify(ai).letWander(sample, false);
                strike(sample);
                assertThat(sample.isCoreAIDisabled()).isEqualTo(real.charAt(number) == '1');
            }
        }

        @ParameterizedTest(name = "draw {0}: {1} speak")
        @CsvSource({"66, 7", "67, 3", "94, 3", "95, 0"})
        void samples_shouldPraiseThemselves_theTrueOnesMoreOften(int draw, int speaking) {
            comeToTheGuardsBehindTheWalls();
            draws.put(PERCENT, draw);
            draws.put(5, 1);

            clearTheRoom();

            verify(speech, times(speaking)).sayInGeneralChat(any(), eq(NpcStringId.PICK_ME));
        }

        @Test
        void trueOne_shouldVanishAfterASecondAndAHalf() {
            comeToTheSamples();
            final Attackable sample = real(0);
            draws.put(4, 2);

            strike(sample);
            strike(sample);

            verify(speech).say(sample, NpcStringId.YOU_VE_DONE_WELL);
            play.pass(Duration.ofMillis(1_499));
            assertThat(samples()).contains(sample);
            play.pass(Duration.ofMillis(1));
            assertThat(samples()).hasSize(6).doesNotContain(sample);
        }

        @Test
        void trueOne_shouldNotLoseTheRound_whenABlowIsToldAfterItVanished() {
            comeToTheSamples();
            news();
            final Attackable sample = real(0);
            strike(sample);
            play.pass(Duration.ofMillis(1_500));

            strike(sample);
            strike(real(1));
            strike(real(2));
            play.pass(Duration.ofMillis(1_500));

            assertThat(news()).containsExactly("symbolOfTruth");
        }

        @Test
        void thirdTrueOne_shouldEndTheMansionOnce_whenTheNextOneVanishes() {
            comeToTheSamples();
            news();
            strike(real(0));
            strike(real(1));
            play.pass(Duration.ofSeconds(1));
            strike(real(2));

            play.pass(Duration.ofMillis(500));
            assertThat(samples()).isEmpty();
            play.pass(Duration.ofSeconds(10));

            assertThat(news()).containsExactly("symbolOfTruth");
        }

        @Test
        void toldKill_shouldEndTheMansionOnce_whenAllThreeAreFound() {
            comeToTheSamples();
            news();
            final List<Attackable> found = List.of(real(0), real(1), real(2));
            found.forEach(DarkCloudMansionTest.this::strike);

            slay(found.get(0));
            assertThat(samples()).isEmpty();
            slay(found.get(1));
            play.pass(Duration.ofSeconds(10));

            assertThat(news()).containsExactly("symbolOfTruth");
        }

        @Test
        void toldKillOfATrueOne_shouldLeaveTheOthers_whenNotAllAreFound() {
            comeToTheSamples();
            final Attackable sample = real(0);
            strike(sample);

            slay(sample);

            assertThat(samples()).hasSize(6);
        }

        @Test
        void falseOne_shouldFight_andBeLeftAloneWithWhoStruckIt() {
            comeToTheSamples();
            final Attackable fake = fake(0);
            draws.put(3, 1);

            strike(fake);
            strike(fake);

            verify(speech).say(fake, NpcStringId.YOU_VE_BEEN_FOOLED);
            verify(ai).attack(fake, leader, 1);
            play.pass(Duration.ofMillis(3_999));
            verify(speech, never()).say(any(), eq(NpcStringId.CAN_T_YOU_EVEN_FIND_OUT));
            play.pass(Duration.ofMillis(1));
            verify(speech, times(3)).say(any(), eq(NpcStringId.CAN_T_YOU_EVEN_FIND_OUT));
            verify(speech).say(real(2), NpcStringId.CAN_T_YOU_EVEN_FIND_OUT);
            play.pass(Duration.ofMillis(499));
            assertThat(samples()).hasSize(7);
            play.pass(Duration.ofMillis(1));
            assertThat(samples()).containsExactly(fake);
        }

        @Test
        void lostRound_shouldBeginAnewWithAnotherPattern_sixSecondsAfterTheKillIsTold() {
            comeToTheSamples();
            final Attackable fake = fake(0);
            strike(fake);
            slay(fake);
            assertThat(samples()).isEmpty();
            draws.put(PATTERNS_OF_THE_SAMPLES, 8);

            play.pass(Duration.ofMillis(5_999));
            assertThat(samples()).isEmpty();
            play.pass(Duration.ofMillis(1));

            final List<Attackable> samples = samples();
            assertThat(samples).hasSize(7);
            news();
            List.of(1, 2, 6).forEach(real -> strike(samples.get(real)));
            play.pass(Duration.ofMillis(1_500));
            assertThat(news()).containsExactly("symbolOfTruth");
        }

        @Test
        void lostRound_shouldWaitForEachFalseOneThatWasStruck() {
            comeToTheSamples();
            final Attackable first = fake(0);
            final Attackable second = fake(1);
            strike(first);
            strike(second);
            strike(real(0));

            slay(first);
            assertThat(samples()).containsExactly(second);
            play.pass(Duration.ofSeconds(10));
            assertThat(samples()).containsExactly(second);
            slay(second);
            play.pass(Duration.ofSeconds(6));

            assertThat(samples()).hasSize(7);
        }

        @Test
        void lostRound_shouldStayLost_whenTheFalseOneIsStruckAfterTheThirdTrueOne() {
            comeToTheSamples();
            news();
            final Attackable fake = fake(0);
            IntStream.range(0, 3).forEach(number -> strike(real(number)));
            strike(fake);

            play.pass(Duration.ofMillis(1_500));
            assertThat(samples()).hasSize(4).contains(fake);
            slay(fake);
            play.pass(Duration.ofSeconds(6));

            assertThat(samples()).hasSize(7);
            assertThat(news()).isEmpty();
        }

        /** The body of the true one goes with the kill of the false one, and its own kill is told after that. */
        @Test
        void lostRound_shouldBeginAnewOnlyOnce_whenAKillIsToldAfterTheLastOne() {
            comeToTheSamples();
            final Attackable fake = fake(0);
            final Attackable real = real(0);
            strike(fake);
            strike(real);
            when(real.isDead()).thenReturn(true);

            slay(fake);
            play.kill(leader, real);
            play.pass(Duration.ofSeconds(6));

            assertThat(samples()).hasSize(7);
        }
    }

    @Nested
    class SymbolOfTruth {
        private Attackable symbol;

        @BeforeEach
        void bringTheSymbol() {
            enter();
            symbol = appear(SYMBOL_OF_TRUTH);
        }

        @Test
        void firstTalk_shouldGiveOneCrystal_andOpenThePageEachTime() {
            play.firstTalk(leader, symbol);
            play.firstTalk(leader, symbol);

            assertThat(bag.content()).isEqualTo(Map.of(CRYSTAL, 1L));
            assertThat(play.pagesOf(leader)).containsExactly("32291.htm", "32291.htm");
        }

        @Test
        void page_shouldLeadBackToTheScript() throws IOException {
            assertThat(Files.readString(Path.of("data/scripts/instances/DarkCloudMansion/32291.htm")))
                    .contains("\"bypass -h Script DarkCloudMansion\"");
        }

        @Test
        void talk_shouldLeadOutForGood_andTheLastOneClosesTheMansion() {
            play.talk(leader, symbol);

            verify(leader).teleToLocation(OUTSIDE, 0, 0);
            verify(instance, never()).setEmptyDestroyTime(0);
            assertThat(WorldLoopExtension.callInPass(() -> run.allowedHandles()))
                    .containsExactly(mate.getObjectId());

            play.talk(mate, symbol);

            verify(mate).teleToLocation(OUTSIDE, 0, 0);
            verify(instance).setEmptyDestroyTime(0);
        }
    }
}
