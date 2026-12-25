/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.character.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.character.CharacterService;
import app.l2nx.highfive.character.LeaveRefusal;
import app.l2nx.highfive.character.view.RestartAnswered;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.mechanics.sevensigns.SevenSignsFestival;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.npcservice.RefusalLog;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.trade.PrivateStores;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class RestartHandler implements ContextCommandHandler<Player, Restart> {
    private final CharacterService characters;

    @Override
    public ContextResolver<Player> context() {
        // Of one who is not in the world yet too, or the client would get no answer.
        return GameContexts.CHARACTER;
    }

    @Override
    public void handle(Player player, Restart command) {
        if (!player.hasEnteredWorld()) {
            // At once: the entry asked for right behind it would overtake one that waits.
            refuse(player, LeaveRefusal.STILL_ENTERS);
            return;
        }
        MassWork.run(Kind.PLAYER, () -> {
            // Asked twice, or the connection was lost before its turn.
            if (player.getClient() == null) {
                log.debug("{} has no client any more when its way back to the characters has its turn", player);
                return;
            }
            restart(player);
        });
    }

    private void restart(Player player) {
        if (PlayerClasses.of(player).isChanging()) {
            refuse(player, LeaveRefusal.CHANGES_CLASS);
            return;
        }

        if (PrivateStores.isOpen(player)) {
            RefusalLog.note(player, LeaveRefusal.TRADES, "the way back to the characters");
            player.tell(ServerText.CANNOT_RESTART_WHILE_TRADING);
            player.getPort().emit(RestartAnswered.REFUSED);
            return;
        }

        if (AttackStanceTaskManager.getInstance().hasAttackStanceTask(player)
                && !(player.isGM() && GameSettings.ADMIN.get().leavingFights())) {
            player.getPort().emit(MessageShown.of(MessageKey.CANNOT_RESTART_IN_COMBAT));
            refuse(player, LeaveRefusal.IN_COMBAT);
            return;
        }

        if (player.isFestivalParticipant()) {
            if (SevenSignsFestival.getInstance().isFestivalInitialized()) {
                player.tell(ServerText.CANNOT_RESTART_IN_FESTIVAL);
                refuse(player, LeaveRefusal.IN_FESTIVAL);
                return;
            }

            final Party playerParty = player.getParty();
            if (playerParty != null) {
                playerParty.tell(ServerTextShown.builder(ServerText.REMOVED_FROM_UPCOMING_FESTIVAL)
                        .player(player.getName())
                        .build());
            }
        }

        if (!player.canLogout()) {
            refuse(player);
            return;
        }

        final GameClient client = player.getClient();
        characters.endActivities(player);
        if (characters.enteredOfflineMode(player)) {
            return;
        }

        Disconnection.of(client, player).storeAndDelete();
        // Until then the others still tell this client what they do, and nothing of the world belongs into the list of
        // characters.
        player.clientView().whenLeft(() -> {
            // The disconnection unbinds the player from the client, so the answer goes through the client's own port.
            client.port().emit(RestartAnswered.ACCEPTED);
            characters.showCharacterList(client);
        });
    }

    private static void refuse(Player player, LeaveRefusal reason) {
        RefusalLog.note(player, reason, "the way back to the characters");
        refuse(player);
    }

    private static void refuse(Player player) {
        player.getPort().emit(RestartAnswered.REFUSED);
        player.getPort().emit(ActionCancelled.INSTANCE);
    }
}
