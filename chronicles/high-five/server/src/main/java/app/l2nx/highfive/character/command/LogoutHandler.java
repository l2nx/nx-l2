/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.character.CharacterService;
import app.l2nx.highfive.character.LeaveRefusal;
import app.l2nx.highfive.character.view.WorldLeft;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.npcservice.RefusalLog;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.session.GameContexts;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class LogoutHandler implements ContextCommandHandler<GameClient, Logout> {
    private final CharacterService characters;

    @Override
    public ContextResolver<GameClient> context() {
        return GameContexts.ACCOUNT;
    }

    @Override
    public void handle(GameClient client, Logout command) {
        MassWork.run(Kind.PLAYER, () -> logOut(client));
    }

    private void logOut(GameClient client) {
        final Player player = client.getPlayer();
        if (player == null) {
            client.disconnect();
            return;
        }
        // A half-loaded character must not run the logout.
        if (!player.hasEnteredWorld()) {
            RefusalLog.note(player, LeaveRefusal.STILL_ENTERS, "leaving the world");
            player.getPort().emit(ActionCancelled.INSTANCE);
            return;
        }

        if (!player.canLogout()) {
            player.getPort().emit(ActionCancelled.INSTANCE);
            return;
        }

        characters.endActivities(player);
        if (!characters.enteredOfflineMode(player)) {
            Disconnection.of(client, player).storeAndCloseWith(WorldLeft.INSTANCE);
        }
    }
}
