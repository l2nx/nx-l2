/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.sevensigns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyByte;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.event.DomainEvent;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.entity.groups.PartyMessageType;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.managers.DimensionalRiftManager;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.party.PartyTestObjects;
import app.l2nx.highfive.sevensigns.RiftEntered;
import app.l2nx.highfive.sevensigns.RiftLeft;
import app.l2nx.highfive.sevensigns.RiftSettings;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.stream.Collectors;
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

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.RIFT")
class DimensionalRiftTest {
    private static final byte TYPE = 1;
    private static final byte ROOM = 1;
    private static final int JUMP_MIN_SECONDS = 480;
    private static final int JUMP_MAX_SECONDS = 600;

    private final Party party = mock(Party.class);
    private final DimensionalRiftRoom room =
            new DimensionalRiftRoom(TYPE, ROOM, -1000, 1000, -1000, 1000, -100, 100, 0, 0, 0, false);

    private MockedStatic<DimensionalRiftManager> managers;
    private DimensionalRift entered;
    private final ChangedSetting<RiftSettings> settings = ChangedSetting.of(GameSettings.RIFT);

    @BeforeEach
    void stubRooms() {
        final DimensionalRiftManager manager = mock(DimensionalRiftManager.class);
        when(manager.getRoom(TYPE, ROOM)).thenReturn(room);
        managers = mockStatic(DimensionalRiftManager.class);
        managers.when(DimensionalRiftManager::getInstance).thenReturn(manager);
    }

    @AfterEach
    void restore() {
        // Its timers would go on in the rooms of the next test.
        if (entered != null) {
            WorldLoopExtension.runInPass(entered::killRift);
        }
        managers.close();
        settings.close();
    }

    @Nested
    class KillRift {
        @Test
        void killRift_shouldNotThrow_whenRiftIsBetweenRooms() {
            final DimensionalRift rift = enter();
            rift.currentRoom = -1;
            final AtomicReference<Throwable> thrown = new AtomicReference<>();

            WorldLoopExtension.runInPass(() -> thrown.set(catchThrowable(rift::killRift)));

            assertThat(thrown.get()).isNull();
            verify(party).setDimensionalRift(null);
        }

        @Test
        void killRift_shouldCancelTheJump_whenRiftIsBetweenRooms() {
            final DimensionalRift rift = enter();
            rift.currentRoom = -1;
            WorldLoopExtension.runInPass(rift::killRift);

            WorldLoopExtension.passAfter(Duration.ofSeconds(JUMP_MAX_SECONDS));

            verify(party, times(1)).setDimensionalRift(null);
        }

        @Test
        void killRift_shouldEmptyTheRoom_whenRiftIsInARoom() {
            final DimensionalRift rift = enter();
            assertThat(WorldLoopExtension.callInPass(room::isPartyInside)).isTrue();

            WorldLoopExtension.runInPass(rift::killRift);

            assertThat(WorldLoopExtension.callInPass(room::isPartyInside)).isFalse();
        }
    }

    @Nested
    class CreateTeleporterTimer {
        @Test
        void createTeleporterTimer_shouldJumpInAWorldPass_whenTheJumpTimeHasPassed() {
            final List<Boolean> endedInLoop = new ArrayList<>();
            doAnswer(invocation -> {
                        if (invocation.getArgument(0) == null) {
                            endedInLoop.add(WorldPartition.loop().inLoop());
                        }
                        return null;
                    })
                    .when(party)
                    .setDimensionalRift(any());
            enter();

            WorldLoopExtension.passAfter(Duration.ofSeconds(JUMP_MIN_SECONDS - 1));
            assertThat(endedInLoop).isEmpty();

            WorldLoopExtension.passAfter(Duration.ofSeconds(JUMP_MAX_SECONDS - JUMP_MIN_SECONDS + 1));
            assertThat(endedInLoop).containsExactly(true);
            assertThat(WorldLoopExtension.callInPass(room::isPartyInside)).isFalse();
        }
    }

    /** A party of six in rooms 1 to 6, of which the last is that of the boss. */
    @Nested
    class Journey {
        private static final int WAITING_ROOM = 0;
        private static final int BOSS_ROOM = 6;

        private final Map<Integer, DimensionalRiftRoom> rooms = new TreeMap<>();
        private final List<Player> members = new ArrayList<>();
        /** Where each member has been teleported to, by the number of the room. */
        private final Map<Player, List<Integer>> way = new HashMap<>();

