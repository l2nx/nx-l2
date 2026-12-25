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
package app.l2nx.highfive.scripts.handlers.chat.commands.voiced;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.autoplay.AutoPlayers;
import app.l2nx.highfive.character.OfflinePlays;
import app.l2nx.highfive.chat.ChatService;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.view.ScreenTextShown;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.handler.IVoicedCommandHandler;
import app.l2nx.highfive.managers.Premiums;
import app.l2nx.highfive.mechanics.events.Containers;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerLogin;
import app.l2nx.highfive.mechanics.events.listeners.ConsumerEventListener;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.question.Question;
import app.l2nx.highfive.question.Questions;
import java.time.Duration;
import java.util.function.Consumer;

/**
 * @author Mobius
 */
public class OfflinePlay implements IVoicedCommandHandler {
    private static final String[] VOICED_COMMANDS = {"offlineplay"};

    private static final Consumer<OnPlayerLogin> ON_PLAYER_LOGIN = event -> {
        if (GameSettings.OFFLINE_PLAY.get().enabled()
                && GameSettings.OFFLINE_PLAY.get().greeting() != null) {
            ChatService.notice(
                    event.player(),
                    ChatType.ANNOUNCEMENT,
                    "OfflinePlay",
                    GameSettings.OFFLINE_PLAY.get().greeting());
        }
    };

    public OfflinePlay() {
        Containers.Players()
                .addListener(new ConsumerEventListener(
                        Containers.Players(), EventType.ON_PLAYER_LOGIN, ON_PLAYER_LOGIN, this));
    }

    @Override
    public boolean onCommand(String command, Player player, String target) {
        if (command.equals("offlineplay") && GameSettings.OFFLINE_PLAY.get().enabled()) {
            if (!mayLeave(player)) {
                return false;
            }

            Questions.ask(
                    player,
                    Question.inWords("Do you wish to exit and continue auto play?")
                            .asker(OfflinePlay.class)
                            .answered(yes -> {
                                if (yes) {
                                    leave(player);
                                }
                            })
                            .build());
        }

        return true;
    }

    private static boolean mayLeave(Player player) {
        if (GameSettings.OFFLINE_PLAY.get().premiumOnly() && !Premiums.isOn(player)) {
            player.tell(ScreenTextShown.of(ServerText.PREMIUM_ONLY_COMMAND, Duration.ofSeconds(5)));
            player.tell(ServerText.PREMIUM_ONLY_COMMAND);
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }

        if (!AutoPlayers.isPlaying(player)) {
            player.tell(ScreenTextShown.of(ServerText.AUTO_PLAY_NEEDED_TO_EXIT, Duration.ofSeconds(5)));
            player.tell(ServerText.AUTO_PLAY_NEEDED_TO_EXIT);
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }

        if (Vehicle.isAboard(player) || player.isInsideZone(ZoneId.PEACE)) {
            player.tell(ScreenTextShown.of(ServerText.CANNOT_LOG_OUT_HERE, Duration.ofSeconds(5)));
            player.tell(MessageKey.YOU_MAY_NOT_LOG_OUT_FROM_THIS_LOCATION);
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }

        if (EventPlayers.isRegistered(player)) {
            player.tell(ScreenTextShown.of(ServerText.CANNOT_USE_COMMAND_IN_EVENT, Duration.ofSeconds(5)));
            player.tell(ServerText.CANNOT_USE_COMMAND_IN_EVENT);
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }
        return true;
    }

    private static void leave(Player player) {
        if (!GameSettings.OFFLINE_PLAY.get().enabled() || !mayLeave(player)) {
            return;
        }

        if (OlympiadManager.getInstance().isRegistered(player)) {
            OlympiadManager.getInstance().unRegisterNoble(player);
        }
        OfflinePlays.leave(player);
    }

    @Override
    public String[] getCommandList() {
        return VOICED_COMMANDS;
    }
}
