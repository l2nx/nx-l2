/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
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
package app.l2nx.highfive.chat;

import app.l2nx.highfive.chat.view.ChatMessage;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.custom.FakePlayersConfig;
import app.l2nx.highfive.data.xml.FakePlayerData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.BlockList;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import org.springframework.stereotype.Component;

/** A line to one player by name. No channel: its rules are about the one who receives it. */
@Component
public class Whispers {
    private final ChatService chat;

    Whispers(ChatService chat) {
        this.chat = chat;
    }

    /** @param target the name the speaker typed, {@code null} for none */
    public void say(Player speaker, String target, String text) {
        if (target == null) {
            return;
        }

        final Player receiver = World.getPlayer(target);
        final ChatRefusal refusal = refusalOf(speaker, target, receiver);
        if (refusal != null) {
            refusal.tell(speaker);
            return;
        }

        // Who refuses messages still takes the answer of the one he writes to.
        if (PlayerConfig.SILENCE_MODE_EXCLUDE && speaker.isSilenceMode()) {
            speaker.addSilenceModeExcluded(receiver.getObjectId());
        }

        final ChatMessage message = ChatService.whisper(speaker, receiver, text);
        chat.deliver(receiver, message);
        chat.deliver(speaker, message.echoTo(receiver.getName()));
    }

    private static ChatRefusal refusalOf(Player speaker, String target, Player receiver) {
        if (FakePlayersConfig.FAKE_PLAYERS_ENABLED
                && (FakePlayerData.getInstance().getProperName(target) != null)) {
            return ChatRefusal.of(
                    FakePlayerData.getInstance().isTalkable(target)
                            ? MessageKey.MESSAGE_REFUSAL_MODE
                            : MessageKey.PLAYER_NOT_ONLINE);
        }

        if ((receiver == null) || receiver.isSilenceMode(speaker.getObjectId())) {
            return ChatRefusal.of(MessageKey.PLAYER_NOT_ONLINE);
        }

        if (GeneralConfig.JAIL_DISABLE_CHAT && receiver.isJailed() && !speaker.isGM()) {
            return ChatRefusal.of(ServerText.PLAYER_IN_JAIL);
        }

        if (receiver.isChatBanned()) {
            return ChatRefusal.of(MessageKey.MESSAGE_REFUSAL_MODE);
        }

        if ((receiver.getClient() == null) || receiver.getClient().isDetached()) {
            return ChatRefusal.of(ServerText.PLAYER_IN_OFFLINE_MODE);
        }

        if (ChatRules.opposingFactions(speaker, receiver)) {
            return ChatRefusal.of(ServerText.PLAYER_OF_OPPOSING_FACTION);
        }

        return BlockList.isBlocked(receiver, speaker) ? ChatRefusal.of(MessageKey.MESSAGE_REFUSAL_MODE) : null;
    }
}
