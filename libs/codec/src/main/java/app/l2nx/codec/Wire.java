/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.codec;

import io.netty.buffer.ByteBuf;

/** Lineage 2 strings: UTF-16LE code units, terminated by a 0 unit or sized by a leading unit count. */
public final class Wire {
    private static final int MAX_SIZED = 0xFFFF;

    private Wire() {}

    public static String readString(ByteBuf buf) {
        return readString(buf, Integer.MAX_VALUE);
    }

    public static String readString(ByteBuf buf, int maxChars) {
        final StringBuilder text = new StringBuilder();
        while (buf.readableBytes() >= 2) {
            final char unit = (char) buf.readShortLE();
            if (unit == 0) {
                return text.toString();
            }
            if (text.length() == maxChars) {
                throw new PacketDecodeException("String longer than " + maxChars + " characters");
            }
            text.append(unit);
        }
        throw new PacketDecodeException("String without terminator");
    }

    /** Lenient: a frame that ends before the terminator yields the characters read so far. */
    public static String readStringToEnd(ByteBuf buf) {
        final StringBuilder text = new StringBuilder();
        while (buf.readableBytes() >= 2) {
            final char unit = (char) buf.readShortLE();
            if (unit == 0) {
                break;
            }
            text.append(unit);
        }
        return text.toString();
    }

    public static void writeString(ByteBuf buf, CharSequence text) {
        if (text != null) {
            for (int i = 0; i < text.length(); i++) {
                buf.writeShortLE(text.charAt(i));
            }
        }
        buf.writeShortLE(0);
    }

    public static String readSizedString(ByteBuf buf) {
        return readSizedString(buf, Integer.MAX_VALUE);
    }

    public static String readSizedString(ByteBuf buf, int maxChars) {
        final int length = buf.readUnsignedShortLE();
        if (length > (buf.readableBytes() / 2)) {
            throw new PacketDecodeException("String of " + length + " characters runs past the frame");
        }
        if (length > maxChars) {
            throw new PacketDecodeException("String longer than " + maxChars + " characters");
        }
        final StringBuilder text = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            text.append((char) buf.readShortLE());
        }
        return text.toString();
    }

    /** @throws IllegalArgumentException when the text has more units than the short count holds */
    public static void writeSizedString(ByteBuf buf, String text) {
        if (text.length() > MAX_SIZED) {
            throw new IllegalArgumentException("String of " + text.length() + " characters overflows its unit count");
        }
        buf.writeShortLE(text.length());
        for (int i = 0; i < text.length(); i++) {
            buf.writeShortLE(text.charAt(i));
        }
    }
}
