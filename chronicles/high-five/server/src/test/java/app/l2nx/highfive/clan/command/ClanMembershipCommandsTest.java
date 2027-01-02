/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.clan.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.command.Command;
import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.highfive.clan.ClanDepartures;
import app.l2nx.highfive.clan.ClanFounding;
import app.l2nx.highfive.clan.ClanInvitation;
import app.l2nx.highfive.clan.ClanMembershipChanged;
import app.l2nx.highfive.clan.ClanSubunit;
import app.l2nx.highfive.clan.ClanSubunits;
import app.l2nx.highfive.clan.view.ClanInvited;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.request.RequestingPlayers;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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
import org.mockito.MockedStatic;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanMembershipCommandsTest {
    private static final int SUBUNIT = 100;

    private final RequestingPlayers players = new RequestingPlayers();
    private final Player ann = players.enter("Ann");
    private final Player bob = players.enter("Bob");
    private final Clan clan = mock(Clan.class);
    private final List<Runnable> executor = new ArrayList<>();
    private final ClanFounding founding = new ClanFounding(
            mock(CharacterRepository.class),
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))),
            new BackgroundQueries(executor::add, mock(TaskScheduler.class)));
    private final ClanSubunits subunits = new ClanSubunits();
    private final ClanMember bobsMembership = mock(ClanMember.class);
    private final ClanDepartures departures =
            new ClanDepartures(mock(CharacterRepository.class), mock(BackgroundQueries.class));

    /** Everything but the right is there. */
    @BeforeEach
    void annIsInAClan() {
        final int bobHandle = bob.getObjectId();
        when(bob.getPlayerClass()).thenReturn(PlayerClass.FIGHTER);
        when(ann.getClan()).thenReturn(clan);
        when(clan.getName()).thenReturn("Wolves");
        when(clan.getSubunits()).thenReturn(subunits);
        when(clan.getClanMember("Bob")).thenReturn(bobsMembership);
        when(clan.getClanMember(bobHandle)).thenReturn(bobsMembership);
        when(bobsMembership.getObjectId()).thenReturn(bobHandle);
        when(bobsMembership.getPlayer()).thenReturn(bob);
    }

    @AfterEach
    void leaveTheWorld() {
        players.close();
    }

    private static <C extends Command> void send(ContextCommandHandler<Player, C> handler, Player player, C command) {
        WorldLoopExtension.runInPass(() -> handler.handle(player, command));
    }

    private void annInvitesBobInto(int subunit) {
        send(new InviteToClanHandler(), ann, new InviteToClan(bob.getObjectId(), subunit));
    }

    private void bobAnswers(boolean accepted) {
        send(new AnswerClanInvitationHandler(), bob, new AnswerClanInvitation(accepted));
    }

    @ParameterizedTest(name = "right: {0}")
    @ValueSource(booleans = {false, true})
    void invite_shouldAskTheTarget_onlyWithTheRight(boolean right) {
        when(ann.hasAccess(ClanAccess.INVITE_MEMBER)).thenReturn(right);

        annInvitesBobInto(0);

        verify(bob, times(right ? 1 : 0)).tell(new ClanInvited(ann.getObjectId(), "Ann", "Wolves", 0, null));
        verify(ann, times(right ? 0 : 1)).tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
    }

    @ParameterizedTest(name = "founded: {0}")
    @ValueSource(booleans = {false, true})
    void invite_shouldAskOnlyIntoASubunitTheClanHas(boolean founded) {
        when(ann.hasAccess(ClanAccess.INVITE_MEMBER)).thenReturn(true);
        if (founded) {
            WorldLoopExtension.runInPass(() -> subunits.add(new ClanSubunit(SUBUNIT, "Guard", 0)));
        }

        annInvitesBobInto(SUBUNIT);

        verify(bob, times(founded ? 1 : 0)).tell(new ClanInvited(ann.getObjectId(), "Ann", "Wolves", SUBUNIT, "Guard"));
    }

    // The level gives an order no room, and nobody has to leave one that has more members than it may take.
    @ParameterizedTest(name = "{0} members, reinforced {1}: asked {2}")
    @CsvSource({"9, false, true", "10, false, false", "18, false, false", "18, true, true", "25, true, false"})
    void invite_shouldAskIntoAnOrderOfKnights_whileItHasRoom(int members, boolean reinforced, boolean asked) {
        when(ann.hasAccess(ClanAccess.INVITE_MEMBER)).thenReturn(true);
        when(clan.getLevel()).thenReturn(11);
        final ClanMember knight = mock(ClanMember.class);
        when(knight.getPledgeType()).thenReturn(Clan.SUBUNIT_KNIGHT1);
        when(clan.getMembers()).thenReturn(Collections.nCopies(members, knight));
        WorldLoopExtension.runInPass(() -> {
            final ClanSubunit order = new ClanSubunit(Clan.SUBUNIT_KNIGHT1, "Knights", 0);
            if (reinforced) {
                order.reinforce();
            }
            subunits.add(order);
        });

        annInvitesBobInto(Clan.SUBUNIT_KNIGHT1);

        verify(bob, times(asked ? 1 : 0))
                .tell(new ClanInvited(ann.getObjectId(), "Ann", "Wolves", Clan.SUBUNIT_KNIGHT1, "Knights"));
        verify(ann, times(asked ? 0 : 1))
                .tell(
                        MessageKey
                                .THE_ACADEMY_ROYAL_GUARD_ORDER_OF_KNIGHTS_IS_FULL_AND_CANNOT_ACCEPT_NEW_MEMBERS_AT_THIS_TIME);
    }

    @ParameterizedTest(name = "the inviter still has a clan: {0}")
    @ValueSource(booleans = {false, true})
    void acceptance_shouldJoinNothing_whenTheRightIsGone(boolean inAClan) {
        when(ann.hasAccess(ClanAccess.INVITE_MEMBER)).thenReturn(true);
        annInvitesBobInto(0);
        when(ann.hasAccess(ClanAccess.INVITE_MEMBER)).thenReturn(false);
        when(ann.getClan()).thenReturn(inAClan ? clan : null);

        bobAnswers(true);

        verify(clan, never()).addClanMember(any(Player.class), anyInt());
        verify(bob).tell(ServerText.INVITATION_NO_LONGER_VALID);
    }

    @ParameterizedTest(name = "in an Olympiad game: {0}")
    @ValueSource(booleans = {false, true})
    void newMember_shouldGetTheSkillsOfTheCastle_butNotDuringAnOlympiadGame(boolean playing) {
        final Castle castle = mock(Castle.class);
        final CastleManager castles = mock(CastleManager.class);
        when(castles.getCastleByOwner(clan)).thenReturn(castle);
        when(clan.getCastleId()).thenReturn(1);
        when(ann.hasAccess(ClanAccess.INVITE_MEMBER)).thenReturn(true);
        if (playing) {
            WorldLoopExtension.runInPass(() -> OlympiadMatches.enterArena(bob, 1, 1, 0));
        }
        doAnswer(_ -> when(bob.getClan()).thenReturn(clan)).when(clan).addClanMember(bob, 0);
        annInvitesBobInto(0);

        try (MockedStatic<CastleManager> manager = mockStatic(CastleManager.class);
                MockedStatic<DomainEvents> events = mockStatic(DomainEvents.class)) {
            manager.when(CastleManager::getInstance).thenReturn(castles);
            bobAnswers(true);

            events.verify(() -> DomainEvents.publish(new ClanMembershipChanged(bob)));
        }

        verify(clan).addClanMember(bob, 0);
        verify(castle, times(playing ? 0 : 1)).giveResidentialSkills(bob);
    }

    // Else they would be in both clans once theirs is stored.
    @Test
    void acceptance_shouldJoinNothing_whileTheirOwnClanIsBeingStored() {
        when(ann.hasAccess(ClanAccess.INVITE_MEMBER)).thenReturn(true);
        when(bob.getLevel()).thenReturn(10);
        when(bob.getCharacterId()).thenReturn(EntityIds.next());
        annInvitesBobInto(0);
        final IdManager idManager = mock(IdManager.class);
        when(idManager.getNextId()).thenReturn(268_435_456);
        try (MockedStatic<ClanTable> table = mockStatic(ClanTable.class);
                MockedStatic<IdManager> ids = mockStatic(IdManager.class)) {
            table.when(ClanTable::getInstance).thenReturn(mock(ClanTable.class));
            ids.when(IdManager::getInstance).thenReturn(idManager);
            WorldLoopExtension.runInPass(() -> founding.found(bob, "Newcomers", _ -> {}));
        }
        assertThat(executor).as("the write of the clan").isNotEmpty();

        bobAnswers(true);

        verify(clan, never()).addClanMember(any(Player.class), anyInt());
        verify(bob).tell(ServerText.INVITATION_NO_LONGER_VALID);
    }

    // The accepted one is refused for another reason than the answer.
    @ParameterizedTest(name = "accepted: {0}")
    @ValueSource(booleans = {false, true})
    void answer_shouldKeepTheInviterFromAskingAgainAtOnce_onlyWhenItIsARefusal(boolean accepted) {
        when(ann.hasAccess(ClanAccess.INVITE_MEMBER)).thenReturn(true);
        annInvitesBobInto(0);
        when(ann.getClan()).thenReturn(null);

        bobAnswers(accepted);

        assertThat(WorldLoopExtension.callInPass(() -> PlayerRequests.ask(ann, bob, new ClanInvitation(0))))
                .isEqualTo(accepted);
    }

    @ParameterizedTest(name = "right {0}, the leader {1}, in a fight {2}: {3}")
    @CsvSource({
        "false, false, false, YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT",
        "true, true, false, YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT",
        "true, false, true, A_CLAN_MEMBER_MAY_NOT_BE_DISMISSED_DURING_COMBAT"
    })
    void expel_shouldKeepTheMember(boolean right, boolean leader, boolean fighting, String refusal) {
        final int bobHandle = bob.getObjectId();
        when(ann.hasAccess(ClanAccess.REMOVE_MEMBER)).thenReturn(right);
        when(clan.getLeaderId()).thenReturn(leader ? bobHandle : 1);
        when(bobsMembership.isOnline()).thenReturn(true);
        when(bob.isInCombat()).thenReturn(fighting);

        send(new ExpelFromClanHandler(departures), ann, new ExpelFromClan("Bob"));

        verify(clan, never()).removeClanMember(anyInt(), anyLong());
        verify(clan, never()).forgetMember(any());
        verify(ann).tell(MessageKey.valueOf(refusal));
    }

    @Test
    void leave_shouldKeepTheLeader() {
        when(ann.isClanLeader()).thenReturn(true);

        send(new LeaveClanHandler(departures), ann, new LeaveClan());

        verify(clan, never()).removeClanMember(anyInt(), anyLong());
        verify(ann).tell(MessageKey.A_CLAN_LEADER_CANNOT_WITHDRAW_FROM_THEIR_OWN_CLAN);
    }
}
