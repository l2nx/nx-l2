/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.character.CharacterNames;
import app.l2nx.highfive.character.CreateFailure;
import app.l2nx.highfive.character.view.CharacterNameChecked;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

/** The answer is a hint for the creation screen: creation checks the name again. */
@Component
class CheckCharacterNameHandler implements ContextCommandHandler<GameClient, CheckCharacterName> {
    @Override
    public ContextResolver<GameClient> context() {
        return GameContexts.LOBBY;
    }

    @Override
    public void handle(GameClient client, CheckCharacterName command) {
        client.port().emit(new CharacterNameChecked(refusal(command.name())));
    }

    private static CreateFailure refusal(String name) {
        final CreateFailure invalid = CharacterNames.refusal(name);
        if (invalid != null) {
            return invalid;
        }
        return CharInfoTable.getInstance().doesCharNameExist(name) ? CreateFailure.NAME_ALREADY_EXISTS : null;
    }
}
