/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Zones.TullyDetonator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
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
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;
import org.apache.commons.lang3.StringUtils;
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
class TullyDetonatorTest {
    // A loop per test: a detonator leaves its timers scheduled.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private static final int TULLY = 25544;
    private static final int CONTRAPTION = 32371;
    private static final int GOLEM = 22392;
    private static final int GHOST = 32370;
    private static final int TOMBSTONE = 32344;
    private static final int FIRST_MEDAL = 10427;
    private static final Location HIS_ROOM = new Location(-12557, 273901, -9000);
    private static final Location GHOST_THAT_HIDES = new Location(-11984, 272928, -9040, 23644);
    private static final Location GHOST_OF_TULLY = new Location(-14643, 274588, -9040, 49152);
    private static final Location SIXTH_FLOOR = new Location(-12176, 279696, -13596);
    private static final Duration TEN_SECONDS = Duration.ofSeconds(10);

    private final Spawns spawns = mock(Spawns.class);
    private final Movements movements = mock(Movements.class);
    private final Speech speech = mock(Speech.class);
    private final Medals medals = new Medals();
    private final Map<Npc, Location> standing = new LinkedHashMap<>();
    private final Map<Integer, Npc> byHandle = new HashMap<>();
    private final Map<Integer, Door> doors = new HashMap<>();
    private final Set<Integer> opened = new HashSet<>();
    private final List<Boolean> damage = new ArrayList<>();
    private final List<String> shouts = new ArrayList<>();
    private final Deque<Integer> rolls = new ArrayDeque<>();
    private final List<AutoCloseable> bindings = new ArrayList<>();
    private int nextHandle = 1_000;
    private ScriptPlay play;
    private Player player;

    /** Each player has a bag of their own. */
    private static final class Medals extends Items {
        private final Map<Player, List<Integer>> bags = new HashMap<>();

        private List<Integer> of(Player player) {
            return bags.computeIfAbsent(player, _ -> new ArrayList<>());
        }

        @Override
        public boolean has(Player player, int itemId) {
            return of(player).contains(itemId);
        }

        @Override
        public Item give(Player player, int itemId, long count) {
            of(player).add(itemId);
            return null;
        }

        @Override
        public boolean take(Player player, int itemId, long count) {
            assertThat(count).isEqualTo(1);
            return of(player).remove((Integer) itemId);
        }
    }

