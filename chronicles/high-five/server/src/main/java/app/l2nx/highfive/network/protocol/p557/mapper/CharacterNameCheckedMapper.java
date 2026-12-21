/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.character.view.CharacterNameChecked;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.protocol.game.p557.wire.SExCheckCharName;
import org.springframework.stereotype.Component;

@Component
public final class CharacterNameCheckedMapper implements OutboundMapper<CharacterNameChecked> {
    @Override
    public Class<CharacterNameChecked> eventType() {
        return CharacterNameChecked.class;
    }

    @Override
    public Object map(CharacterNameChecked event, GameClient viewer) {
        return new SExCheckCharName(
                event.refusal() == null ? SExCheckCharName.FREE : CreateFailures.reason(event.refusal()));
    }
}
