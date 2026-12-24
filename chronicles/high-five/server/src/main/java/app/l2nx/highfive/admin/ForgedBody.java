/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.admin;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

/** The bytes of a packet a game master puts together, field by field. */
public final class ForgedBody {
    /** Far more than any test needs, and far less than a frame can hold. */
    private static final int MOST_BYTES = 8_192;

    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();

    /**
     * @param type {@code c}, {@code h}, {@code d} and {@code q} for a number of 1, 2, 4 and 8 bytes, {@code f} for one with
     *     a point, {@code s} for a text, {@code b} or {@code x} for bytes in hex
     * @param value {@code null} for an empty text, no other field has one
     * @throws IllegalArgumentException for an unknown type, a value that is not of it, or when the packet gets too long
     */
    public void put(char type, String value) {
        if ((value == null) && (Character.toLowerCase(type) != 's')) {
            throw new IllegalArgumentException("Only a text may be empty, not a field of the type " + type);
        }
        final byte[] field = switch (Character.toLowerCase(type)) {
            case 'c' -> number(value, Byte.BYTES);
            case 'h' -> number(value, Short.BYTES);
            case 'd' -> number(value, Integer.BYTES);
            case 'q' -> number(value, Long.BYTES);
            case 'f' ->
                buffer(Double.BYTES).putDouble(Double.parseDouble(value)).array();
            case 's' -> ((value == null ? "" : value) + '\0').getBytes(StandardCharsets.UTF_16LE);
            case 'b', 'x' -> HexFormat.of().parseHex(value);
            default -> throw new IllegalArgumentException("No field is of the type " + type);
        };
        if (bytes.size() + field.length > MOST_BYTES) {
            throw new IllegalArgumentException("A packet has " + MOST_BYTES + " bytes at most");
        }
        bytes.writeBytes(field);
    }

    public byte[] toBytes() {
        return bytes.toByteArray();
    }

    private static byte[] number(String value, int size) {
        final long number = Long.decode(value);
        final int bits = size * Byte.SIZE;
        // With or without a sign, whichever the game master has in mind.
        if ((size < Long.BYTES) && ((number < -(1L << (bits - 1))) || (number >= (1L << bits)))) {
            throw new IllegalArgumentException(value + " does not fit into " + size + " bytes");
        }
        final byte[] field = new byte[size];
        buffer(Long.BYTES).putLong(0, number).get(0, field);
        return field;
    }

    private static ByteBuffer buffer(int size) {
        return ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN);
    }
}
