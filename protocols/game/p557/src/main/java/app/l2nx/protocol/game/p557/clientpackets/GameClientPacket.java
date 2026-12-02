/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import io.netty.buffer.ByteBuf;

/** Encodes its opcode and body; the frame header in front of it is the caller's. */
public sealed interface GameClientPacket
        permits Appearing,
                AuthLogin,
                CharacterSelect,
                EnterWorld,
                ExAutoPlaySetting,
                Logout,
                NetPing,
                ProtocolVersion,
                RequestRestartPoint {
    void encode(ByteBuf out);
}
