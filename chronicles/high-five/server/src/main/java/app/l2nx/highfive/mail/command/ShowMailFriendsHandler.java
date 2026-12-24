/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mail.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.friend.Friendships;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.mail.view.MailFriendsShown;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ShowMailFriendsHandler implements ContextCommandHandler<Player, ShowMailFriends> {
    private final Friendships friendships;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, ShowMailFriends command) {
        if (WorldMail.getInstance().enabled()
                && player.getClient().getFloodProtectors().admits(PacketLimit.COSTLY_READ)) {
            friendships.read(player, friends -> player.tell(new MailFriendsShown(friends)));
        }
    }
}
