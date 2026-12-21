/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.gslink.Logins;
import app.l2nx.highfive.login.command.Authenticate;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.session.SessionKey;
import app.l2nx.protocol.codec.PacketDecodeException;
import app.l2nx.protocol.game.p557.clientpackets.CLogin;
import io.netty.buffer.ByteBuf;

public final class LoginDecoders {
    private LoginDecoders() {}

    /** The hardware id is the client's own claim: it is not read. */
    public static Object login(ByteBuf frame, GameConnection connection) {
        final CLogin packet = CLogin.decode(frame);
        final String login = Logins.normalize(packet.login());
        if (login.isBlank()) {
            throw new PacketDecodeException("CLogin without a login");
        }
        return Authenticate.builder()
                .login(login)
                .key(SessionKey.builder()
                        .loginOk1(packet.loginOk1())
                        .loginOk2(packet.loginOk2())
                        .playOk1(packet.playOk1())
                        .playOk2(packet.playOk2())
                        .build())
                .build();
    }
}
