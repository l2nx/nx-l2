/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557;

import app.l2nx.codec.Wire;
import io.netty.buffer.ByteBuf;

/** A text the wire sends empty when there is none, such as a title: {@code null} in the records. */
public final class OptionalText {
    private OptionalText() {}

    public static String requireNotEmpty(String text, String field) {
        if ((text != null) && text.isEmpty()) {
            throw new IllegalArgumentException(field + " is empty: null means none");
        }
        return text;
    }

    public static String read(ByteBuf in) {
        return emptyToNull(Wire.readString(in));
    }

    public static String read(ByteBuf in, int maxChars) {
        return emptyToNull(Wire.readString(in, maxChars));
    }

    public static String readSized(ByteBuf in) {
        return emptyToNull(Wire.readSizedString(in));
    }

    public static void writeSized(ByteBuf out, String text) {
        if (text == null) {
            out.writeShortLE(0);
        } else {
            Wire.writeSizedString(out, text);
        }
    }

    public static int units(String text) {
        return (text == null) ? 0 : text.length();
    }

    private static String emptyToNull(String text) {
        return text.isEmpty() ? null : text;
    }
}
