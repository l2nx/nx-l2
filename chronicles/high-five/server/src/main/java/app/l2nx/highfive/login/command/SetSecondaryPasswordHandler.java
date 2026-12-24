/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.login.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.data.xml.SecondaryAuthData;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.security.SecondaryPasswordAuth;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class SetSecondaryPasswordHandler implements ContextCommandHandler<GameClient, SetSecondaryPassword> {
    @Override
    public ContextResolver<GameClient> context() {
        return GameContexts.LOBBY;
    }

    @Override
    public void handle(GameClient client, SetSecondaryPassword command) {
        if (!SecondaryAuthData.getInstance().isEnabled()) {
            return;
        }
        final SecondaryPasswordAuth auth = client.getSecondaryAuth();
        final boolean first = command.current() == null;
        if (first && !auth.passwordExist()) {
            auth.savePassword(command.next());
        } else if (!first && auth.passwordExist()) {
            auth.changePassword(command.current(), command.next());
        }
    }
}
