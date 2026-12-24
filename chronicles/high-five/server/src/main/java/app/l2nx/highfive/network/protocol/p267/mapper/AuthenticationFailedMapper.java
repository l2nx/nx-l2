/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.login.view.AuthenticationFailed;
import app.l2nx.protocol.game.p267.serverpackets.GameServerPacket;
import app.l2nx.protocol.game.p267.serverpackets.SLoginResult;
import app.l2nx.protocol.game.p267.serverpackets.reason.LoginFailReason;
import org.springframework.stereotype.Component;

/** The login failure "system error, log in later", the only reason the game server sends. */
@Component
public final class AuthenticationFailedMapper implements SharedMapper<AuthenticationFailed> {
    private static final SLoginResult SYSTEM_ERROR_LOGIN_LATER =
            new SLoginResult(LoginFailReason.SYSTEM_ERROR_LOGIN_LATER);

    @Override
    public Class<AuthenticationFailed> eventType() {
        return AuthenticationFailed.class;
    }

    @Override
    public GameServerPacket map(AuthenticationFailed event) {
        return SYSTEM_ERROR_LOGIN_LATER;
    }

    @Override
    public int sizeHint() {
        return 5;
    }
}
