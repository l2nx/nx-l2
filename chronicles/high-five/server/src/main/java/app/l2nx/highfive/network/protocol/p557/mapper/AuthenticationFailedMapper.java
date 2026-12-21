/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.login.view.AuthenticationFailed;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.protocol.game.p557.wire.SLoginResult;
import org.springframework.stereotype.Component;

@Component
public final class AuthenticationFailedMapper implements OutboundMapper<AuthenticationFailed> {
    @Override
    public Class<AuthenticationFailed> eventType() {
        return AuthenticationFailed.class;
    }

    @Override
    public Object map(AuthenticationFailed event, GameClient viewer) {
        return SLoginResult.SYSTEM_ERROR_LOGIN_LATER;
    }
}
