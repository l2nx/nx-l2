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

import app.l2nx.highfive.chat.ChatChannel.Factions;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.ChatBroadcastType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.TextKey;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.util.PacketLimit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The channels that belong to no group of players. */
@Configuration(proxyBeanMethods = false)
class OpenChannels {
    private static final int GENERAL_RANGE = 1_250;
    private static final int TRADE_LEVEL = 20;

    @Bean
    ChatChannel generalChannel() {
        return ChatChannel.builder()
                .type(ChatType.GENERAL)
                .refusal(speaker -> isBelowMinimum(speaker)
                        ? ChatRefusal.of(ServerTextShown.builder(ServerText.GENERAL_CHAT_LEVEL)
                                .number(GeneralConfig.MINIMUM_CHAT_LEVEL)
                                .build())
                        : refusedTooOften(speaker))
                .audience(OpenChannels::whoSees)
                .factions(Factions.SCRAMBLED)
                .build();
    }

    @Bean
    ChatChannel shoutChannel() {
        return ChatChannel.builder()
                .type(ChatType.SHOUT)
                .refusal(speaker -> {
                    final ChatRefusal level = refusedByLevel(speaker);
                    return level != null
                            ? level
                            : refusedBy(GeneralConfig.DEFAULT_GLOBAL_CHAT, speaker, ServerText.SHOUT_TOO_OFTEN);
                })
                .audience(speaker -> reachedBy(GeneralConfig.DEFAULT_GLOBAL_CHAT, speaker))
                .factions(Factions.OWN)
                .build();
    }

    @Bean
    ChatChannel tradeChannel() {
        return ChatChannel.builder()
                .type(ChatType.TRADE)
                .refusal(speaker -> speaker.getLevel() < TRADE_LEVEL
                        ? ChatRefusal.of(ServerTextShown.builder(ServerText.TRADE_CHAT_LEVEL)
                                .number(TRADE_LEVEL)
                                .build())
                        : refusedBy(GeneralConfig.DEFAULT_TRADE_CHAT, speaker, ServerText.TRADE_CHAT_TOO_OFTEN))
                .audience(speaker -> reachedBy(GeneralConfig.DEFAULT_TRADE_CHAT, speaker))
                .factions(Factions.OWN)
                .build();
    }

    @Bean
    ChatChannel heroChannel() {
        return ChatChannel.builder()
                .type(ChatType.HERO_VOICE)
                .refusal(OpenChannels::refusedByHeroes)
                .audience(speaker -> World.getPlayers())
                .factions(Factions.OWN)
                .build();
    }

    /** To everybody, whatever the settings say of the shout; how often is up to the caller. */
    static ChatRefusal refusedToEverybody(Player speaker) {
        final ChatRefusal level = refusedByLevel(speaker);
        return level != null ? level : refusedByWeapon(speaker);
    }

    private static ChatRefusal refusedByLevel(Player speaker) {
        return isBelowMinimum(speaker)
                ? ChatRefusal.of(ServerTextShown.builder(ServerText.SHOUT_LEVEL)
                        .number(GeneralConfig.MINIMUM_CHAT_LEVEL)
                        .build())
                : null;
    }

    private static ChatRefusal refusedByWeapon(Player speaker) {
        return CursedHolders.isHolder(speaker) ? ChatRefusal.of(MessageKey.CANNOT_SHOUT_WITH_CURSED_WEAPON) : null;
    }

    private static boolean isBelowMinimum(Player speaker) {
        return (speaker.getLevel() < GeneralConfig.MINIMUM_CHAT_LEVEL) && !speaker.isGM();
    }

    private static ChatRefusal refusedByHeroes(Player speaker) {
        if (!Ranks.isHero(speaker) && !speaker.isGM()) {
            return ChatRefusal.of(ServerText.HERO_CHANNEL_ONLY_HEROES);
        }

        return speaker.getClient().getFloodProtectors().admits(PacketLimit.HERO_VOICE)
                ? null
                : ChatRefusal.of(ServerText.HERO_CHANNEL_TOO_OFTEN);
    }

    private static ChatRefusal refusedBy(ChatBroadcastType reach, Player speaker, TextKey tooOften) {
        final ChatRefusal weapon = refusedByWeapon(speaker);
        if (weapon != null) {
            return weapon;
        }
        return switch (reach) {
            case ON -> refusedTooOften(speaker);
            case GM -> speaker.isGM() ? null : ChatRefusal.SILENT;
            case GLOBAL ->
                speaker.isGM() || speaker.getClient().getFloodProtectors().admits(PacketLimit.GLOBAL_CHAT)
                        ? null
                        : ChatRefusal.of(tooOften);
            case OFF -> ChatRefusal.SILENT;
        };
    }

    private static ChatRefusal refusedTooOften(Player speaker) {
        return speaker.isGM() || speaker.getClient().getFloodProtectors().admits(PacketLimit.CHAT)
                ? null
                : ChatRefusal.of(ServerText.TALKING_TOO_FAST);
    }

    private static Collection<Player> whoSees(Player speaker) {
        final List<Player> audience = World.getVisibleObjectsInRange(speaker, Player.class, GENERAL_RANGE);
        audience.add(speaker);
        return audience;
    }

    private static Collection<Player> reachedBy(ChatBroadcastType reach, Player speaker) {
        if (reach == ChatBroadcastType.GLOBAL) {
            return World.getPlayers();
        }

        final List<Player> audience = new ArrayList<>();
        World.forEachPlayerInMapRegion(speaker, player -> {
            if (player.getInstanceId() == speaker.getInstanceId()) {
                audience.add(player);
            }
        });
        return audience;
    }
}
