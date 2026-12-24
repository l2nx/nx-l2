/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.clan.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.session.command.Command;
import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.highfive.clan.ClanMemberPairs;
import app.l2nx.highfive.clan.ClanRanks;
import app.l2nx.highfive.clan.ClanSubunit;
import app.l2nx.highfive.clan.ClanSubunits;
import app.l2nx.highfive.clan.view.ClanMemberChanged;
import app.l2nx.highfive.clan.view.ClanMemberShown;
import app.l2nx.highfive.clan.view.MemberRankShown;
import app.l2nx.highfive.clan.view.RankPrivilegesShown;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.clan.ClanPrivileges;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.request.RequestingPlayers;
import app.l2nx.highfive.util.FloodProtectors;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanRankCommandsTest {
    private static final int LEADER = 1;
    private static final int ACADEMY = Clan.SUBUNIT_ACADEMY;

    private final RequestingPlayers players = new RequestingPlayers();
    private final Player ann = players.enter("Ann");
    private final Player bob = players.enter("Bob");
    private final Player carol = players.enter("Carol");
    private final Clan clan = mock(Clan.class);
    private final ClanRanks ranks = new ClanRanks();
    private final ClanSubunits subunits = new ClanSubunits();
    private final ClanMember annsMembership = member(ann);
    private final ClanMember bobsMembership = member(bob);
    private final ClanMember carolsMembership = member(carol);

    private final ClanMemberPairs pairs = mock(ClanMemberPairs.class);
    /** Changes something before the two can be stored. */
    private Runnable meanwhile = () -> {};

    @BeforeEach
    void annIsInAClan() {
        doAnswer(call -> {
                    meanwhile.run();
                    call.<BooleanSupplier>getArgument(2).getAsBoolean();
                    return null;
                })
                .when(pairs)
                .change(any(), any(), any());
        when(ann.getClan()).thenReturn(clan);
        when(clan.getId()).thenReturn(5);
        when(clan.getName()).thenReturn("Wolves");
        when(clan.getLeaderId()).thenReturn(LEADER);
        when(clan.getRanks()).thenReturn(ranks);
        when(clan.getSubunits()).thenReturn(subunits);
        for (ClanMember member : new ClanMember[] {annsMembership, bobsMembership, carolsMembership}) {
            final String name = member.getName();
            final int handle = member.getObjectId();
            when(clan.getClanMember(name)).thenReturn(member);
            when(clan.getClanMember(handle)).thenReturn(member);
            when(member.getClan()).thenReturn(clan);
            when(member.getPrivileges()).thenReturn(ClanPrivileges.NONE);
        }
    }

    private static ClanMember member(Player player) {
        final int handle = player.getObjectId();
        final String name = player.getName();
        final ClanMember member = mock(ClanMember.class);
        when(member.getObjectId()).thenReturn(handle);
        when(member.getName()).thenReturn(name);
        when(member.getPlayer()).thenReturn(player);
        return member;
    }

    private void haveRights(int rank, ClanPrivileges rights) {
        WorldLoopExtension.runInPass(() -> ranks.setRights(rank, rights.mask()));
    }

    private int rightsOf(int rank) {
        return WorldLoopExtension.callInPass(() -> ranks.getRights(rank).mask());
    }

    @AfterEach
    void leaveTheWorld() {
        players.close();
    }

    private <C extends Command> void ann(ContextCommandHandler<Player, C> handler, C command) {
        WorldLoopExtension.runInPass(() -> handler.handle(ann, command));
    }

    private void annMay(ClanAccess... rights) {
        int mask = 0;
        for (ClanAccess right : rights) {
            when(ann.hasAccess(right)).thenReturn(true);
            mask |= right.getMask();
        }
        when(annsMembership.getPrivileges()).thenReturn(new ClanPrivileges(mask));
    }

    private static ClanPrivileges only(ClanAccess right) {
        return new ClanPrivileges(right.getMask());
    }

    /** Ann manages ranks and may enter the warehouse; to declare war she has no right. */
    @ParameterizedTest(name = "rank with {0}, Bob with {1}: changes {2}")
    @CsvSource({
        "ACCESS_WAREHOUSE, ACCESS_WAREHOUSE, true",
        "WAR_DECLARATION, ACCESS_WAREHOUSE, false",
        "ACCESS_WAREHOUSE, WAR_DECLARATION, false"
    })
    void setMemberRank_shouldStayWithinTheOwnRights(ClanAccess ofTheRank, ClanAccess ofBob, boolean changes) {
        annMay(ClanAccess.MODIFY_RANKS, ClanAccess.ACCESS_WAREHOUSE);
        final ClanPrivileges rank = only(ofTheRank);
        final ClanPrivileges own = only(ofBob);
        haveRights(3, rank);
        when(bobsMembership.getPrivileges()).thenReturn(own);

        ann(new SetMemberRankHandler(), new SetMemberRank("Bob", 3));

        verify(bobsMembership, times(changes ? 1 : 0)).setPowerGrade(3);
        verify(ann, times(changes ? 0 : 1)).tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
        verify(ann, times(changes ? 1 : 0)).tell(any(MemberRankShown.class));
    }

    @Test
    void setMemberRank_shouldKeepTheOwnRank_whenTheNewOneHasARightTheMemberLacks() {
        annMay(ClanAccess.MODIFY_RANKS);
        haveRights(1, ClanPrivileges.ALL);

        ann(new SetMemberRankHandler(), new SetMemberRank("Ann", 1));

        verify(annsMembership, never()).setPowerGrade(anyInt());
    }

    // The database takes none of them, and a character it does not take is no longer saved.
    @ParameterizedTest
    @ValueSource(ints = {Integer.MIN_VALUE, -1, 0, 10, 100})
    void setMemberRank_shouldKeepTheRank_whenThereIsNoSuchOne(int rank) {
        annMay(ClanAccess.MODIFY_RANKS);

        ann(new SetMemberRankHandler(), new SetMemberRank("Bob", rank));

        verify(bobsMembership, never()).setPowerGrade(anyInt());
    }

    @Test
    void setMemberRank_shouldKeepTheRank_ofTheLeaderAndOfTheAcademy() {
        annMay(ClanAccess.MODIFY_RANKS);
        when(bobsMembership.getObjectId()).thenReturn(LEADER);
        when(carolsMembership.getPledgeType()).thenReturn(ACADEMY);

        ann(new SetMemberRankHandler(), new SetMemberRank("Bob", 3));
        ann(new SetMemberRankHandler(), new SetMemberRank("Carol", 3));

        verify(bobsMembership, never()).setPowerGrade(anyInt());
        verify(carolsMembership, never()).setPowerGrade(anyInt());
        verify(ann).tell(ServerText.CANNOT_CHANGE_ACADEMY_GRADE);
    }

    @ParameterizedTest(name = "leader: {0}")
    @ValueSource(booleans = {false, true})
    void manageRank_shouldSetTheRights_onlyForTheLeader(boolean leader) {
        when(ann.isClanLeader()).thenReturn(leader);

        ann(new ManageRankHandler(), new ManageRank(3, true, 7));

        assertThat(rightsOf(3)).isEqualTo(leader ? 7 : 0);
        verify(clan, times(leader ? 1 : 0)).broadcastClanStatus();
    }

    @ParameterizedTest(name = "rank {0}")
    @ValueSource(ints = {Integer.MIN_VALUE, -1, 0, 10, Integer.MAX_VALUE})
    void manageRank_shouldChangeNothing_whenThereIsNoSuchRank(int rank) {
        when(ann.isClanLeader()).thenReturn(true);

        ann(new ManageRankHandler(), new ManageRank(rank, true, 7));

        assertThat(WorldLoopExtension.callInPass(() -> ranks.getRows(EntityIds.next())))
                .isEmpty();
        verify(clan, never()).broadcastClanStatus();
    }

    @ParameterizedTest(name = "sets the rights: {0}")
    @ValueSource(booleans = {true, false})
    void manageRank_shouldBeIgnored_whenThePlayerHasNoClan(boolean sets) {
        when(ann.getClan()).thenReturn(null);

        ann(new ManageRankHandler(), new ManageRank(3, sets, 7));

        verify(ann, never()).tell(any(RankPrivilegesShown.class));
        verify(clan, never()).broadcastClanStatus();
    }

    @Test
    void manageRank_shouldGiveOnlyRightsThereAre_andFewToTheAcademy() {
        when(ann.isClanLeader()).thenReturn(true);

        ann(new ManageRankHandler(), new ManageRank(3, true, -1));
        ann(new ManageRankHandler(), new ManageRank(9, true, -1));

        assertThat(rightsOf(3)).isEqualTo(ClanPrivileges.ALL.mask());
        assertThat(rightsOf(9)).isEqualTo(ClanPrivileges.MOST_OF_THE_ACADEMY.mask());
    }

    @Test
    void questions_shouldBeAnswered_withoutARight() {
        final PlayerAppearance appearance = mock(PlayerAppearance.class);
        when(appearance.getTitleColor()).thenReturn(0xFF);
        when(bob.getAppearance()).thenReturn(appearance);
        final ClanPrivileges rights = only(ClanAccess.ACCESS_WAREHOUSE);
        haveRights(6, rights);
        when(bobsMembership.getPowerGrade()).thenReturn(6);
        when(bobsMembership.getApprenticeOrSponsorName()).thenReturn("Carol");

        ann(new ManageRankHandler(), new ManageRank(6, false, 0));
        ann(new ShowMemberRankHandler(), new ShowMemberRank("Bob"));
        ann(new ShowMemberHandler(), new ShowMember("Bob"));

        verify(ann).tell(new RankPrivilegesShown(5, rights.mask()));
        verify(ann).tell(new MemberRankShown("Bob", 6, rights.mask()));
        verify(ann)
                .tell(ClanMemberShown.builder()
                        .name("Bob")
                        .titleColor(0xFF)
                        .rank(6)
                        .unitName("Wolves")
                        .linkedName("Carol")
                        .build());
    }

    /** Carol is where Bob goes, and takes his place. */
    @ParameterizedTest(name = "right {0}, Bob from {1} to {2}, Carol in {3}: changes {4}")
    @CsvSource({
        "true, 0, 100, 100, true",
        "false, 0, 100, 100, false",
        "true, 0, 100, 0, false",
        "true, 0, -1, -1, false",
        "true, -1, 0, 0, false"
    })
    void exchange_shouldBeOneOutsideTheAcademy_withTheRight(
            boolean right, int from, int to, int carolIn, boolean changes) {
        when(ann.hasAccess(ClanAccess.MODIFY_RANKS)).thenReturn(right);
        when(bobsMembership.getPledgeType()).thenReturn(from);
        when(carolsMembership.getPledgeType()).thenReturn(carolIn);

        ann(new ExchangeMembersHandler(pairs), new ExchangeMembers("Bob", to, "Carol"));

        verify(bobsMembership, times(changes ? 1 : 0)).setPledgeType(to);
        verify(carolsMembership, times(changes ? 1 : 0)).setPledgeType(from);
    }

    @Test
    void exchange_shouldLeaveTheLeaderOfASubunitInTheMainUnit() {
        annMay(ClanAccess.MODIFY_RANKS);
        final int bobsHandle = bobsMembership.getObjectId();
        WorldLoopExtension.runInPass(() -> subunits.add(new ClanSubunit(200, "Guard", bobsHandle)));
        when(carolsMembership.getPledgeType()).thenReturn(100);

        ann(new ExchangeMembersHandler(pairs), new ExchangeMembers("Bob", 100, "Carol"));

        verify(bobsMembership, never()).setPledgeType(anyInt());
        verify(carolsMembership, never()).setPledgeType(anyInt());
    }

    @ParameterizedTest(name = "right {0}, Bob in {1}, Carol in {2}: linked {3}")
    @CsvSource({
        "true, -1, 0, true",
        "true, 100, -1, true",
        "false, -1, 0, false",
        "true, 0, 100, false",
        "true, -1, -1, false"
    })
    void sponsor_shouldLookAfterSomebodyOfTheAcademy(boolean right, int bobIn, int carolIn, boolean linked) {
        when(ann.hasAccess(ClanAccess.DISMISS_MENTEE)).thenReturn(right);
        when(bobsMembership.getPledgeType()).thenReturn(bobIn);
        when(carolsMembership.getPledgeType()).thenReturn(carolIn);
        final ClanMember apprentice = bobIn == ACADEMY ? bobsMembership : carolsMembership;
        final ClanMember sponsor = bobIn == ACADEMY ? carolsMembership : bobsMembership;

        ann(new ChangeSponsorHandler(pairs), new ChangeSponsor(true, "Bob", "Carol"));

        verify(clan, times(linked ? 1 : 0)).broadcastToOnlineMembers(any(ClanMemberChanged.class));
        final MessageShown message = MessageShown.builder(
                        MessageKey.S2_HAS_BEEN_DESIGNATED_AS_THE_APPRENTICE_OF_CLAN_MEMBER_S1)
                .text(sponsor.getName())
                .text(apprentice.getName())
                .build();
        Stream.of(ann, bob, carol)
                .forEach(told -> verify(told, times(linked ? 1 : 0)).tell(message));
    }

    @ParameterizedTest(name = "their own sponsor: {0}")
    @ValueSource(booleans = {false, true})
    void link_shouldEnd_onlyBetweenTheTwoItJoins(boolean own) {
        annMay(ClanAccess.DISMISS_MENTEE);
        final int carolsHandle = carolsMembership.getObjectId();
        when(bobsMembership.getPledgeType()).thenReturn(ACADEMY);
        when(bobsMembership.getSponsor()).thenReturn(own ? carolsHandle : carolsHandle + 1);

        ann(new ChangeSponsorHandler(pairs), new ChangeSponsor(false, "Bob", "Carol"));

        verify(pairs, times(own ? 1 : 0)).change(any(), any(), any());
    }

    // The two may have to wait for another write of one of them.
    @ParameterizedTest
    @ValueSource(strings = {"right", "clan", "member", "place"})
    void exchange_shouldNotHappen_whenItIsNotAllowedAnyMore(String gone) {
        annMay(ClanAccess.MODIFY_RANKS);
        final int bobsHandle = bobsMembership.getObjectId();
        when(carolsMembership.getPledgeType()).thenReturn(100);
        meanwhile = () -> {
            switch (gone) {
                case "right" -> when(ann.hasAccess(ClanAccess.MODIFY_RANKS)).thenReturn(false);
                case "clan" -> when(ann.getClan()).thenReturn(null);
                case "member" -> when(clan.getClanMember(bobsHandle)).thenReturn(null);
                default -> when(carolsMembership.getPledgeType()).thenReturn(200);
            }
        };

        ann(new ExchangeMembersHandler(pairs), new ExchangeMembers("Bob", 100, "Carol"));

        verify(pairs).change(any(), any(), any());
        verify(bobsMembership, never()).setPledgeType(anyInt());
        verify(carolsMembership, never()).setPledgeType(anyInt());
    }

    @Test
    void changes_shouldBeRefused_whenSentTooFast() {
        annMay(ClanAccess.MODIFY_RANKS, ClanAccess.DISMISS_MENTEE);
        when(ann.isClanLeader()).thenReturn(true);
        final FloodProtectors none = mock(FloodProtectors.class);
        when(ann.getClient().getFloodProtectors()).thenReturn(none);
        when(carolsMembership.getPledgeType()).thenReturn(100);

        ann(new SetMemberRankHandler(), new SetMemberRank("Bob", 3));
        ann(new ManageRankHandler(), new ManageRank(3, true, 7));
        ann(new ExchangeMembersHandler(pairs), new ExchangeMembers("Bob", 100, "Carol"));
        ann(new ChangeSponsorHandler(pairs), new ChangeSponsor(true, "Bob", "Carol"));

        verify(ann, times(4)).tell(ServerText.DOING_THAT_TOO_FAST);
        assertThat(rightsOf(3)).isZero();
        verify(bobsMembership, never()).setPowerGrade(anyInt());
        verify(bobsMembership, never()).setPledgeType(anyInt());
    }
}
