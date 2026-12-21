/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.character.view.CharacterCreateFailed;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.protocol.game.p557.wire.SCharacterCreateFail;
import org.springframework.stereotype.Component;

@Component
public final class CharacterCreateFailedMapper implements OutboundMapper<CharacterCreateFailed> {
    @Override
    public Class<CharacterCreateFailed> eventType() {
        return CharacterCreateFailed.class;
    }

    @Override
    public Object map(CharacterCreateFailed event, GameClient viewer) {
        return new SCharacterCreateFail(CreateFailures.reason(event.reason()));
    }
}
