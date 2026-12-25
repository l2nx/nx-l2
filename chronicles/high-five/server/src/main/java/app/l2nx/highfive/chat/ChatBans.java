/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.message.MessageKey;

/** Who may say nothing that goes farther than those around it. */
public final class ChatBans {
    private ChatBans() {}

    /** @return {@code null} when the player may be heard */
    public static ChatRefusal of(Player player) {
        if (player.isChatBanned()) {
            return ChatRefusal.of(
                    player.getEffectList().getFirstEffect(EffectType.CHAT_BLOCK) != null
                            ? MessageKey.CHAT_BLOCKED_ILLEGAL_PROGRAM
                            : MessageKey.CHAT_PROHIBITED);
        }
        return isSilencedInJail(player) ? ChatRefusal.of(MessageKey.CHAT_PROHIBITED) : null;
    }

    /** @return {@code null} when everybody online may be told what the player says */
    public static ChatRefusal toEverybody(Player player) {
        final ChatRefusal ban = of(player);
        return ban != null ? ban : OpenChannels.refusedToEverybody(player);
    }

    private static boolean isSilencedInJail(Player player) {
        return GameSettings.JAIL.get().closesChat() && player.isJailed() && !player.isGM();
    }
}
