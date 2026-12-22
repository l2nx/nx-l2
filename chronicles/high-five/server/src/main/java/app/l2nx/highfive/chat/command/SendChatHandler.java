/*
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
package app.l2nx.highfive.chat.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.character.CharacterService;
import app.l2nx.highfive.character.view.WorldLeft;
import app.l2nx.highfive.chat.ChatChannels;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.Whispers;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.config.custom.WalkerBotProtectionConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.handler.IVoicedCommandHandler;
import app.l2nx.highfive.handler.VoicedCommandHandler;
import app.l2nx.highfive.html.CommandLine;
import app.l2nx.highfive.managers.PetitionManager;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import java.util.EnumSet;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Slf4j
@Component
class SendChatHandler implements ContextCommandHandler<Player, SendChat> {
    private static final Logger CHAT_LOG = LoggerFactory.getLogger("chat");

    // The High Five client caps typed chat at 105 characters (verified on retail High Five 4); a longer line is
    // forged, except with item links, which add their markup to the text.
    private static final int MAX_TEXT = 105;
    private static final int MAX_TEXT_WITH_ITEM_LINK = 500;
    // Cap for GMs, who skip the client limits; each line is copied once per receiver.
    private static final int MAX_GM_TEXT = 2048;
    private static final char ITEM_LINK = 8;

    private static final Set<String> WALKER_COMMANDS = Set.of(
            "USESKILL",
            "USEITEM",
            "BUYITEM",
            "SELLITEM",
            "SAVEITEM",
            "LOADITEM",
            "MSG",
            "DELAY",
            "LABEL",
            "JMP",
            "CALL",
            "RETURN",
            "MOVETO",
            "NPCSEL",
            "NPCDLG",
            "DLGSEL",
            "CHARSTATUS",
            "POSOUTRANGE",
            "POSINRANGE",
            "GOHOME",
            "SAY",
            "EXIT",
            "PAUSE",
            "STRINDLG",
            "STRNOTINDLG",
            "CHANGEWAITTYPE",
            "FORCEATTACK",
            "ISMEMBER",
            "REQUESTJOINPARTY",
            "REQUESTOUTPARTY",
            "QUITPARTY",
            "MEMBERSTATUS",
            "CHARBUFFS",
            "ITEMCOUNT",
            "FOLLOWTELEPORT");

    private static final Set<ChatType> LIMITED_BY_THEIR_CHANNEL =
            EnumSet.of(ChatType.GENERAL, ChatType.SHOUT, ChatType.TRADE, ChatType.HERO_VOICE);

    private final ChatChannels channels;
    private final Whispers whispers;

    SendChatHandler(ChatChannels channels, Whispers whispers) {
        this.channels = channels;
        this.whispers = whispers;
    }

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, SendChat command) {
        ChatType chatType = command.type();
        String text = command.text();
        final String target = command.target();
        if (chatType == null) {
            log.warn("Disconnecting {}: chat on a channel the client does not have", player.getName());
            player.getPort().emit(ActionCancelled.INSTANCE);
            Disconnection.of(player).storeAndCloseWith(WorldLeft.INSTANCE);
            return;
        }

        if (text.isEmpty()) {
            log.warn("{}: sending empty text. Possible packet hack!", player.getName());
            player.getPort().emit(ActionCancelled.INSTANCE);
            Disconnection.of(player).storeAndCloseWith(WorldLeft.INSTANCE);
            return;
        }

        final boolean itemLink = text.indexOf(ITEM_LINK) >= 0;
        final int maxText = player.isGM() ? MAX_GM_TEXT : (itemLink ? MAX_TEXT_WITH_ITEM_LINK : MAX_TEXT);
        if (text.length() > maxText) {
            player.getPort().emit(MessageShown.of(MessageKey.CHAT_INPUT_SPAM_BAN));
            return;
        }

        // Before the chat log and the ban: it is no talk, and may hold a password.
        if ((chatType == ChatType.GENERAL) && isDotCommand(player, text)) {
            return;
        }

        if (WalkerBotProtectionConfig.L2WALKER_PROTECTION && (chatType == ChatType.WHISPER) && isWalkerCommand(text)) {
            PunishmentManager.handleIllegalPlayerAction(
                    player, "Client Emulator Detect: " + player + " using L2Walker.", GeneralConfig.DEFAULT_PUNISH);
            return;
        }

        if (player.isChatBanned()) {
            if (player.getEffectList().getFirstEffect(EffectType.CHAT_BLOCK) != null) {
                player.getPort().emit(MessageShown.of(MessageKey.CHAT_BLOCKED_ILLEGAL_PROGRAM));
            } else {
                player.getPort().emit(MessageShown.of(MessageKey.CHAT_PROHIBITED));
            }
            return;
        }

        // Who sits in jail talks to those around him only.
        if (GeneralConfig.JAIL_DISABLE_CHAT && player.isJailed() && !player.isGM() && (chatType != ChatType.GENERAL)) {
            player.getPort().emit(MessageShown.of(MessageKey.CHAT_PROHIBITED));
            return;
        }

        // By the side of the consultation, not by what the client names.
        if ((chatType == ChatType.PETITION_PLAYER) || (chatType == ChatType.PETITION_GM)) {
            chatType =
                    PetitionManager.getInstance().isAnswering(player) ? ChatType.PETITION_GM : ChatType.PETITION_PLAYER;
        }

        if ((chatType == ChatType.WHISPER)
                && (target != null)
                && (target.length() > CharacterService.MAX_NAME_LENGTH)) {
            player.getPort().emit(MessageShown.of(MessageKey.PLAYER_NOT_ONLINE));
            return;
        }

        if (!player.isGM()
                && !LIMITED_BY_THEIR_CHANNEL.contains(chatType)
                && !player.getClient()
                        .getFloodProtectors()
                        .admits(chatType == ChatType.BATTLEFIELD ? PacketLimit.CHAT : PacketLimit.GROUP_CHAT)) {
            player.getPort().emit(MessageShown.of(MessageKey.CHAT_INPUT_SPAM_BAN));
            return;
        }

        if (GeneralConfig.LOG_CHAT) {
            if (chatType == ChatType.WHISPER) {
                CHAT_LOG.info("{} [{} to {}] {}", chatType.name(), player, target, text);
            } else {
                CHAT_LOG.info("{} [{}] {}", chatType.name(), player, text);
            }
        }

        if (itemLink && !publishLinkedItems(player, text)) {
            return;
        }

        if (GeneralConfig.USE_SAY_FILTER) {
            text = filtered(text);
        }

        if (chatType == ChatType.WHISPER) {
            whispers.say(player, target, text);
        } else {
            channels.say(player, chatType, text);
        }
    }

    private static boolean isDotCommand(Player player, String text) {
        final CommandLine command = text.startsWith(".") ? CommandLine.parse(text.substring(1)) : null;
        final IVoicedCommandHandler handler =
                command == null ? null : VoicedCommandHandler.getInstance().getHandler(command.name());
        if (handler == null) {
            return false;
        }

        handler.onCommand(command.name(), player, command.rest());
        return true;
    }

    private static boolean isWalkerCommand(String text) {
        for (String command : WALKER_COMMANDS) {
            if (text.startsWith(command)) {
                return true;
            }
        }
        return false;
    }

    private static String filtered(String text) {
        String filteredText = text;
        for (String pattern : ServerConfig.FILTER_LIST) {
            filteredText = filteredText.replaceAll("(?i)" + pattern, GeneralConfig.CHAT_FILTER_CHARS);
        }
        return filteredText;
    }

    /** Publishes every item the text links; a link to an item the player does not own refuses the whole line. */
    private static boolean publishLinkedItems(Player owner, String text) {
        int linkStart = -1;
        while ((linkStart = text.indexOf(ITEM_LINK, linkStart)) > -1) {
            int pos = text.indexOf("ID=", linkStart);
            if (pos == -1) {
                return false;
            }

            pos += 3;
            final int digits = pos;
            while ((pos < text.length()) && Character.isDigit(text.charAt(pos))) {
                pos++;
            }
            final long parsed = (pos == digits) || ((pos - digits) > 10) ? -1 : Long.parseLong(text, digits, pos, 10);
            if ((parsed < 0) || (parsed > Integer.MAX_VALUE)) {
                return false;
            }
            final int id = (int) parsed;
            final WorldObject item = World.findObject(id);
            if (!(item instanceof Item linked)) {
                return false;
            }
            if (owner.getInventory().getItemByObjectId(id) == null) {
                log.info("{} trying publish item which does not own! ID:{}", owner.getClient(), id);
                return false;
            }
            linked.publish();

            linkStart = text.indexOf(ITEM_LINK, pos) + 1;
            if (linkStart == 0) {
                log.info("{} sent invalid publish item msg! ID:{}", owner.getClient(), id);
                return false;
            }
        }
        return true;
    }
}