        @BeforeEach
        void gather() {
            final DimensionalRiftManager manager = DimensionalRiftManager.getInstance();
            settings.to("min-party=5", "longest-stay=" + JUMP_MIN_SECONDS + "s");
            for (int number = 1; number <= BOSS_ROOM; number++) {
                rooms.put(number, roomNumber(number));
            }
            when(manager.getRoom(anyByte(), anyByte())).thenAnswer(call -> rooms.get((int) call.<Byte>getArgument(1)));
            when(manager.getFreeRooms(TYPE))
                    .thenAnswer(_ -> rooms.entrySet().stream()
                            .filter(entry -> !entry.getValue().isPartyInside())
                            .map(entry -> entry.getKey().byteValue())
                            .collect(Collectors.toCollection(ArrayList::new)));
            doAnswer(call -> way.get(call.<Player>getArgument(0)).add(WAITING_ROOM))
                    .when(manager)
                    .teleportToWaitingRoom(any());
            for (int i = 1; i <= 6; i++) {
                members.add(member(i));
            }
            when(party.getMemberCount()).thenAnswer(_ -> members.size());
            when(party.getLeaderObjectId()).thenReturn(1);
            when(party.getMembers()).thenAnswer(_ -> List.copyOf(members));
            when(party.isInDimensionalRift()).thenReturn(true);
            doAnswer(call -> call.<List<Player>>getArgument(0).addAll(members))
                    .when(party)
                    .collectMembers(any());
        }

        private static DimensionalRiftRoom roomNumber(int number) {
            return new DimensionalRiftRoom(
                    TYPE, (byte) number, -1000, 1000, -1000, 1000, -100, 100, number, 0, 0, number == BOSS_ROOM);
        }

        private Player member(int objectId) {
            final Player player = mock(Player.class);
            final List<Integer> own = new ArrayList<>();
            way.put(player, own);
            when(player.getObjectId()).thenReturn(objectId);
            when(player.getParty()).thenReturn(party);
            when(player.getPort()).thenReturn(ClientPort.DETACHED);
            doAnswer(call -> own.add(call.<Location>getArgument(0).getX()))
                    .when(player)
                    .teleToLocation(any(ILocational.class));
            return player;
        }

        private void onTheLoop(Consumer<DimensionalRift> action, DimensionalRift rift) {
            WorldLoopExtension.runInPass(() -> action.accept(rift));
        }

        private void passTheTimeOfARoom() {
            WorldLoopExtension.passAfter(Duration.ofSeconds(JUMP_MIN_SECONDS));
        }

        private List<Integer> occupied() {
            return WorldLoopExtension.callInPass(() -> rooms.entrySet().stream()
                    .filter(entry -> entry.getValue().isPartyInside())
                    .map(Map.Entry::getKey)
                    .toList());
        }

        @Test
        void party_shouldSeeFourDifferentRooms_andThenLeave() {
            rooms.remove(BOSS_ROOM);
            enter();
            for (int i = 0; i < 4; i++) {
                passTheTimeOfARoom();
            }

            final List<Integer> seen = way.get(members.getFirst());
            assertThat(seen).hasSize(5).doesNotHaveDuplicates().startsWith(1).endsWith(WAITING_ROOM);
            assertThat(way.values()).as("they stay together").allMatch(seen::equals);
            assertThat(occupied()).isEmpty();
        }

        /** The client hears of the quest of the rift before it is brought in, and of its end after it is back. */
        @Test
        void visit_shouldBeTold_beforeTheWayIn_andAfterTheWayOut() {
            final Map<DomainEvent, List<Integer>> roomsSeenBy = new HashMap<>();
            try (MockedStatic<DomainEvents> events = mockStatic(DomainEvents.class)) {
                for (Player member : members) {
                    for (DomainEvent fact : List.of(new RiftEntered(member), new RiftLeft(member))) {
                        events.when(() -> DomainEvents.publish(fact))
                                .then(_ -> roomsSeenBy.put(fact, List.copyOf(way.get(member))));
                    }
                }

                final DimensionalRift rift = enter();
                onTheLoop(it -> it.manualExitRift(members.getFirst(), null), rift);
            }

            assertThat(roomsSeenBy).hasSize(2 * members.size());
            for (Player member : members) {
                assertThat(roomsSeenBy)
                        .containsEntry(new RiftEntered(member), List.of())
                        .containsEntry(new RiftLeft(member), List.of(1, WAITING_ROOM));
            }
        }

        /** By a scroll, to a village after a death, or out of the party, in which the others go on. */
        @ParameterizedTest(name = "out of the party: {0}")
        @ValueSource(booleans = {false, true})
        void whoLeavesEarly_shouldBeToldOnce_andNobodyElse(boolean leavesTheParty) {
            final List<Player> told = new ArrayList<>();
            final Player gone = members.getLast();
            final DimensionalRift rift = enter();
            try (MockedStatic<DomainEvents> events = mockStatic(DomainEvents.class)) {
                members.forEach(member -> events.when(() -> DomainEvents.publish(new RiftLeft(member)))
                        .then(_ -> told.add(member)));

                if (leavesTheParty) {
                    onTheLoop(it -> it.partyMemberExited(members.removeLast()), rift);
                } else {
                    teleportOut(rift, gone);
                    teleportOut(rift, gone);
                    onTheLoop(it -> it.partyMemberExited(members.removeLast()), rift);
                }
            }

            assertThat(told).containsExactly(gone);
            assertThat(occupied()).containsExactly(1);
        }

