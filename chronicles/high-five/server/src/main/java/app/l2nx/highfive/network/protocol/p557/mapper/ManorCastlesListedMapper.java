/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.manor.view.ManorCastlesListed;
import app.l2nx.highfive.manor.view.ManorCastlesListed.Row;
import app.l2nx.protocol.game.p557.wire.SExSendManorList;
import org.springframework.stereotype.Component;

@Component
public final class ManorCastlesListedMapper implements OutboundMapper<ManorCastlesListed> {
    @Override
    public Class<ManorCastlesListed> eventType() {
        return ManorCastlesListed.class;
    }

    @Override
    public Object map(ManorCastlesListed event) {
        return new SExSendManorList(event.castles().stream().map(Row::castleId).toList());
    }
}
