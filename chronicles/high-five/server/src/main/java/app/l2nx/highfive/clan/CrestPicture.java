/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import app.l2nx.highfive.entity.clan.enums.CrestType;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * The picture of a crest as the clients draw it: a DDS texture of a fixed size, compressed by DXT1, without mipmaps. Its
 * header is always the same, so the server writes it and takes only the blocks of colours from an upload.
 */
public final class CrestPicture {
    private static final int HEADER_BYTES = 128;
    private static final int SIGNATURE = 0x20534444;
    private static final int HEADER_SIZE = 124;
    /** Sides, pixel format and the size of the blocks are given. */
    private static final int FLAGS = 0x81007;

    private static final int PIXEL_FORMAT_SIZE = 32;
    private static final int COMPRESSED = 0x4;
    private static final int DXT1 = 0x31545844;

    private static final int HEIGHT_AT = 12;
    private static final int WIDTH_AT = 16;
    private static final int COMPRESSION_AT = 84;

    private CrestPicture() {}

    /** @return the picture to store and to show, {@code null} when this is no picture of a crest of the type */
    public static byte[] of(CrestType type, byte[] uploaded) {
        final int blockBytes = (type.getWidth() * type.getHeight()) / 2;
        if (uploaded.length != (HEADER_BYTES + blockBytes)) {
            return null;
        }
        final ByteBuffer from = ByteBuffer.wrap(uploaded).order(ByteOrder.LITTLE_ENDIAN);
        if ((from.getInt(0) != SIGNATURE)
                || (from.getInt(HEIGHT_AT) != type.getHeight())
                || (from.getInt(WIDTH_AT) != type.getWidth())
                || (from.getInt(COMPRESSION_AT) != DXT1)) {
            return null;
        }
        final ByteBuffer picture = ByteBuffer.allocate(uploaded.length).order(ByteOrder.LITTLE_ENDIAN);
        picture.putInt(SIGNATURE)
                .putInt(HEADER_SIZE)
                .putInt(FLAGS)
                .putInt(type.getHeight())
                .putInt(type.getWidth())
                .putInt(blockBytes);
        picture.position(COMPRESSION_AT - (2 * Integer.BYTES));
        picture.putInt(PIXEL_FORMAT_SIZE).putInt(COMPRESSED).putInt(DXT1);
        picture.put(HEADER_BYTES, uploaded, HEADER_BYTES, blockBytes);
        return picture.array();
    }
}
