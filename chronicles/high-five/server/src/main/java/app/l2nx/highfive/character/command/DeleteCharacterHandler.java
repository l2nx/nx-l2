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
import app.l2nx.highfive.character.CharacterService;
import app.l2nx.highfive.character.DeleteFailure;
import app.l2nx.highfive.character.view.CharacterDeleteFailed;
import app.l2nx.highfive.character.view.CharacterDeleted;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.security.SecondaryPasswordAuth;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class DeleteCharacterHandler implements ContextCommandHandler<GameClient, DeleteCharacter> {
    private static final int FIRST_SLOT = 0;

    private final CharacterService characters;

    @Override
    public ContextResolver<GameClient> context() {
        return GameContexts.LOBBY;
    }

    @Override
    public void handle(GameClient client, DeleteCharacter command) {
        if (!client.getFloodProtectors().admits(PacketLimit.COSTLY_READ)) {
            // Without an answer the client keeps waiting on the selection screen.
            characters.showCharacterList(client, FIRST_SLOT);
            return;
        }

        if (SecondaryPasswordAuth.askIfMissing(client)) {
            client.port().emit(new CharacterDeleteFailed(DeleteFailure.SECONDARY_PASSWORD_MISSING));
            return;
        }
        try {
            client.markToDeleteChar(command.slot(), answer -> answered(client, command, answer));
        } catch (RuntimeException e) {
            // The list must still be shown, or the client keeps waiting on the selection screen.
            log.warn("Character deletion failed for {}: {}", client, e.getMessage());
            characters.showCharacterList(client, FIRST_SLOT);
        }
    }

    private void answered(GameClient client, DeleteCharacter command, byte answer) {
        try {
            switch (answer) {
                case 0 -> client.port().emit(CharacterDeleted.INSTANCE);
                case 1 -> client.port().emit(new CharacterDeleteFailed(DeleteFailure.CLAN_MEMBER));
                case 2 -> client.port().emit(new CharacterDeleteFailed(DeleteFailure.CLAN_LEADER));
                case 3 -> client.port().emit(new CharacterDeleteFailed(DeleteFailure.LOADED));
                default -> {}
            }
        } catch (RuntimeException e) {
            log.warn("Character deletion answer failed for {}: {}", client, e.getMessage());
        }

        characters.showCharacterList(client, FIRST_SLOT);
    }
}
