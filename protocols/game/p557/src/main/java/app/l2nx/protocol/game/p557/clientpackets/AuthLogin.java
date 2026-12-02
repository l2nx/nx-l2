/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.Bodies;
import app.l2nx.codec.PacketDecodeException;
import app.l2nx.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.Arrays;
import java.util.Objects;
import lombok.Builder;

/**
 * The HWID is always the last {@link #HWID_BYTES} bytes; some clients put up to 12 extra bytes before it, which
 * decode skips and encode does not send.
 */
@Builder(toBuilder = true)
public record AuthLogin(String login, int playOk2, int playOk1, int loginOk1, int loginOk2, int language, byte[] hwid)
        implements GameClientPacket {
    public static final int MAX_LOGIN = 64;
    public static final int HWID_BYTES = 32;

    public AuthLogin {
        Objects.requireNonNull(login, "login");
        Objects.requireNonNull(hwid, "hwid");
        if (hwid.length != HWID_BYTES) {
            throw new IllegalArgumentException("A HWID has " + HWID_BYTES + " bytes, not " + hwid.length);
        }
        hwid = hwid.clone();
    }

    public static AuthLogin decode(ByteBuf body) {
        return Bodies.parse("AuthLogin", body, in -> {
            final AuthLoginBuilder packet = AuthLogin.builder()
                    .login(Wire.readString(in, MAX_LOGIN))
                    .playOk2(in.readIntLE())
                    .playOk1(in.readIntLE())
                    .loginOk1(in.readIntLE())
                    .loginOk2(in.readIntLE())
                    .language(in.readIntLE());
            final int extension = in.readableBytes() - HWID_BYTES;
            if (extension < 0) {
                throw new PacketDecodeException("AuthLogin ends before its " + HWID_BYTES + "-byte HWID");
            }
            in.skipBytes(extension);
            final byte[] hwid = new byte[HWID_BYTES];
            in.readBytes(hwid);
            return packet.hwid(hwid).build();
        });
    }

    @Override
    public void encode(ByteBuf out) {
        out.writeByte(GameClientOpcode.AUTH_LOGIN.opcode());
        Wire.writeString(out, login);
        out.writeIntLE(playOk2);
        out.writeIntLE(playOk1);
        out.writeIntLE(loginOk1);
        out.writeIntLE(loginOk2);
        out.writeIntLE(language);
        out.writeBytes(hwid);
    }

    @Override
    public byte[] hwid() {
        return hwid.clone();
    }

    @Override
    public boolean equals(Object other) {
        return (other instanceof AuthLogin that)
                && login.equals(that.login)
                && (playOk2 == that.playOk2)
                && (playOk1 == that.playOk1)
                && (loginOk1 == that.loginOk1)
                && (loginOk2 == that.loginOk2)
                && (language == that.language)
                && Arrays.equals(hwid, that.hwid);
    }

    @Override
    public int hashCode() {
        return (31 * Objects.hash(login, playOk2, playOk1, loginOk1, loginOk2, language)) + Arrays.hashCode(hwid);
    }

    /** Prints neither the session key nor the HWID. */
    @Override
    public String toString() {
        return "AuthLogin[login=" + login + ", language=" + language + "]";
    }
}
