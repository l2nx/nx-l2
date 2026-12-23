/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.matching.RoomPlayers;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.view.ChannelInvited;
import app.l2nx.highfive.party.view.ChannelPartyShown;
import app.l2nx.highfive.request.PlayerRequests;
import java.util.List;
import java.util.function.Consumer;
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
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class CommandChannelHandlersTest {
    private static final int GUIDE = 8871;

    private final RoomPlayers players = new RoomPlayers();
    private final Player leader = players.enter("Alice", 80);
    private final Player member = players.enter("Bob", 80);
    private final Player other = players.enter("Carol", 80);
    private final Player otherMember = players.enter("Dave", 80);
    private final Player third = players.enter("Erin", 80);
    private final Player thirdMember = players.enter("Frank", 80);
    private final Party own = party(leader, member);
    private final Party joining = party(other, otherMember);
    private final Party last = party(third, thirdMember);
    private final PlayerInventory bag = mock(PlayerInventory.class);
    private MockedStatic<ItemTransfers> transfers;

    /** Remembers its channel, as a party does. */
    private static Party party(Player leader, Player member) {
        final Party party = RoomPlayers.party(leader, member);
        when(party.getLeader()).thenReturn(leader);
        when(party.getMemberCount()).thenReturn(2);
        doAnswer(call -> {
                    final CommandChannel channel = call.getArgument(0);
                    when(party.getCommandChannel()).thenReturn(channel);
                    when(party.isInCommandChannel()).thenReturn(channel != null);
                    return null;
                })
                .when(party)
                .setCommandChannel(any());
        doAnswer(call -> {
                    final List<Player> target = call.getArgument(0);
                    target.addAll(List.of(leader, member));
                    return null;
                })
                .when(party)
                .collectMembers(any());
        return party;
    }

    @BeforeEach
    void giveTheRight() {
        final Clan clan = mock(Clan.class);
        when(clan.getLevel()).thenReturn(5);
        for (Player player : List.of(leader, other, third)) {
            when(player.getInventory()).thenReturn(bag);
            when(player.getClan()).thenReturn(clan);
        }
        when(leader.isClanLeader()).thenReturn(true);
        transfers = mockStatic(ItemTransfers.class);
    }

    @AfterEach
    void close() {
        transfers.close();
        players.close();
    }

    private void invites(Player inviter, String name) {
        WorldLoopExtension.runInPass(
                () -> new InviteToCommandChannelHandler().handle(inviter, new InviteToCommandChannel(name)));
    }

    private void answers(Player invited, boolean accepted) {
        WorldLoopExtension.runInPass(() -> new AnswerCommandChannelInvitationHandler()
                .handle(invited, new AnswerCommandChannelInvitation(accepted)));
    }

    private void dismisses(Player dismissing, String name) {
        WorldLoopExtension.runInPass(
                () -> new DismissPartyFromChannelHandler().handle(dismissing, new DismissPartyFromChannel(name)));
    }

    private void formAChannel() {
        invites(leader, "Carol");
        answers(other, true);
        invites(leader, "Erin");
        answers(third, true);
    }

    private List<Party> parties() {
        return WorldLoopExtension.callInPass(
                () -> own.isInCommandChannel() ? own.getCommandChannel().getParties() : List.<Party>of());
    }

    @Test
    void invite_shouldAskTheLeader_whicheverMemberIsNamed() {
        invites(leader, "Dave");

        assertThat(players.told(other)).endsWith(new ChannelInvited("Alice"));
        assertThat(players.told(otherMember)).isEmpty();
    }

    static Stream<Named<Consumer<CommandChannelHandlersTest>>> refusals() {
        return Stream.of(
                Named.of("does not lead the party", it -> it.invites(it.member, "Carol")),
                Named.of("does not lead the channel", it -> {
                    it.formAChannel();
                    it.dismisses(it.leader, "Erin");
                    it.invites(it.other, "Erin");
                }),
                Named.of("of the own party", it -> it.invites(it.leader, "Bob")),
                Named.of("nobody", it -> it.invites(it.leader, "Nobody")),
                Named.of("without a party", it -> {
                    it.players.enter("Grace", 80);
                    it.invites(it.leader, "Grace");
                }),
                Named.of("no right to form one", it -> {
                    when(it.leader.isClanLeader()).thenReturn(false);
                    it.invites(it.leader, "Carol");
                }));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusals")
    void invite_shouldAskNobody_andSayWhy(Consumer<CommandChannelHandlersTest> invitation) {
        invitation.accept(this);

        assertThat(WorldLoopExtension.callInPass(
                        () -> Stream.of(leader, member, other).noneMatch(PlayerRequests::isOpen)))
                .isTrue();
        assertThat(Stream.of(leader, member, other)
                        .map(players::told)
                        .filter(told -> !told.isEmpty())
                        .toList())
                .isNotEmpty();
    }

    @Test
    void answer_shouldFormTheChannel_andTellEachPartyOnce() {
        formAChannel();

        assertThat(parties()).containsExactly(own, joining, last);
        assertThat(players.told(leader))
                .doesNotContain(MessageShown.of(MessageKey.YOU_HAVE_JOINED_THE_COMMAND_CHANNEL));
        transfers.verifyNoInteractions();
    }

    static Stream<Named<Consumer<CommandChannelHandlersTest>>> changes() {
        return Stream.of(
                Named.of(
                        "the invited player leads no more",
                        it -> when(it.joining.isLeader(it.other)).thenReturn(false)),
                Named.of(
                        "the inviter leads no more",
                        it -> when(it.own.isLeader(it.leader)).thenReturn(false)),
                Named.of(
                        "the invited party is in a channel",
                        it -> when(it.joining.isInCommandChannel()).thenReturn(true)),
                Named.of(
                        "the inviter has lost the right",
                        it -> when(it.leader.isClanLeader()).thenReturn(false)),
                Named.of(
                        "the invited player has no party",
                        it -> when(it.other.getParty()).thenReturn(null)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("changes")
    void answer_shouldBringNobody_whenTheInvitationNoLongerHolds(Consumer<CommandChannelHandlersTest> change) {
        invites(leader, "Carol");
        change.accept(this);

        answers(other, true);

        assertThat(parties()).isEmpty();
        assertThat(players.told(other)).endsWith(ServerTextShown.of(ServerText.INVITATION_NO_LONGER_VALID));
        assertThat(players.told(leader)).endsWith(ServerTextShown.of(ServerText.COMMAND_CHANNEL_DECLINED));
    }

    @ParameterizedTest(name = "the guide can be taken: {0}")
    @ValueSource(booleans = {true, false})
    void answer_shouldTakeOneGuideForTheChannel_andNoneForFurtherParties(boolean taken) {
        when(leader.isClanLeader()).thenReturn(false);
        when(bag.getItemByItemId(GUIDE)).thenReturn(mock(Item.class));
        transfers
                .when(() ->
                        ItemTransfers.take(any(ItemProcessType.class), any(Player.class), anyInt(), anyLong(), any()))
                .thenReturn(taken);

        invites(leader, "Carol");
        transfers.verifyNoInteractions();
        answers(other, true);
        when(bag.getItemByItemId(GUIDE)).thenReturn(null);
        invites(leader, "Erin");
        answers(third, true);

        assertThat(parties()).hasSize(taken ? 3 : 0);
        transfers.verify(() -> ItemTransfers.take(eq(ItemProcessType.FEE), eq(leader), eq(GUIDE), eq(1L), any()));
    }

    @Test
    void invite_shouldNeedNoRight_ofWhoHasTakenOverTheChannel() {
        invites(leader, "Carol");
        answers(other, true);
        when(own.isLeader(leader)).thenReturn(false);
        when(own.isLeader(member)).thenReturn(true);
        WorldLoopExtension.runInPass(() -> own.getCommandChannel().setLeader(member));

        invites(member, "Erin");
        answers(third, true);

        assertThat(parties()).containsExactly(own, joining, last);
        transfers.verifyNoInteractions();
    }

    @Test
    void answer_shouldTakeNoGuide_whenTheOtherSaysNo() {
        when(leader.isClanLeader()).thenReturn(false);
        when(bag.getItemByItemId(GUIDE)).thenReturn(mock(Item.class));

        invites(leader, "Carol");
        answers(other, false);

        assertThat(parties()).isEmpty();
        assertThat(players.told(leader)).endsWith(ServerTextShown.of(ServerText.COMMAND_CHANNEL_DECLINED));
        transfers.verifyNoInteractions();
    }

    @Test
    void dismiss_shouldTakeAPartyOut_onlyForTheLeaderOfTheChannel() {
        formAChannel();

        dismisses(other, "Erin");
        assertThat(parties()).hasSize(3);

        dismisses(leader, "Bob");
        assertThat(parties()).hasSize(3);

        dismisses(leader, "Frank");
        assertThat(parties()).containsExactly(own, joining);
        assertThat(players.told(member))
                .endsWith(MessageShown.builder(MessageKey.C1_S_PARTY_HAS_BEEN_DISMISSED_FROM_THE_COMMAND_CHANNEL)
                        .text("Erin")
                        .build());

        dismisses(leader, "Carol");
        assertThat(parties()).isEmpty();
    }

    @Test
    void show_shouldListAParty_onlyOfTheOwnChannel() {
        final ShowPartyOfChannelHandler handler = new ShowPartyOfChannelHandler();
        final ShowPartyOfChannel command = new ShowPartyOfChannel(third.getObjectId());

        WorldLoopExtension.runInPass(() -> handler.handle(member, command));
        assertThat(players.told(member)).isEmpty();

        formAChannel();
        WorldLoopExtension.runInPass(() -> handler.handle(member, command));
        assertThat(players.told(member))
                .last()
                .isInstanceOfSatisfying(
                        ChannelPartyShown.class,
                        shown -> assertThat(shown.members())
                                .extracting(ChannelPartyShown.Member::name)
                                .containsExactly("Erin", "Frank"));
    }
}
