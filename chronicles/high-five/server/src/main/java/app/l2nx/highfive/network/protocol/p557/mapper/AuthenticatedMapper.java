/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.login.view.Authenticated;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.protocol.game.p557.wire.SLoginResult;
import org.springframework.stereotype.Component;

@Component
public final class AuthenticatedMapper implements OutboundMapper<Authenticated> {
    @Override
    public Class<Authenticated> eventType() {
        return Authenticated.class;
    }

    @Override
    public Object map(Authenticated event, GameClient viewer) {
        return SLoginResult.SUCCESS;
    }
}
