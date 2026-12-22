/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import app.l2nx.highfive.entity.clan.enums.CrestType;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Crests as a client uploads them: the header is that of real ones. */
public final class CrestPictures {
    private CrestPictures() {}

    /** @return a black one */
    public static byte[] of(CrestType type) {
        final int blockBytes = (type.getWidth() * type.getHeight()) / 2;
        final ByteBuffer picture = ByteBuffer.allocate(128 + blockBytes).order(ByteOrder.LITTLE_ENDIAN);
        picture.putInt(0, 0x20534444)
                .putInt(4, 124)
                .putInt(8, 0x81007)
                .putInt(12, type.getHeight())
                .putInt(16, type.getWidth())
                .putInt(20, blockBytes)
                .putInt(76, 32)
                .putInt(80, 4)
                .putInt(84, 0x31545844);
        return picture.array();
    }
}
