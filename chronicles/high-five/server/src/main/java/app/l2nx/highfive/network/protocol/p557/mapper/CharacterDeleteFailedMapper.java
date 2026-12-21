/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.character.view.CharacterDeleteFailed;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.protocol.game.p557.wire.SCharacterDeleteFail;
import org.springframework.stereotype.Component;

@Component
public final class CharacterDeleteFailedMapper implements OutboundMapper<CharacterDeleteFailed> {
    @Override
    public Class<CharacterDeleteFailed> eventType() {
        return CharacterDeleteFailed.class;
    }

    @Override
    public Object map(CharacterDeleteFailed event, GameClient viewer) {
        return new SCharacterDeleteFail(
                switch (event.reason()) {
                    case CLAN_MEMBER -> SCharacterDeleteFail.CLAN_MEMBER;
                    case CLAN_LEADER -> SCharacterDeleteFail.CLAN_LEADER;
                    case LOADED, SECONDARY_PASSWORD_MISSING -> SCharacterDeleteFail.DELETION_FAILED;
                });
    }
}
