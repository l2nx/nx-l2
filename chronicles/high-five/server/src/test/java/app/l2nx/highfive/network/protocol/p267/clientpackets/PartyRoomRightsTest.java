/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.BlockList;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.matching.PartyMatchRoom;
import app.l2nx.highfive.entity.groups.matching.PartyMatchRoomList;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.PartyMatchingRooms;
import app.l2nx.highfive.request.RequestingPlayers;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PartyRoomRightsTest {
    private static final int ROOM = 268_439;
    private static final int THIRD = 268_439_092;

    private final Player owner = player(268_439_090, "Alice");
    private final Player member = player(268_439_091, "Bob");
    private final Player third = player(THIRD, "Carol");
    private final Player outsider = player(268_439_093, "Dave");

    @BeforeEach
    void openARoom() {
        WorldLoopExtension.runInPass(() -> {
            final PartyMatchRoom room = new PartyMatchRoom(ROOM, "Hunters", 0, 1, 85, 9, owner);
            room.addMember(member);
            room.addMember(third);
            PartyMatchRoomList.getInstance().addPartyMatchRoom(ROOM, room);
            List.of(owner, member, third).forEach(player -> PartyMatchingRooms.enter(player, ROOM));
        });
    }

    @AfterEach
    void closeTheRoom() {
        WorldLoopExtension.runInPass(() -> PartyMatchRoomList.getInstance().deleteRoom(ROOM));
    }

    static Stream<Arguments> packetsOfTheOwner() {
        return Stream.of(
                Arguments.of(named(new RequestPartyMatchList()), List.of(ROOM, 5, 1, 40, 0, "Newcomers")),
                Arguments.of(named(new RequestDismissPartyRoom()), List.of(ROOM, 0)),
                Arguments.of(named(new RequestOustFromPartyRoom()), List.of(THIRD)),
                Arguments.of(named(new RequestAskJoinPartyRoom()), List.of("Dave")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("packetsOfTheOwner")
    void run_shouldChangeTheRoom_onlyForItsOwner(ClientPacket packet, List<Object> fields) {
        final String before = room();

        run(member, packet, fields);
        assertThat(room()).as("sent by a member").isEqualTo(before);

        run(owner, packet, fields);
        assertThat(room()).as("sent by the owner").isNotEqualTo(before);
    }

    @Test
    void run_shouldTellNobody_whenAPlayerLeavesARoomItIsNotIn() {
        final String before = room();

        run(outsider, new RequestWithdrawPartyRoom(), List.of(ROOM, 0));

        assertThat(room()).isEqualTo(before);
    }

    @Test
    void run_shouldTakeAPlayerIntoTheRoomOnce() {
        when(outsider.getLevel()).thenReturn(40);

        run(outsider, new RequestPartyMatchDetail(), List.of(ROOM, 0, 0, 0));
        run(outsider, new RequestPartyMatchDetail(), List.of(ROOM, 0, 0, 0));

        assertThat(room()).startsWith("Hunters, 4 members");
    }

    @ParameterizedTest(name = "leads the party: {0}")
    @ValueSource(booleans = {true, false})
    void run_shouldOpenARoomForTheParty_onlyForItsLeader(boolean leads) {
        final Party party = mock(Party.class);
        when(party.isLeader(outsider)).thenReturn(leads);
        when(outsider.isInParty()).thenReturn(true);
        when(outsider.getParty()).thenReturn(party);

        run(outsider, new RequestPartyMatchList(), List.of(0, 9, 1, 85, 0, "Ours"));

        final boolean opened = WorldLoopExtension.callInPass(() -> {
            final PartyMatchRoom room = PartyMatchingRooms.liveRoomOf(outsider);
            if (room != null) {
                PartyMatchRoomList.getInstance().deleteRoom(room.getId());
            }
            return room != null;
        });
        assertThat(opened).isEqualTo(leads);
    }

    @Test
    void run_shouldNotLetTheOwnerRaiseTheLimitOverWhatTheClientOffers() {
        run(owner, new RequestPartyMatchList(), List.of(ROOM, 10_000, 1, 85, 0, "Hunters"));

        final int actual = WorldLoopExtension.callInPass(
                () -> PartyMatchRoomList.getInstance().getRoom(ROOM).getMaxMembers());
        assertThat(actual).isEqualTo(12);
    }

    /** The room and how many packets went to the others. */
    private String room() {
        return WorldLoopExtension.callInPass(() -> {
            final PartyMatchRoom room = PartyMatchRoomList.getInstance().getRoom(ROOM);
            final long told = Stream.of(owner, third, outsider)
                    .flatMap(player -> mockingDetails(player).getInvocations().stream())
                    .filter(call -> call.getMethod().getName().equals("sendPacket"))
                    .count();
            return room == null
                    ? "no room"
                    : room.getTitle() + ", " + room.getMembers() + " members, " + told + " packets";
        });
    }

    private void run(Player sender, ClientPacket packet, List<Object> fields) {
        final GameClient client = mock(GameClient.class);
        when(client.getPlayer()).thenReturn(sender);
        final ByteBuf frame = Unpooled.buffer();
        for (Object field : fields) {
            if (field instanceof Integer number) {
                frame.writeIntLE(number);
            } else {
                frame.writeCharSequence((String) field, StandardCharsets.UTF_16LE);
                frame.writeShortLE(0);
            }
        }

        try (MockedStatic<World> world = mockStatic(World.class)) {
            world.when(() -> World.getPlayer(THIRD)).thenReturn(third);
            world.when(() -> World.getPlayer("Dave")).thenReturn(outsider);
            packet.decode(client, frame);
            WorldLoopExtension.runInPass(packet::run);
        } finally {
            frame.release();
        }
    }

    private static Player player(int objectId, String name) {
        final Player player = WorldTestObjects.player(objectId);
        when(player.getBlockList()).thenReturn(new BlockList(player));
        when(player.getName()).thenReturn(name);
        RequestingPlayers.asksWithoutALimit(player);
        return player;
    }

    private static Named<ClientPacket> named(ClientPacket packet) {
        return Named.of(packet.getClass().getSimpleName(), packet);
    }
}
