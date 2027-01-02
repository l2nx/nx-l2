/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import app.l2nx.protocol.game.p557.OptionalText;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import java.util.Set;
import lombok.Builder;

/**
 * @param speaker {@code null} for none
 * @param whisper {@code null} unless a player whispers to a player
 */
@Builder(toBuilder = true)
public record SSay2(int speakerId, int channel, String speaker, String text, Whisper whisper) implements WirePacket {
    private static final int NO_STRING = -1;
    // Castle, rank and other marks of the speaker, none of them sent. A client that reads fewer ignores the rest.
    private static final int TAIL = 11;
    /** These two have a mark more. */
    private static final Set<Integer> CLAN_CHANNELS = Set.of(4, 9);

    public SSay2 {
        OptionalText.requireNotEmpty(speaker, "speaker");
        Objects.requireNonNull(text, "text");
    }

    /** @param level not sent for a game master */
    @Builder(toBuilder = true)
    public record Whisper(boolean friend, boolean sameClan, boolean sameAlliance, boolean gameMaster, int level) {
        private static final int FRIEND = 0x01;
        private static final int CLAN = 0x02;
        private static final int ALLIANCE = 0x08;
        private static final int GAME_MASTER = 0x10;

        private int mask() {
            return (friend ? FRIEND : 0)
                    | (sameClan ? CLAN : 0)
                    | (sameAlliance ? ALLIANCE : 0)
                    | (gameMaster ? GAME_MASTER : 0);
        }
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x4A);
        out.writeIntLE(speakerId);
        out.writeIntLE(channel);
        Wire.writeString(out, speaker);
        out.writeIntLE(NO_STRING);
        Wire.writeString(out, text);
        if (whisper != null) {
            out.writeByte(whisper.mask());
            if (!whisper.gameMaster()) {
                out.writeByte(whisper.level());
            }
        }
        out.writeZero(CLAN_CHANNELS.contains(channel) ? TAIL + 1 : TAIL);
    }
}