        @Test
        void party_shouldHaveOneRoomAtATime() {
            enter();
            passTheTimeOfARoom();

            assertThat(occupied()).containsExactly(way.get(members.getFirst()).getLast());
        }

        @Test
        void party_shouldStayLonger_withTheBoss() {
            rooms.keySet().removeIf(number -> (number != 1) && (number != BOSS_ROOM));
            enter();
            passTheTimeOfARoom();

            passTheTimeOfARoom();
            assertThat(way.get(members.getFirst())).containsExactly(1, BOSS_ROOM);

            WorldLoopExtension.passAfter(Duration.ofSeconds(JUMP_MIN_SECONDS / 2));
            assertThat(way.get(members.getFirst())).hasSize(3);
        }

        @Test
        void party_shouldStayLonger_whenItBeginsWithTheBoss() {
            final DimensionalRiftRoom first = roomNumber(BOSS_ROOM);
            rooms.put(1, first);
            enter();

            passTheTimeOfARoom();
            assertThat(WorldLoopExtension.callInPass(first::isPartyInside)).isTrue();

            WorldLoopExtension.passAfter(Duration.ofSeconds(JUMP_MIN_SECONDS / 2));
            assertThat(WorldLoopExtension.callInPass(first::isPartyInside)).isFalse();
        }

        @Test
        void party_shouldLeave_whenNobodyIsAliveAtTheJump() {
            final DimensionalRift rift = enter();
            onTheLoop(it -> members.forEach(it::memberDead), rift);

            passTheTimeOfARoom();

            assertThat(way.values()).allMatch(List.of(1, WAITING_ROOM)::equals);
        }

        @Test
        void party_shouldGoOn_whenOneOfTheDeadIsRaised() {
            final DimensionalRift rift = enter();
            onTheLoop(
                    it -> {
                        members.forEach(it::memberDead);
                        it.memberRessurected(members.getFirst());
                    },
                    rift);

            passTheTimeOfARoom();

            assertThat(way.get(members.getFirst())).hasSize(2).doesNotContain(WAITING_ROOM);
        }

        private void teleportOut(DimensionalRift rift, Player player) {
            when(player.getX()).thenReturn(50_000);
            onTheLoop(it -> it.memberTeleported(player), rift);
        }

        /** Raised or not: it is out for good. */
        @ParameterizedTest(name = "the leader jumps before the time: {0}")
        @ValueSource(booleans = {false, true})
        void whoHasLeft_shouldStayOutside_whenTheOthersJump(boolean leaderJumps) {
            final Player gone = members.getLast();
            final DimensionalRift rift = enter();
            teleportOut(rift, gone);
            onTheLoop(it -> it.memberRessurected(gone), rift);

            if (leaderJumps) {
                onTheLoop(it -> it.manualTeleport(members.getFirst(), null), rift);
            } else {
                passTheTimeOfARoom();
            }

            assertThat(way.get(gone)).containsExactly(1);
            assertThat(way.get(members.getFirst())).hasSize(2);
        }

        /** Of six, five are enough and four are not. */
        @Test
        void party_shouldLeave_whenTooFewAreLeftInside() {
            final DimensionalRift rift = enter();

            teleportOut(rift, members.get(5));
            assertThat(occupied()).containsExactly(1);

            teleportOut(rift, members.get(4));
            assertThat(occupied()).isEmpty();
            assertThat(way.get(members.getFirst())).containsExactly(1, WAITING_ROOM);
            assertThat(way.get(members.get(4))).as("outside already").containsExactly(1);
        }

        @Test
        void member_shouldStillBeInside_afterATeleportWithinTheRoom() {
            final DimensionalRift rift = enter();

            onTheLoop(it -> members.forEach(it::memberTeleported), rift);

            assertThat(occupied()).containsExactly(1);
        }

        @Test
        void party_shouldLeave_whenItHasTooFewMembers() {
            final DimensionalRift rift = enter();

            onTheLoop(it -> it.partyMemberExited(members.removeLast()), rift);
            assertThat(occupied()).containsExactly(1);

            onTheLoop(it -> it.partyMemberExited(members.removeLast()), rift);
            assertThat(occupied()).isEmpty();
            assertThat(way.get(members.getFirst())).containsExactly(1, WAITING_ROOM);
        }

