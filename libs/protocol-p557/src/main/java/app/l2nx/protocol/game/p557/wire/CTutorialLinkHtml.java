/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import lombok.Builder;

/**
 * A link clicked in the tutorial window, or its close button.
 *
 * @param window meaning unknown, the kind of the window by the packet that opens it
 */
@Builder(toBuilder = true)
public record CTutorialLinkHtml(int window, String link) implements WirePacket {
    public static final int OPCODE = 0x85;

    private static final int MAX_LINK = 4_096;

    public CTutorialLinkHtml {
        Objects.requireNonNull(link, "link");
    }

    public static CTutorialLinkHtml decode(ByteBuf body) {
        return Bodies.parse(
                "CTutorialLinkHtml",
                body,
                in -> CTutorialLinkHtml.builder()
                        .window(in.readIntLE())
                        .link(Wire.readString(in, MAX_LINK))
                        .build());
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(window);
        Wire.writeString(out, link);
    }
}
