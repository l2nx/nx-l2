/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import app.l2nx.codec.Bodies;
import app.l2nx.codec.PacketDecodeException;
import app.l2nx.codec.Wire;
import app.l2nx.protocol.game.p557.OptionalText;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import lombok.Builder;

/**
 * The name of a clan the client knows only by its id, from a character in sight or its own.
 *
 * @param allianceName {@code null} when the clan is in no alliance
 */
@Builder(toBuilder = true)
public record PledgeInfo(int serverId, int clanId, String clanName, String allianceName) implements GameServerPacket {
    public PledgeInfo {
        Objects.requireNonNull(clanName, "clanName");
        OptionalText.requireNotEmpty(clanName, "clanName");
        OptionalText.requireNotEmpty(allianceName, "allianceName");
    }

    public static PledgeInfo read(ByteBuf body) {
        return Bodies.parse(
                "PledgeInfo",
                body,
                in -> PledgeInfo.builder()
                        .serverId(in.readIntLE())
                        .clanId(in.readIntLE())
                        .clanName(clanName(in))
                        .allianceName(OptionalText.read(in))
                        .build());
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(GameServerOpcode.PLEDGE_INFO.opcode());
        out.writeIntLE(serverId);
        out.writeIntLE(clanId);
        Wire.writeString(out, clanName);
        Wire.writeString(out, allianceName);
    }

    private static String clanName(ByteBuf in) {
        final String name = OptionalText.read(in);
        if (name == null) {
            throw new PacketDecodeException("PledgeInfo has no clan name");
        }
        return name;
    }
}