        /** Of six, one stands outside and one leaves the party. */
        @Test
        void party_shouldLeave_whenTooFewAreInside_howeverManyItHas() {
            final DimensionalRift rift = enter();
            teleportOut(rift, members.getLast());

            onTheLoop(it -> it.partyMemberExited(members.remove(1)), rift);

            assertThat(occupied()).isEmpty();
            assertThat(way.get(members.getFirst())).containsExactly(1, WAITING_ROOM);
        }

        /** Its members alone may be inside. */
        @Test
        void party_shouldLeaveInFiveSeconds_whenSomebodyIsInvited() {
            final DimensionalRift rift = enter();

            onTheLoop(DimensionalRift::partyMemberInvited, rift);
            WorldLoopExtension.passAfter(Duration.ofSeconds(5));

            assertThat(way.get(members.getFirst())).containsExactly(1, WAITING_ROOM);
        }

        @ParameterizedTest(name = "member {0} asks for {1} jumps: rooms seen {2}")
        @CsvSource({"1, 1, 2", "1, 9, 2", "2, 1, 1"})
        void leader_shouldJumpBeforeTheTime_onceInAVisit(int asking, int times, int seen) {
            final DimensionalRift rift = enter();

            for (int i = 0; i < times; i++) {
                onTheLoop(it -> it.manualTeleport(members.get(asking - 1), null), rift);
            }

            assertThat(way.get(members.getFirst())).hasSize(seen).doesNotHaveDuplicates();
            assertThat(occupied()).hasSize(1);
        }

        @Test
        void party_shouldSeeFourRooms_whenTheLeaderChoseOneJump() {
            rooms.remove(BOSS_ROOM);
            final DimensionalRift rift = enter();

            onTheLoop(it -> it.manualTeleport(members.getFirst(), null), rift);
            for (int i = 0; i < 3; i++) {
                passTheTimeOfARoom();
            }

            assertThat(way.get(members.getFirst()))
                    .hasSize(5)
                    .doesNotHaveDuplicates()
                    .endsWith(WAITING_ROOM);
        }

        @ParameterizedTest(name = "member {0}: inside {1}")
        @CsvSource({"1, false", "2, true"})
        void leader_shouldEndTheJourney(int asking, boolean inside) {
            final DimensionalRift rift = enter();

            onTheLoop(it -> it.manualExitRift(members.get(asking - 1), null), rift);

            assertThat(occupied().isEmpty()).isEqualTo(!inside);
            assertThat(way.get(members.getLast()).contains(WAITING_ROOM)).isEqualTo(!inside);
        }
    }

    /** The party itself decides in which order it lets its members go. */
    @Nested
    class WithARealParty {
        private final Player leader = member(268_210_001, "Leader");
        private final Player second = member(268_210_002, "Second");
        private final Player third = member(268_210_003, "Third");
        private final List<Player> sentOut = new ArrayList<>();

        private static Player member(int objectId, String name) {
            final Player player = mock(Player.class);
            when(player.getPort()).thenReturn(ClientPort.DETACHED);
            when(player.getObjectId()).thenReturn(objectId);
            when(player.getName()).thenReturn(name);
            return PartyTestObjects.shownInAParty(player);
        }

        @BeforeEach
        void allowTwo() {
            final DimensionalRiftManager manager = DimensionalRiftManager.getInstance();
            doAnswer(call -> sentOut.add(call.getArgument(0))).when(manager).teleportToWaitingRoom(any());
        }

        private void leavesTheGame(Player gone, Player... members) {
            WorldLoopExtension.runInPass(() -> {
                final Party together = new Party(members[0], PartyDistributionType.FINDERS_KEEPERS);
                for (int i = 1; i < members.length; i++) {
                    together.addPartyMember(members[i]);
                }
                entered = new DimensionalRift(together, TYPE, ROOM);
                together.removePartyMember(gone, PartyMessageType.DISCONNECTED);
            });
        }

        @Test
        void theOther_shouldComeOut_whenTheLeaderOfTwoLeavesTheGame() {
            leavesTheGame(leader, leader, second);

            assertThat(sentOut).contains(second).doesNotHaveDuplicates();
            assertThat(WorldLoopExtension.callInPass(room::isPartyInside)).isFalse();
        }

        @Test
        void theLeader_shouldComeOut_whenTheOtherOfTwoLeavesTheGame() {
            leavesTheGame(second, leader, second);

            assertThat(sentOut).contains(leader).doesNotHaveDuplicates();
            assertThat(WorldLoopExtension.callInPass(room::isPartyInside)).isFalse();
        }

        @Test
        void two_shouldStayInside_whenTheThirdLeavesTheGame() {
            leavesTheGame(third, leader, second, third);

            assertThat(sentOut).isEmpty();
            assertThat(WorldLoopExtension.callInPass(room::isPartyInside)).isTrue();
        }
    }

    private DimensionalRift enter() {
        entered = WorldLoopExtension.callInPass(() -> new DimensionalRift(party, TYPE, ROOM));
        return entered;
    }
}
