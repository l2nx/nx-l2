/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.codec;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;

/**
 * Lineage 2 frame: a little-endian 2-byte length that counts itself, then the payload.
 */
public final class Frames {
    public static final int HEADER = 2;
    public static final int MAX_LENGTH = 0xFFFF;

    @FunctionalInterface
    public interface Payload {
        /** @return {@code false} when there is nothing to send */
        boolean write(ByteBuf frame);
    }

    private Frames() {}

    public static ByteBuf allocate(ByteBufAllocator alloc, int payloadHint) {
        return alloc.buffer(HEADER + payloadHint).writeZero(HEADER);
    }

    /** @return the frame the caller owns, {@code null} when the payload has nothing to send; released on throw */
    public static ByteBuf write(ByteBufAllocator alloc, int payloadHint, Payload payload) {
        final ByteBuf frame = allocate(alloc, payloadHint);
        final boolean written;
        try {
            written = payload.write(frame);
        } catch (RuntimeException e) {
            frame.release();
            throw e;
        }
        if (!written) {
            frame.release();
            return null;
        }
        return frame;
    }

    /**
     * @throws IllegalArgumentException when the frame has no header room or would exceed the length field
     */
    public static int sealedLength(ByteBuf frame, FrameCipher cipher) {
        final int payload = frame.readableBytes() - HEADER;
        if (payload < 0) {
            throw new IllegalArgumentException("Frame of " + frame.readableBytes() + " bytes has no header room");
        }
        final int length = HEADER + cipher.encryptedLength(payload);
        if (length > MAX_LENGTH) {
            throw new IllegalArgumentException("Frame of " + length + " bytes exceeds the length field");
        }
        return length;
    }

    /**
     * Encrypts the payload in place and writes the length. The frame must not be {@link #isShared shared}; it is left
     * untouched when it throws.
     */
    public static void seal(ByteBuf frame, FrameCipher cipher) {
        final int sealedLength = sealedLength(frame, cipher);
        final int start = frame.readerIndex();
        final int payload = frame.readableBytes() - HEADER;
        frame.ensureWritable(sealedLength - frame.readableBytes());
        cipher.encrypt(frame, start + HEADER, payload);
        frame.writerIndex(start + sealedLength);
        frame.setShortLE(start, sealedLength);
    }

    /**
     * A plain duplicate shares the reference count of its root, so every holder sees the others; a pooled
     * {@code retainedDuplicate()} keeps its own count and hides them.
     */
    public static ByteBuf share(ByteBuf frame) {
        return frame.duplicate().retain();
    }

    /**
     * True while another holder can still read this content. The whole unwrap chain is checked: a leak-aware wrapper
     * adds a level between a pooled derived buffer and its root.
     */
    public static boolean isShared(ByteBuf frame) {
        for (ByteBuf level = frame; level != null; level = level.unwrap()) {
            if (level.refCnt() > 1) {
                return true;
            }
        }
        return false;
    }
}
