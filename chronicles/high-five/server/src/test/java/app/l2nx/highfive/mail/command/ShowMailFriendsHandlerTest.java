/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mail.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.friend.Friendships;
import app.l2nx.highfive.friend.view.FriendView;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.mail.view.MailFriendsShown;
import app.l2nx.highfive.util.PacketLimit;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

class ShowMailFriendsHandlerTest {
    @ParameterizedTest(name = "mail {0}, in time {1}")
    @CsvSource({"true, true, 1", "false, true, 0", "true, false, 0"})
    void handle_shouldShowTheFriends_onlyWithMailAndInTime(boolean mailWorks, boolean inTime, int shown) {
        final List<FriendView> friends = List.of(new FriendView(7, "Al", true, 40, 88));
        final Friendships friendships = mock(Friendships.class);
        final Player player = mock(Player.class, RETURNS_DEEP_STUBS);
        when(player.getClient().getFloodProtectors().admits(PacketLimit.COSTLY_READ))
                .thenReturn(inTime);
        doAnswer(call -> {
                    call.<Consumer<List<FriendView>>>getArgument(1).accept(friends);
                    return null;
                })
                .when(friendships)
                .read(eq(player), any());
        final WorldMail mail = mock(WorldMail.class);
        when(mail.enabled()).thenReturn(mailWorks);

        try (MockedStatic<WorldMail> mails = mockStatic(WorldMail.class)) {
            mails.when(WorldMail::getInstance).thenReturn(mail);
            new ShowMailFriendsHandler(friendships).handle(player, ShowMailFriends.INSTANCE);
        }

        verify(player, times(shown)).tell(new MailFriendsShown(friends));
    }
}
