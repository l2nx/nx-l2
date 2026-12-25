/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.friend.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.HiddenGameMasters;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.friend.FriendLists;
import app.l2nx.highfive.friend.view.FriendSaid;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
class SayToFriendHandler implements ContextCommandHandler<Player, SayToFriend> {
    private static final Logger CHAT_LOG = LoggerFactory.getLogger("chat");
    private static final int MAX_LENGTH = 300;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, SayToFriend command) {
        final String text = command.text();
        if ((text == null) || text.isEmpty() || (text.length() > MAX_LENGTH)) {
            return;
        }
        if (player.isChatBanned() || (GeneralConfig.JAIL_DISABLE_CHAT && player.isJailed() && !player.isGM())) {
            player.tell(MessageKey.CHAT_PROHIBITED);
            return;
        }
        if (!player.isGM() && !player.getClient().getFloodProtectors().admits(PacketLimit.GROUP_CHAT)) {
            player.tell(ServerText.TALKING_TOO_FAST);
            return;
        }
        final Player friend = World.getPlayer(command.receiverName());
        if ((friend == null)
                || HiddenGameMasters.isHidden(friend)
                || !FriendLists.isFriend(friend, player.getObjectId())) {
            player.tell(MessageKey.PLAYER_NOT_ONLINE);
            return;
        }
        if (GameSettings.AUDIT.get().chat()) {
            CHAT_LOG.info("PRIV_MSG [{} to {}] {}", player, friend, text);
        }
        friend.tell(new FriendSaid(player.getName(), command.receiverName(), text));
    }
}
