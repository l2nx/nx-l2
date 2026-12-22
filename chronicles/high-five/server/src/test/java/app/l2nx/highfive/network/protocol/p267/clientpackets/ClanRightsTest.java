/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

/**
 * An ordinary member asks for what only an officer or a leader may do. Each case checks that the right was asked for, so a
 * packet refused for another reason does not pass, and that nothing changed.
 */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanRightsTest {
    private static final int CLAN = 268_439_070;
    private static final int ENEMY = 268_439_071;
    private static final int TARGET = 268_439_072;

    private final Player member = mock(Player.class);
    private final Player target = mock(Player.class);
    private final Clan clan = mock(Clan.class);
    private final Clan enemy = mock(Clan.class);
    private final ClanTable clans = mock(ClanTable.class);
    private final Party party = mock(Party.class);
    private final Party targetParty = mock(Party.class);
    private final CommandChannel channel = mock(CommandChannel.class);

    /** Everything but the right is there: a grown clan at war, an alliance, a party in a command channel. */
    @BeforeEach
    void memberOfAGrownClan() {
        when(member.getClan()).thenReturn(clan);
        when(member.getClanId()).thenReturn(CLAN);
        when(member.getAllyId()).thenReturn(CLAN);
        when(member.getName()).thenReturn("Alice");
        when(clan.getId()).thenReturn(CLAN);
        when(clan.getAllyId()).thenReturn(CLAN);
        when(clan.getLevel()).thenReturn(11);
        when(clan.getMembersCount()).thenReturn(100);
        when(clan.isAtWarWith(ENEMY)).thenReturn(true);
        when(clan.checkClanJoinCondition(any(), any(), anyInt())).thenCallRealMethod();
        when(clan.checkAllyJoinCondition(any(), any())).thenCallRealMethod();
        when(enemy.getId()).thenReturn(ENEMY);
        when(clans.getClan(CLAN)).thenReturn(clan);
        when(clans.getClanByName(anyString())).thenReturn(enemy);

        when(member.isInParty()).thenReturn(true);
        when(member.getParty()).thenReturn(party);
        when(party.isInCommandChannel()).thenReturn(true);
        when(party.getCommandChannel()).thenReturn(channel);
        when(target.isInParty()).thenReturn(true);
        when(target.getParty()).thenReturn(targetParty);
    }

    static Stream<Arguments> packetsOfARight() {
        return Stream.of(
                Arguments.of(ClanAccess.ASSIGN_TITLE, named(new RequestGiveNickName()), List.of("Bob", "Title")),
                Arguments.of(ClanAccess.REMOVE_MEMBER, named(new RequestOustPledgeMember()), List.of("Bob")),
                Arguments.of(
                        ClanAccess.MODIFY_RANKS,
                        named(new RequestPledgeReorganizeMember()),
                        List.of(1, "Bob", 0, "Carol")),
                Arguments.of(ClanAccess.MODIFY_RANKS, named(new RequestPledgeSetMemberPowerGrade()), List.of("Bob", 1)),
                Arguments.of(
                        ClanAccess.DISMISS_MENTEE,
                        named(new RequestPledgeSetAcademyMaster()),
                        List.of(1, "Bob", "Carol")),
                Arguments.of(ClanAccess.CHANGE_CREST, named(new RequestSetPledgeCrest()), List.of(0)),
                Arguments.of(ClanAccess.CHANGE_CREST, named(new RequestExSetPledgeCrestLarge()), List.of(0)),
                Arguments.of(ClanAccess.WAR_DECLARATION, named(new RequestStartPledgeWar()), List.of("Wolves")),
                Arguments.of(ClanAccess.WAR_DECLARATION, named(new RequestStopPledgeWar()), List.of("Wolves")),
                Arguments.of(ClanAccess.WAR_DECLARATION, named(new RequestSurrenderPledgeWar()), List.of("Wolves")),
                Arguments.of(ClanAccess.INVITE_MEMBER, named(new RequestJoinPledge()), List.of(TARGET, 0)));
    }

    @ParameterizedTest(name = "{0}: {1}")
    @MethodSource("packetsOfARight")
    void run_shouldChangeNothing_whenTheMemberLacksTheRight(
            ClanAccess right, ClientPacket packet, List<Object> fields) {
        run(packet, fields);

        verify(member).hasAccess(right);
        assertThat(changes()).isEmpty();
    }

    static Stream<Arguments> packetsOfTheClanLeader() {
        return Stream.of(
                Arguments.of(named(new AllyDismiss()), List.of("Wolves")),
                Arguments.of(named(new AllyLeave()), List.of()),
                Arguments.of(named(new RequestDismissAlly()), List.of()),
                Arguments.of(named(new RequestJoinAlly()), List.of(TARGET)),
                Arguments.of(named(new RequestSetAllyCrest()), List.of(0)),
                Arguments.of(named(new RequestPledgePower()), List.of(1, 2, 7)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("packetsOfTheClanLeader")
    void run_shouldChangeNothing_whenTheMemberDoesNotLeadTheClan(ClientPacket packet, List<Object> fields) {
        run(packet, fields);

        verify(member).isClanLeader();
        assertThat(changes()).isEmpty();
    }

    static Stream<Arguments> packetsOfThePartyLeader() {
        return Stream.of(
                Arguments.of(named(new RequestOustPartyMember()), List.of("Bob")),
                Arguments.of(named(new RequestChangePartyLeader()), List.of("Bob")),
                Arguments.of(named(new RequestPartyLootModification()), List.of(1)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("packetsOfThePartyLeader")
    void run_shouldChangeNothing_whenTheMemberDoesNotLeadTheParty(ClientPacket packet, List<Object> fields) {
        run(packet, fields);

        verify(party).isLeader(member);
        assertThat(changes()).isEmpty();
    }

    static Stream<Arguments> packetsOfTheChannelLeader() {
        return Stream.of(
                Arguments.of(named(new RequestExAskJoinMPCC()), List.of("Bob")),
                Arguments.of(named(new RequestExOustFromMPCC()), List.of("Bob")));
    }

    /** The member leads a party of the channel, which is not enough. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("packetsOfTheChannelLeader")
    void run_shouldChangeNothing_whenAnotherPartyLeadsTheChannel(ClientPacket packet, List<Object> fields) {
        when(party.getLeader()).thenReturn(member);
        when(channel.getLeader()).thenReturn(mock(Player.class));
        when(targetParty.isInCommandChannel()).thenReturn(packet instanceof RequestExOustFromMPCC);
        when(targetParty.getCommandChannel()).thenReturn(channel);

        run(packet, fields);

        verify(channel, atLeastOnce()).getLeader();
        assertThat(changes()).isEmpty();
    }

    private static Named<ClientPacket> named(ClientPacket packet) {
        return Named.of(packet.getClass().getSimpleName(), packet);
    }

    private void run(ClientPacket packet, List<Object> fields) {
        final GameClient client = mock(GameClient.class);
        when(client.getPlayer()).thenReturn(member);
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
        return Stream.of(clan, enemy, clans, party, targetParty, channel, target)
                .flatMap(mock -> mockingDetails(mock).getInvocations().stream())
                .map(call -> call.getMethod().getName())
                .filter(name -> !name.matches("(get|is|has|check|contains)[A-Z].*"))
                .toList();
    }
}
