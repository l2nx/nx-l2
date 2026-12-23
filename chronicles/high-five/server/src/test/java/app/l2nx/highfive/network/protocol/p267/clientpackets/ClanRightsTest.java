/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.request.RequestingPlayers;
import app.l2nx.highfive.util.FloodProtectors;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Stream;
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
import org.mockito.MockedStatic;

/**
 * The packets of a right over a clan or a command channel, each sent twice: without the right it changes nothing, and with
 * the right, which is the only difference, it does.
 */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanRightsTest {
    private static final int CLAN = 268_439_070;
    private static final int TARGET = 268_439_072;

    private final Player member = WorldTestObjects.player(268_439_073);
    private final Player target = WorldTestObjects.player(TARGET);
    private final Clan clan = mock(Clan.class);
    private final ClanMember clanMember = mock(ClanMember.class);
    private final ClanTable clans = mock(ClanTable.class);
    private final Party party = mock(Party.class);
    private final Party targetParty = mock(Party.class);
    private final CommandChannel channel = mock(CommandChannel.class);
    private final FloodProtectors floodProtectors = mock(FloodProtectors.class);

    /** Everything but the right is there. */
    @BeforeEach
    void memberOfAGrownClan() {
        when(floodProtectors.admits(any())).thenReturn(true);
        when(member.getClan()).thenReturn(clan);
        when(member.getClanId()).thenReturn(CLAN);
        when(member.getName()).thenReturn("Alice");
        RequestingPlayers.asksWithoutALimit(member);
        when(target.getName()).thenReturn("Bob");
        when(target.getLevel()).thenReturn(85);
        when(target.isVisibleFor(member)).thenReturn(true);
        when(target.getClient()).thenReturn(mock(GameClient.class));

        when(clan.getId()).thenReturn(CLAN);
        when(clan.getLevel()).thenReturn(11);
        when(clan.getClanMember(anyString())).thenReturn(clanMember);
        when(clanMember.getName()).thenReturn("Bob");
        when(clanMember.getPlayer()).thenReturn(target);
        when(clans.getClan(CLAN)).thenReturn(clan);

        when(member.isInParty()).thenReturn(true);
        when(member.getParty()).thenReturn(party);
        when(party.getDistributionType()).thenReturn(PartyDistributionType.FINDERS_KEEPERS);
        when(party.getPlayerByName("Bob")).thenReturn(target);
        when(party.containsPlayer(target)).thenReturn(true);
    }

    @Test
    void run_shouldGiveATitle_onlyWithTheRight() {
        runWithoutAndWith(
                () -> when(member.hasAccess(ClanAccess.ASSIGN_TITLE)).thenReturn(true),
                new RequestGiveNickName(),
                List.of("Bob", "Title"));
    }

    static Stream<Arguments> packetsOfTheChannelLeader() {
        return Stream.of(
                Arguments.of(named(new RequestExAskJoinMPCC()), List.of("Bob")),
                Arguments.of(named(new RequestExOustFromMPCC()), List.of("Bob")));
    }

    /** The member leads a party of the channel, which is not enough. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("packetsOfTheChannelLeader")
    void run_shouldChangeTheChannel_onlyForItsLeader(ClientPacket packet, List<Object> fields) {
        when(member.isClanLeader()).thenReturn(true);
        when(party.getLeader()).thenReturn(member);
        when(party.isInCommandChannel()).thenReturn(true);
        when(party.getCommandChannel()).thenReturn(channel);
        when(channel.getLeader()).thenReturn(mock(Player.class));
        when(target.isInParty()).thenReturn(true);
        when(target.getParty()).thenReturn(targetParty);
        when(targetParty.getLeader()).thenReturn(target);
        when(targetParty.isInCommandChannel()).thenReturn(packet instanceof RequestExOustFromMPCC);
        when(targetParty.getCommandChannel()).thenReturn(channel);

        runWithoutAndWith(() -> when(channel.getLeader()).thenReturn(member), packet, fields);
    }

    private void runWithoutAndWith(Runnable right, ClientPacket packet, List<Object> fields) {
        run(packet, fields);
        assertThat(changes()).as("without the right").isEmpty();

        right.run();
        run(packet, fields);
        assertThat(changes()).as("with the right").isNotEmpty();
    }

    private static Named<ClientPacket> named(ClientPacket packet) {
        return Named.of(packet.getClass().getSimpleName(), packet);
    }

    private void run(ClientPacket packet, List<Object> fields) {
        final GameClient client = mock(GameClient.class);
        when(client.getPlayer()).thenReturn(member);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        final ByteBuf frame = Unpooled.buffer();
        for (Object field : fields) {
            if (field instanceof Integer number) {
                frame.writeIntLE(number);
            } else {
                frame.writeCharSequence((String) field, StandardCharsets.UTF_16LE);
                frame.writeShortLE(0);
            }
        }

        try (MockedStatic<ClanTable> table = mockStatic(ClanTable.class);
                MockedStatic<World> world = mockStatic(World.class)) {
            table.when(ClanTable::getInstance).thenReturn(clans);
            world.when(() -> World.getPlayer(TARGET)).thenReturn(target);
            world.when(() -> World.getPlayer("Bob")).thenReturn(target);
            packet.decode(client, frame);
            WorldLoopExtension.runInPass(packet::run);
        } finally {
            frame.release();
        }
    }

    private List<String> changes() {
        return Stream.of(clan, clanMember, clans, party, targetParty, channel, target)
                .flatMap(mock -> mockingDetails(mock).getInvocations().stream())
                .map(call -> call.getMethod().getName())
                .filter(name -> !name.matches("(get|is|has|check|contains)[A-Z].*"))
                .toList();
    }
}
