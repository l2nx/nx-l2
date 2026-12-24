/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.request.RequestingPlayers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ChangeTitleHandlerTest {
    private final RequestingPlayers players = new RequestingPlayers();
    private final Player ann = players.enter("Ann");
    private final Player bob = players.enter("Bob");
    private final Clan clan = mock(Clan.class);
    private final ClanMember bobsMembership = mock(ClanMember.class);

    /** Ann may give titles. */
    @BeforeEach
    void annIsInAClan() {
        when(ann.getClan()).thenReturn(clan);
        when(ann.hasAccess(ClanAccess.ASSIGN_TITLE)).thenReturn(true);
        when(clan.getLevel()).thenReturn(3);
        when(clan.getClanMember("Bob")).thenReturn(bobsMembership);
        when(bobsMembership.getPlayer()).thenReturn(bob);
    }

    @AfterEach
    void leaveTheWorld() {
        players.close();
    }

    private void annGives(String name) {
        WorldLoopExtension.runInPass(() -> new ChangeTitleHandler().handle(ann, new ChangeTitle(name, "Knight")));
    }

    @Test
    void member_shouldGetTheTitle() {
        annGives("Bob");

        verify(bob).setTitle("Knight");
        verify(bob).broadcastTitleInfo();
    }

    @Test
    void noble_shouldChangeTheirOwn_withoutAClan() {
        when(ann.getClan()).thenReturn(null);
        when(ann.hasAccess(ClanAccess.ASSIGN_TITLE)).thenReturn(false);
        WorldLoopExtension.runInPass(() -> Ranks.keep(ann, true, false));

        annGives("ann");

        verify(ann).setTitle("Knight");
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "without the right, YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT",
        "small clan, A_PLAYER_CAN_ONLY_BE_GRANTED_A_TITLE_IF_THE_CLAN_IS_LEVEL_3_OR_ABOVE",
        "stranger, THE_TARGET_MUST_BE_A_CLAN_MEMBER",
        "away, PLAYER_NOT_ONLINE"
    })
    void title_shouldBeRefused(String why, MessageKey refusal) {
        switch (why) {
            case "without the right" ->
                when(ann.hasAccess(ClanAccess.ASSIGN_TITLE)).thenReturn(false);
            case "small clan" -> when(clan.getLevel()).thenReturn(2);
            case "stranger" -> when(clan.getClanMember("Bob")).thenReturn(null);
            default -> when(bobsMembership.getPlayer()).thenReturn(null);
        }

        annGives("Bob");

        verify(ann).tell(refusal);
        verify(bob, never()).setTitle(any());
    }
}
