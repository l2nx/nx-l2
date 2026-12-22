/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.holders.player.BlockList;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.Clan.SubPledge;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.clan.ClanPrivileges;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.groups.PartyDistributionType;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.holders.RequestPartner;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AskJoinPledge;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

/**
 * The packets of a right over a clan, an alliance, a party or a command channel, each sent twice: without the right it
 * changes nothing, and with the right, which is the only difference, it does. Left out are the answers to an invitation,
 * leaving a clan, and clan skills, which {@link RequestAcquireSkillTest} covers.
 */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("PlayerConfig")
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanRightsTest {
    private static final int CLAN = 268_439_070;
    private static final int ENEMY = 268_439_071;
    private static final int TARGET = 268_439_072;

    private final Player member = WorldTestObjects.player(268_439_073);
    private final Player target = WorldTestObjects.player(TARGET);
    private final Clan clan = mock(Clan.class);
    private final Clan enemy = mock(Clan.class);
    private final ClanMember clanMember = mock(ClanMember.class);
    private final ClanTable clans = mock(ClanTable.class);
    private final Party party = mock(Party.class);
    private final Party targetParty = mock(Party.class);
    private final CommandChannel channel = mock(CommandChannel.class);
    private final FloodProtectors floodProtectors = mock(FloodProtectors.class);
    private final int maxClansInAlly = PlayerConfig.ALT_MAX_NUM_OF_CLANS_IN_ALLY;

    /** Everything but the right is there. */
    @BeforeEach
    void memberOfAGrownClan() {
        PlayerConfig.ALT_MAX_NUM_OF_CLANS_IN_ALLY = 3;
        when(floodProtectors.admits(any())).thenReturn(true);
        when(member.getClan()).thenReturn(clan);
        when(member.getClanId()).thenReturn(CLAN);
        when(member.getAllyId()).thenReturn(CLAN);
        when(member.getName()).thenReturn("Alice");
        final RequestPartner requests = mock(RequestPartner.class);
        when(requests.setRequest(any(), any())).thenReturn(true);
        when(member.getRequest()).thenReturn(requests);
        when(target.getName()).thenReturn("Bob");
        when(target.getLevel()).thenReturn(85);
        when(target.getClan()).thenReturn(enemy);
        when(target.isClanLeader()).thenReturn(true);
        when(target.isVisibleFor(member)).thenReturn(true);
        when(target.getClient()).thenReturn(mock(GameClient.class));
        when(target.getBlockList()).thenReturn(new BlockList(target));

        when(clan.getId()).thenReturn(CLAN);
        when(clan.getAllyId()).thenReturn(CLAN);
        when(clan.getAllyName()).thenReturn("Union");
        when(clan.getLevel()).thenReturn(11);
        when(clan.getMembersCount()).thenReturn(100);
        when(clan.getMaxNrOfMembers(anyInt())).thenReturn(40);
        when(clan.getLeaderId()).thenReturn(1);
        when(clan.getCrestId()).thenReturn(1);
        when(clan.getCrestLargeId()).thenReturn(1);
        when(clan.getAllyCrestId()).thenReturn(1);
        when(clan.getClanMember(anyString())).thenReturn(clanMember);
        when(clan.getRankPrivs(anyInt())).thenReturn(ClanPrivileges.NONE);
        when(clan.checkClanJoinCondition(any(), any(), anyInt())).thenCallRealMethod();
        when(clan.checkAllyJoinCondition(any(), any())).thenCallRealMethod();
        when(clanMember.getName()).thenReturn("Bob");
        when(clanMember.getPrivileges()).thenReturn(ClanPrivileges.NONE);
        when(clanMember.getPlayer()).thenReturn(target);
        when(enemy.getId()).thenReturn(ENEMY);
        when(enemy.getLevel()).thenReturn(11);
        when(enemy.getMembersCount()).thenReturn(100);
        when(clans.getClan(CLAN)).thenReturn(clan);
        when(clans.getClanByName(anyString())).thenReturn(enemy);

        when(member.isInParty()).thenReturn(true);
        when(member.getParty()).thenReturn(party);
        when(party.getDistributionType()).thenReturn(PartyDistributionType.FINDERS_KEEPERS);
        when(party.getPlayerByName("Bob")).thenReturn(target);
        when(party.containsPlayer(target)).thenReturn(true);
    }

    @AfterEach
    void restore() {
        PlayerConfig.ALT_MAX_NUM_OF_CLANS_IN_ALLY = maxClansInAlly;
    }

    static Stream<Arguments> packetsOfARight() {
        return Stream.of(
                Arguments.of(ClanAccess.ASSIGN_TITLE, named(new RequestGiveNickName()), List.of("Bob", "Title")),
                Arguments.of(ClanAccess.REMOVE_MEMBER, named(new RequestOustPledgeMember()), List.of("Bob")),
                Arguments.of(
                        ClanAccess.MODIFY_RANKS,
                        named(new RequestPledgeReorganizeMember()),
                        List.of(1, "Bob", 100, "Carol")),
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
    void run_shouldChangeTheClan_onlyWithTheRight(ClanAccess right, ClientPacket packet, List<Object> fields) {
        final ClanMember carol = mock(ClanMember.class);
        when(carol.getPledgeType()).thenReturn(100);
        when(clan.getClanMember("Carol")).thenReturn(carol);
        when(clan.isAtWarWith(ENEMY)).thenReturn(!(packet instanceof RequestStartPledgeWar));

        runWithoutAndWith(() -> when(member.hasAccess(right)).thenReturn(true), packet, fields);
    }

    /** The database takes neither, and a character or a clan it does not take is no longer saved. */
    @ParameterizedTest(name = "grade {0}")
    @ValueSource(ints = {Integer.MIN_VALUE, -1, 0, 10, 100})
    void run_shouldKeepTheGrade_whenTheClanHasNoSuchOne(int grade) {
        when(member.hasAccess(ClanAccess.MODIFY_RANKS)).thenReturn(true);

        run(new RequestPledgeSetMemberPowerGrade(), List.of("Bob", grade));

        assertThat(changes()).isEmpty();
    }

    /** The member manages ranks and may enter the warehouse; to declare war they have no right. */
    @ParameterizedTest(name = "rank with {0}, member with {1}: changes {2}")
    @CsvSource({
        "ACCESS_WAREHOUSE, ACCESS_WAREHOUSE, true",
        "WAR_DECLARATION, ACCESS_WAREHOUSE, false",
        "ACCESS_WAREHOUSE, WAR_DECLARATION, false"
    })
    void run_shouldChangeARank_onlyWithinTheOwnRights(ClanAccess ofTheRank, ClanAccess ofBob, boolean changes) {
        final ClanMember alice = mock(ClanMember.class);
        when(alice.getPrivileges())
                .thenReturn(
                        new ClanPrivileges(ClanAccess.MODIFY_RANKS.getMask() | ClanAccess.ACCESS_WAREHOUSE.getMask()));
        when(clan.getClanMember(anyInt())).thenReturn(alice);
        when(member.hasAccess(ClanAccess.MODIFY_RANKS)).thenReturn(true);
        when(clan.getRankPrivs(3)).thenReturn(new ClanPrivileges(ofTheRank.getMask()));
        when(clanMember.getPrivileges()).thenReturn(new ClanPrivileges(ofBob.getMask()));

        run(new RequestPledgeSetMemberPowerGrade(), List.of("Bob", 3));

        verify(clanMember, times(changes ? 1 : 0)).setPowerGrade(3);
        verify(member, times(changes ? 0 : 1)).sendPacket(SystemMessageId.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
    }

    @Test
    void run_shouldKeepTheOwnRank_whenTheNewOneHasARightTheMemberLacks() {
        final ClanMember alice = mock(ClanMember.class);
        final ClanPrivileges own = new ClanPrivileges(ClanAccess.MODIFY_RANKS.getMask());
        when(alice.getPrivileges()).thenReturn(own);
        when(clan.getClanMember(anyInt())).thenReturn(alice);
        when(clan.getClanMember("Alice")).thenReturn(alice);
        when(member.hasAccess(ClanAccess.MODIFY_RANKS)).thenReturn(true);
        when(alice.getObjectId()).thenReturn(TARGET);
        when(clan.getRankPrivs(1)).thenReturn(ClanPrivileges.ALL);

        run(new RequestPledgeSetMemberPowerGrade(), List.of("Alice", 1));

        verify(alice, never()).setPowerGrade(anyInt());
    }

    @Test
    void run_shouldDeclareNoWar_onTheOwnClan() {
        when(member.hasAccess(ClanAccess.WAR_DECLARATION)).thenReturn(true);
        when(clan.getAllyId()).thenReturn(0);
        when(clans.getClanByName(anyString())).thenReturn(clan);

        run(new RequestStartPledgeWar(), List.of("Wolves"));

        assertThat(changes()).isEmpty();
    }

    /** Carol is where Bob goes, and takes his place. */
    @ParameterizedTest(name = "Bob from {0} to {1}, Carol in {2}: changes {3}")
    @CsvSource({"0, 100, 100, true", "0, 100, 0, false", "0, -1, -1, false", "-1, 0, 0, false"})
    void run_shouldReorganize_onlyByAnExchangeOutsideTheAcademy(int from, int to, int carolIn, boolean changes) {
        final ClanMember carol = mock(ClanMember.class);
        when(member.hasAccess(ClanAccess.MODIFY_RANKS)).thenReturn(true);
        when(clanMember.getPledgeType()).thenReturn(from);
        when(carol.getPledgeType()).thenReturn(carolIn);
        when(clan.getClanMember("Carol")).thenReturn(carol);

        run(new RequestPledgeReorganizeMember(), List.of(1, "Bob", to, "Carol"));

        verify(clanMember, times(changes ? 1 : 0)).setPledgeType(to);
        verify(carol, times(changes ? 1 : 0)).setPledgeType(from);
    }

    @ParameterizedTest(name = "unit {0}, founded: {1}")
    @CsvSource({"100, true", "100, false"})
    void run_shouldInvite_onlyIntoAUnitTheClanHas(int unit, boolean founded) {
        when(member.hasAccess(ClanAccess.INVITE_MEMBER)).thenReturn(true);
        when(target.getPlayerClass()).thenReturn(PlayerClass.FIGHTER);
        when(clan.getSubPledge(unit)).thenReturn(founded ? mock(SubPledge.class) : null);

        run(new RequestJoinPledge(), List.of(TARGET, unit));

        verify(target, times(founded ? 1 : 0)).sendPacket(any(AskJoinPledge.class));
    }

    @Test
    void run_shouldKeepTheLeader_whenAnOfficerDismissesThem() {
        when(member.hasAccess(ClanAccess.REMOVE_MEMBER)).thenReturn(true);
        when(clanMember.getObjectId()).thenReturn(TARGET);
        when(clan.getLeaderId()).thenReturn(TARGET);

        run(new RequestOustPledgeMember(), List.of("Bob"));

        assertThat(changes()).isEmpty();
    }

    static Stream<Arguments> packetsThatResendTheMemberList() {
        return packetsOfARight()
                .filter(row -> Set.of(ClanAccess.MODIFY_RANKS, ClanAccess.WAR_DECLARATION)
                        .contains((ClanAccess) row.get()[0]));
    }

    @ParameterizedTest(name = "{0}: {1}")
    @MethodSource("packetsThatResendTheMemberList")
    void run_shouldChangeNothing_whenSentTooFast(ClanAccess right, ClientPacket packet, List<Object> fields) {
        when(floodProtectors.admits(PacketLimit.CLAN_ACTION)).thenReturn(false);
        when(clan.isAtWarWith(ENEMY)).thenReturn(!(packet instanceof RequestStartPledgeWar));
        when(member.hasAccess(right)).thenReturn(true);

        run(packet, fields);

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
    void run_shouldChangeTheClan_onlyForItsLeader(ClientPacket packet, List<Object> fields) {
        when(enemy.getAllyId()).thenReturn(CLAN);
        // The clan that leads an alliance cannot leave it.
        when(clan.getAllyId()).thenReturn(packet instanceof AllyLeave ? ENEMY : CLAN);

        runWithoutAndWith(() -> when(member.isClanLeader()).thenReturn(true), packet, fields);
    }

    static Stream<Arguments> packetsOfThePartyLeader() {
        return Stream.of(
                Arguments.of(named(new RequestJoinParty()), List.of("Bob", 1)),
                Arguments.of(named(new RequestOustPartyMember()), List.of("Bob")),
                Arguments.of(named(new RequestChangePartyLeader()), List.of("Bob")),
                Arguments.of(named(new RequestPartyLootModification()), List.of(1)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("packetsOfThePartyLeader")
    void run_shouldChangeTheParty_onlyForItsLeader(ClientPacket packet, List<Object> fields) {
        runWithoutAndWith(() -> when(party.isLeader(member)).thenReturn(true), packet, fields);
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
        return Stream.of(clan, enemy, clanMember, clans, party, targetParty, channel, target)
                .flatMap(mock -> mockingDetails(mock).getInvocations().stream())
                .map(call -> call.getMethod().getName())
                .filter(name -> !name.matches("(get|is|has|check|contains)[A-Z].*"))
                .toList();
    }
}
