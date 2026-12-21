/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.character.view.CharacterCreated;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.protocol.game.p557.wire.SCharacterCreateSuccess;
import org.springframework.stereotype.Component;

@Component
public final class CharacterCreatedMapper implements OutboundMapper<CharacterCreated> {
    @Override
    public Class<CharacterCreated> eventType() {
        return CharacterCreated.class;
    }

    @Override
    public Object map(CharacterCreated event, GameClient viewer) {
        return SCharacterCreateSuccess.INSTANCE;
    }
}