    @BeforeEach
    void setUp() {
        final RandomGenerator dice = new RandomGenerator() {
            @Override
            public long nextLong() {
                throw new AssertionError("a draw the test does not know");
            }

            @Override
            public int nextInt(int bound) {
                assertThat(bound).isEqualTo(1_000);
                return rolls.remove();
            }
        };
        bind(FixedClockBinding.bind(WorldLoopExtension.callInPass(ClockBridge::clock), () -> dice));
        bind(mockStatic(World.class))
                .when(() -> World.findObject(anyInt()))
                .thenAnswer(call -> byHandle.get(call.<Integer>getArgument(0)));
        final MockedStatic<Doors> doorMoves = bind(mockStatic(Doors.class));
        doorMoves
                .when(() -> Doors.get(anyInt()))
                .thenAnswer(call -> doors.computeIfAbsent(call.getArgument(0), _ -> mock(Door.class)));
        doorMoves.when(() -> Doors.open(any())).thenAnswer(call -> {
            doors.forEach((number, door) -> {
                if (door == call.getArgument(0)) {
                    opened.add(number);
                }
            });
            return null;
        });
        final ZoneType damageZone = mock(ZoneType.class);
        doAnswer(call -> damage.add(call.getArgument(0))).when(damageZone).setEnabled(anyBoolean());
        final ZoneManager zones = mock(ZoneManager.class);
        when(zones.getZoneById(200011)).thenReturn(damageZone);
        bind(mockStatic(ZoneManager.class)).when(ZoneManager::getInstance).thenReturn(zones);

        play = bind(new ScriptPlay(
                new TullyDetonator(ScriptPlay.timers(), spawns, movements, speech, medals, new Parties())));
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            final Npc npc = npc(call.getArgument(0), call.getArgument(1));
            standing.put(npc, call.getArgument(1));
            return npc;
        });
        doAnswer(call -> {
                    final Npc npc = call.getArgument(0);
                    standing.remove(npc);
                    byHandle.remove(npc.getObjectId());
                    Lives.end(npc);
                    return null;
                })
                .when(spawns)
                .despawn(any());
        doAnswer(call -> shouts.add(call.<NpcStringId>getArgument(1)
                        + (call.getArguments().length > 2 ? " " + call.getArgument(2) : "")))
                .when(speech)
                .shout(any(), any(NpcStringId.class), any(String[].class));
        player = player(PlayerClass.DUELIST);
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

    private Player player(PlayerClass playerClass) {
        final Player one = play.player();
        when(one.getPlayerClass()).thenReturn(playerClass);
        return one;
    }

    private Attackable npc(int npcId, Location place) {
        final Attackable npc = play.npc(npcId);
        final int handle = nextHandle++;
        when(npc.getObjectId()).thenReturn(handle);
        when(npc.isInsideRadius3D(any(ILocational.class), anyInt()))
                .thenAnswer(call -> distance(place, call.getArgument(0), true) <= call.<Integer>getArgument(1));
        when(npc.isInsideRadius2D(any(ILocational.class), anyInt()))
                .thenAnswer(call -> distance(place, call.getArgument(0), false) <= call.<Integer>getArgument(1));
        when(npc.getX()).thenReturn(place.getX());
        when(npc.getY()).thenReturn(place.getY());
        when(npc.getZ()).thenReturn(place.getZ());
        byHandle.put(handle, npc);
        return npc;
    }

    private static double distance(ILocational one, ILocational other, boolean withHeight) {
        final double height = withHeight ? one.getZ() - other.getZ() : 0;
        return Math.sqrt(
                Math.pow(one.getX() - other.getX(), 2) + Math.pow(one.getY() - other.getY(), 2) + (height * height));
    }

    private void slayTully() {
        play.kill(player, npc(TULLY, HIS_ROOM));
    }

    private List<Attackable> all(int npcId) {
        return standing.keySet().stream()
                .filter(npc -> npc.getId() == npcId)
                .map(Attackable.class::cast)
                .toList();
    }

    private void passSeconds(int seconds) {
        for (int i = 0; i < seconds / 10; i++) {
            play.pass(TEN_SECONDS);
        }
    }

    @Nested
    class Detonator {
        @Test
        void death_shouldLeaveFourteenBehind_theFirstAtOnce() {
            try (BusyMassWork work = new BusyMassWork()) {
                slayTully();
                assertThat(standing.keySet())
                        .singleElement()
                        .isEqualTo(all(CONTRAPTION).getFirst());
                verify(speech)
                        .shout(
                                all(CONTRAPTION).getFirst(),
                                NpcStringId.DETONATOR_INITIALIZATION_TIME_SET_FOR_S1_MINUTE_S_FROM_NOW,
                                "10");
                work.end();
            }

            assertThat(standing.entrySet().stream().map(npc -> npc.getKey().getId() + " " + npc.getValue()))
                    .containsExactly(
                            CONTRAPTION + " " + new Location(-12524, 273932, -9014, 49151),
                            CONTRAPTION + " " + new Location(-10831, 273890, -9040, 81895),
                            CONTRAPTION + " " + new Location(-10817, 273986, -9040, -16452),
                            CONTRAPTION + " " + new Location(-13773, 275119, -9040, 8428),
                            CONTRAPTION + " " + new Location(-11547, 271772, -9040, -19124),
                            GOLEM + " " + new Location(-10832, 273808, -9040, 0),
                            GOLEM + " " + new Location(-10816, 274096, -9040, 14964),
                            GOLEM + " " + new Location(-13824, 275072, -9040, -24644),
                            GOLEM + " " + new Location(-11504, 271952, -9040, 9328),
                            GOLEM + " " + new Location(-11680, 275353, -9040, 0),
                            GOLEM + " " + new Location(-12388, 271668, -9040, 0),
                            GHOST + " " + GHOST_THAT_HIDES,
                            GHOST + " " + GHOST_OF_TULLY,
                            TOMBSTONE + " " + new Location(-14756, 274788, -9040, -13868));
            assertThat(opened).containsExactlyInAnyOrder(19260051, 19260052);
        }

        @ParameterizedTest(name = "{0} away on the ground, {1} higher: {2}")
        @CsvSource({"1000, 5000, 14", "1001, 0, 0"})
        void death_shouldCount_nearHisRoomOnly(int away, int higher, int left) {
            play.kill(
                    player,
                    npc(TULLY, new Location(HIS_ROOM.getX() + away, HIS_ROOM.getY(), HIS_ROOM.getZ() + higher)));

            assertThat(standing).hasSize(left);
        }

        @Test
        void detonator_shouldCountDown_andSetTheDamageOff() {
            slayTully();
            shouts.clear();

            passSeconds(50);
            assertThat(shouts).isEmpty();
            passSeconds(10);
            assertThat(shouts).containsExactly("S1_MINUTE_S_ARE_REMAINING 9");
            passSeconds(500);
            assertThat(shouts)
                    .containsExactly(
                            "S1_MINUTE_S_ARE_REMAINING 9",
                            "S1_MINUTE_S_ARE_REMAINING 8",
                            "S1_MINUTE_S_ARE_REMAINING 7",
                            "S1_MINUTE_S_ARE_REMAINING 6",
                            "S1_MINUTE_S_ARE_REMAINING 5",
                            "S1_MINUTE_S_ARE_REMAINING 4",
                            "S1_MINUTE_S_ARE_REMAINING 3",
                            "S1_MINUTE_S_ARE_REMAINING 2",
                            "S1_SECOND_S_REMAINING 60",
                            "S1_SECOND_S_REMAINING 50",
                            "S1_SECOND_S_REMAINING 40");
        }

        @Test
        void detonator_shouldGoOffWhenItHasAnnounced_andStop() {
            slayTully();
            passSeconds(590);
            assertThat(damage).isEmpty();
            assertThat(standing).hasSize(14);

            passSeconds(10);
            assertThat(damage).containsExactly(true);
            assertThat(standing.keySet()).extracting(Npc::getId).containsExactly(GHOST, GHOST, TOMBSTONE);
            shouts.clear();

            play.pass(Duration.ofMinutes(5).minusMillis(1));
            assertThat(damage).containsExactly(true);
            play.pass(Duration.ofMillis(1));
            assertThat(damage).containsExactly(true, false);
            play.kill(player, npc(GOLEM, HIS_ROOM));
            assertThat(shouts).isEmpty();
            verify(speech, never()).say(any(), any());
        }

        /** Each row: seconds left, the roll, the seconds left afterwards and whether the speaker shouts. */
        @ParameterizedTest(name = "{0} s left, a roll of {1}: {2} s")
        @CsvSource({
            "600, 700, 420, true",
            "190, 999, 60, true",
            "180, 700, 180, false",
            "240, 700, 60, true",
            "420, 699, 600, true",
            "430, 699, 430, false",
            "10, 0, 190, true"
        })
        void golem_shouldChangeTheTime(int left, int roll, int after, boolean shouted) {
            slayTully();
            passSeconds(600 - left);
            shouts.clear();
            final Attackable golem = all(GOLEM).getFirst();
            rolls.add(roll);

            play.kill(player, golem);

            final boolean error = roll >= 700;
            verify(speech)
                    .say(
                            golem,
                            error
                                    ? NpcStringId.A_FATAL_ERROR_HAS_OCCURRED
                                    : NpcStringId.TIME_RIFT_DEVICE_ACTIVATION_SUCCESSFUL);
            assertThat(shouts)
                    .isEqualTo(
                            shouted
                                    ? List.of(
                                            error
                                                    ? "ZZZZ_CITY_INTERFERENCE_ERROR_FORWARD_EFFECT_CREATED"
                                                    : "ZZZZ_CITY_INTERFERENCE_ERROR_RECURRENCE_EFFECT_CREATED")
                                    : List.of());
            passSeconds(after - 10);
            assertThat(damage).isEmpty();
            passSeconds(10);
            assertThat(damage).containsExactly(true);
        }

        @Test
        void tully_shouldClearAway_whatHeHasLeft_whenHeAppearsInHisRoom() {
            slayTully();

            play.spawn(npc(TULLY, new Location(HIS_ROOM.getX(), HIS_ROOM.getY(), HIS_ROOM.getZ() + 1_001)));
            assertThat(standing).hasSize(14);

            try (BusyMassWork work = new BusyMassWork()) {
                play.spawn(npc(TULLY, HIS_ROOM));
                assertThat(standing).hasSize(14);
                work.end();
            }
            assertThat(standing).isEmpty();
        }

        @Test
        void ghostAndTombstone_shouldShowTheWay_fromTheStartUntilTullyAppears() {
            play.start();
            assertThat(standing.values()).containsExactly(GHOST_OF_TULLY, new Location(-14756, 274788, -9040, -13868));

            play.spawn(npc(TULLY, HIS_ROOM));

            assertThat(standing).isEmpty();
        }
    }

    @Nested
    class Contraptions {
        /** Somebody touches it with success. */
        private void wake(Npc contraption) {
            rolls.add(0);
            play.click(player(PlayerClass.DUELIST), contraption, "touch_device");
        }

        @Test
        void contraption_shouldGiveItsMedal_onlyOnceItWorks() {
            slayTully();
            final Npc contraption = all(CONTRAPTION).get(1);

            play.click(player, contraption, "take_reward");
            assertThat(medals.of(player)).isEmpty();
            assertThat(play.pagesOf(player)).containsExactly("32371-04.htm");
            assertThat(standing).containsKey(contraption);

            wake(contraption);
            play.click(player, contraption, "take_reward");
            assertThat(medals.of(player)).containsExactly(FIRST_MEDAL + 1);
        }

        @ParameterizedTest(name = "the contraption {0}")
        @ValueSource(ints = {0, 1, 2, 3, 4})
        void medal_shouldBeThatOfItsPlace(int number) {
            slayTully();
            final Npc contraption = all(CONTRAPTION).get(number);
            wake(contraption);

            play.click(player, contraption, "take_reward");

            assertThat(medals.of(player)).containsExactly(FIRST_MEDAL + number);
            assertThat(play.pagesOf(player)).isEmpty();
            assertThat(standing.containsKey(contraption)).isEqualTo(number == 0);
        }

        @Test
        void firstContraption_shouldGiveItsMedalOnce() {
            slayTully();
            final Npc first = all(CONTRAPTION).getFirst();
            wake(first);
            play.click(player, first, "take_reward");
            final Player other = player(PlayerClass.DUELIST);

            play.click(other, first, "take_reward");

            assertThat(medals.of(other)).isEmpty();
            assertThat(play.pagesOf(other)).containsExactly("32371-05.htm");
        }

        @Test
        void contraption_shouldGiveNothing_toWhoHoldsAnyMedal() {
            slayTully();
            medals.give(player, FIRST_MEDAL + 4, 1);
            final Npc contraption = all(CONTRAPTION).get(1);
            wake(contraption);

            play.click(player, contraption, "take_reward");

            assertThat(medals.of(player)).hasSize(1);
            assertThat(play.pagesOf(player)).containsExactly("32371-05.htm");
        }

        /** Of somebody else, who brought it. */
        @Test
        void contraption_shouldGiveNothing_whenTullyHasNotLeftIt() {
            final Npc contraption = npc(CONTRAPTION, HIS_ROOM);
            wake(contraption);

            play.click(player, contraption, "take_reward");

            assertThat(medals.of(player)).isEmpty();
            assertThat(play.pagesOf(player)).isEmpty();
        }

        @ParameterizedTest(name = "{0} rolls {1}: {2}, then clicks it: {3}")
        @CsvSource({
            "WARSMITH, 199, 32371-03.htm, 32371-02.htm",
            "WARSMITH, 200, 32371-04.htm, 32371-04.htm",
            "MAESTRO, 499, 32371-03a.htm, 32371-02.htm",
            "MAESTRO, 500, 32371-04.htm, 32371-04.htm"
        })
        void touch_shouldWakeItOrPutItOutOfOrder(PlayerClass playerClass, int roll, String answer, String click) {
            final Player toucher = player(playerClass);
            final Npc contraption = npc(CONTRAPTION, HIS_ROOM);
            play.firstTalk(toucher, contraption);
            rolls.add(roll);

            play.click(toucher, contraption, "touch_device");
            play.firstTalk(toucher, contraption);

            assertThat(play.pagesOf(toucher))
                    .containsExactly(
                            playerClass == PlayerClass.MAESTRO ? "32371-01a.htm" : "32371-01.htm", answer, click);
        }

        @ParameterizedTest(name = "{0}: {1} is the last that hits")
        @CsvSource({"DUELIST, 299", "MAESTRO, 599"})
        void touch_shouldSucceedMoreOften_onceItWorks(PlayerClass playerClass, int last) {
            final Player toucher = player(playerClass);
            final Npc contraption = npc(CONTRAPTION, HIS_ROOM);
            rolls.addAll(List.of(0, last, last + 1));

            for (int i = 0; i < 3; i++) {
                play.click(toucher, contraption, "touch_device");
            }
            play.firstTalk(toucher, contraption);

            final String works = playerClass == PlayerClass.MAESTRO ? "32371-03a.htm" : "32371-03.htm";
            assertThat(play.pagesOf(toucher)).containsExactly(works, works, "32371-04.htm", "32371-02.htm");
        }

        /** Its page says so: one has to wait before attempting anything else. */
        @Test
        void contraption_shouldStayDark_forEverybody_whileItIsOutOfOrder() {
            final Npc contraption = npc(CONTRAPTION, HIS_ROOM);
            final Player other = player(PlayerClass.MAESTRO);
            rolls.addAll(List.of(999, 0));
            play.click(player, contraption, "touch_device");

            play.pass(Duration.ofMinutes(1).minusMillis(1));
            play.click(other, contraption, "touch_device");
            assertThat(play.pagesOf(other)).containsExactly("32371-04.htm");

            play.pass(Duration.ofMillis(1));
            play.click(other, contraption, "touch_device");
            assertThat(play.pagesOf(other)).containsExactly("32371-04.htm", "32371-03a.htm");
        }

        @Test
        void contraption_shouldBeInOrderAgain_aMinuteLater() {
            final Npc contraption = npc(CONTRAPTION, HIS_ROOM);
            rolls.add(999);
            play.click(player, contraption, "touch_device");
            play.pass(Duration.ofSeconds(30));
            play.click(player, contraption, "touch_device");

            play.pass(Duration.ofSeconds(30).minusMillis(1));
            assertThat(shouts).isEmpty();
            play.pass(Duration.ofMillis(1));
            assertThat(shouts).containsExactly("DE_ACTIVATE_THE_ALARM");
            play.firstTalk(player, contraption);
            assertThat(play.pagesOf(player)).last().isEqualTo("32371-01.htm");
            play.pass(Duration.ofMinutes(1));
            assertThat(shouts).hasSize(1);
        }
    }

    @Nested
    class Ghosts {
        @Test
        void ghosts_shouldBeKnownApart_byTheirPlaces() {
            slayTully();
            final Npc hiding = all(GHOST).getFirst();

            play.firstTalk(player, hiding);
            verify(speech)
                    .say(
                            hiding,
                            NpcStringId
                                    .HA_HA_YOU_WERE_SO_AFRAID_OF_DEATH_LET_ME_SEE_IF_YOU_FIND_ME_IN_TIME_MAYBE_YOU_CAN_FIND_A_WAY);
            assertThat(standing).doesNotContainKey(hiding);
            play.firstTalk(player, all(GHOST).getFirst());
            play.firstTalk(player, npc(GHOST, new Location(-45531 + 100, 245872, -14192)));
            play.firstTalk(player, npc(GHOST, new Location(-45531 + 101, 245872, -14192)));

            assertThat(play.pagesOf(player)).containsExactly("32370-01.htm", "32370-03.htm", "32370-02.htm");
        }

        @Test
        void hidingGhost_shouldLeaveAfter15Minutes() {
            slayTully();
            final Npc hiding = all(GHOST).getFirst();

            play.pass(Duration.ofMinutes(15).minusMillis(1));
            verify(spawns, never()).despawn(hiding);
            play.pass(Duration.ofMillis(1));
            verify(spawns).despawn(hiding);
        }

        @ParameterizedTest
        @ValueSource(strings = {"01a", "01b", "01c", "01d", "01e", "02a", "02b", "02c"})
        void link_shouldOpenItsPage(String page) {
            play.click(player, GHOST, "32370-" + page + ".htm");

            assertThat(play.pagesOf(player)).containsExactly("32370-" + page + ".htm");
        }

        @Test
        void whoIsAlone_shouldGoToTheSixthFloor() {
            play.click(player, npc(GHOST, GHOST_OF_TULLY), "teleport");

            verify(movements).teleport(player, SIXTH_FLOOR);
        }

        @Test
        void party_shouldGoTogether_atTheWordOfItsLeader() {
            final Npc ghost = npc(GHOST, GHOST_OF_TULLY);
            final Player member = player(PlayerClass.DUELIST);
            join(player, member);
            place(player, ghost, 0);

            play.click(member, ghost, "teleport");
            verify(member).tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            place(member, ghost, 3_001);
            play.click(player, ghost, "teleport");
            assertThat(play.pagesOf(player)).containsExactly("32370-01f.htm");
            verifyNoInteractions(movements);

            place(member, ghost, 3_000);
            play.click(player, ghost, "teleport");
            verify(movements).teleportNear(player, SIXTH_FLOOR);
            verify(movements).teleportNear(member, SIXTH_FLOOR);
        }
    }

    private static void join(Player leader, Player member) {
        final Party party = mock(Party.class);
        when(party.isLeader(leader)).thenReturn(true);
        when(party.getMembers()).thenReturn(List.of(leader, member));
        when(leader.getParty()).thenReturn(party);
        when(member.getParty()).thenReturn(party);
    }

    private static void place(Player one, Npc beside, int away) {
        final int x = beside.getX() + away;
        final int y = beside.getY();
        final int z = beside.getZ();
        when(one.getX()).thenReturn(x);
        when(one.getY()).thenReturn(y);
        when(one.getZ()).thenReturn(z);
    }

    @Nested
    class Tombstone {
        private final Location wayOut = new Location(26612, 248567, -2856);
        private Npc tombstone;
        private Player member;

        @BeforeEach
        void setUp() {
            tombstone = npc(TOMBSTONE, new Location(-14756, 274788, -9040));
            member = player(PlayerClass.DUELIST);
            join(player, member);
            place(player, tombstone, 300);
            place(member, tombstone, 300);
        }

        @Test
        void page_shouldDependOnAMedal() {
            play.firstTalk(player, tombstone);
            medals.give(player, FIRST_MEDAL + 3, 1);
            play.firstTalk(player, tombstone);

            assertThat(play.pagesOf(player)).containsExactly("32344-01a.htm", "32344-01.htm");
        }

        @Test
        void whoIsAlone_shouldStay() {
            final Player alone = player(PlayerClass.DUELIST);
            medals.give(alone, FIRST_MEDAL, 1);

            play.talk(alone, tombstone);

            assertThat(play.pagesOf(alone)).containsExactly("32344-03.htm");
        }

        @ParameterizedTest(name = "the medals {0} and {1}, the others {2} away: {3}")
        @CsvSource({
            "'', '', 300, 32344-03.htm",
            "'10427', '10428', 301, 32344-03.htm",
            "'10427 10428 10429 10430', '10427 10430', 300, 32344-02.htm",
            "'10427', '10428', 300, 32344-02.htm"
        })
        void party_shouldStay_withoutTheFiveMedals(String his, String hers, int away, String page) {
            give(player, his);
            give(member, hers);
            place(player, tombstone, away);
            place(member, tombstone, away);

            play.talk(player, tombstone);

            assertThat(play.pagesOf(player)).containsExactly(page);
            verifyNoInteractions(movements);
            assertThat(medals.of(player).size() + medals.of(member).size())
                    .as("the medals they keep")
                    .isEqualTo(StringUtils.countMatches(his + hers, "104"));
        }

        private void give(Player one, String numbers) {
            numbers(numbers).forEach(medal -> medals.give(one, medal, 1));
        }

        private static List<Integer> numbers(String medals) {
            return Stream.of(medals.split(" "))
                    .filter(number -> !number.isEmpty())
                    .map(Integer::valueOf)
                    .toList();
        }

        /** One for each groove, each from another member, and nobody gives a second one of a kind. */
        @ParameterizedTest(name = "{0}: they keep {1}")
        @CsvSource({
            "10427 | 10428 | 10429 | 10430 | 10431, | | | |",
            "10427 10427 | 10428 | 10429 | 10430 | 10431, 10427 | | | |",
            "10427 10428 | 10427 | 10429 | 10430 | 10431, 10427 | | | |",
            "10427 10428 10429 10430 10431 | 10427 | 10428 | 10429 | 10430, 10427 10428 10429 10430 | | | |"
        })
        void tombstone_shouldTakeOneMedal_ofEachOfFiveMembers(String medalsOfEach, String kept) {
            final List<Player> five = partyOfFive(medalsOfEach);

            play.talk(five.getFirst(), tombstone);

            final String[] left = kept.split("\\|", -1);
            for (int i = 0; i < five.size(); i++) {
                assertThat(medals.of(five.get(i))).isEqualTo(numbers(left[i].trim()));
                verify(movements).teleport(five.get(i), wayOut);
            }
            assertThat(play.pagesOf(five.getFirst())).isEmpty();
        }

        @ParameterizedTest
        @ValueSource(strings = {"10427 10428 10429 10430 10431 | | | | ", "10427 10428 | 10429 | 10430 | 10431 | "})
        void tombstone_shouldAskForFiveMembers_withAMedalEach(String medalsOfEach) {
            final List<Player> five = partyOfFive(medalsOfEach);

            play.talk(five.getFirst(), tombstone);

            assertThat(play.pagesOf(five.getFirst())).containsExactly("32344-02.htm");
            verifyNoInteractions(movements);
            assertThat(five.stream().mapToInt(one -> medals.of(one).size()).sum())
                    .as("the medals they keep")
                    .isEqualTo(5);
        }

        private List<Player> partyOfFive(String medalsOfEach) {
            final List<Player> five = new ArrayList<>();
            for (String his : medalsOfEach.split("\\|", -1)) {
                final Player one = player(PlayerClass.DUELIST);
                place(one, tombstone, 300);
                give(one, his.trim());
                five.add(one);
            }
            final Party party = mock(Party.class);
            when(party.getMembers()).thenReturn(five);
            five.forEach(one -> when(one.getParty()).thenReturn(party));
            return five;
        }

        @Test
        void tombstone_shouldNotCountTheMedal_ofWhoStandsTooFarAway() {
            give(player, "10427 10428 10429 10430");
            give(member, "10431");
            place(member, tombstone, 301);

            play.talk(player, tombstone);

            assertThat(play.pagesOf(player)).containsExactly("32344-02.htm");
            assertThat(medals.of(player)).hasSize(4);
        }

        @Test
        void party_shouldGo_whenFiveHoldOneEach() {
            final List<Player> members = new ArrayList<>();
            for (int i = 0; i < 7; i++) {
                final Player one = player(PlayerClass.DUELIST);
                place(one, tombstone, i < 5 ? 300 : 5_995 + i);
                members.add(one);
                if (i < 5) {
                    medals.give(one, FIRST_MEDAL + i, 1);
                }
            }
            when(members.get(5).getZ()).thenReturn(5_000);
            final Party party = mock(Party.class);
            when(party.getMembers()).thenReturn(members);
            members.forEach(one -> when(one.getParty()).thenReturn(party));

            // Anybody may ask.
            play.talk(members.get(3), tombstone);

            members.subList(0, 6).forEach(one -> verify(movements).teleport(one, wayOut));
            verify(movements, times(6)).teleport(any(), any());
            assertThat(play.pagesOf(members.get(3))).isEmpty();
        }
    }
}
