/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html;

import java.util.List;
import java.util.OptionalInt;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.StringUtils;

/**
 * A command as a player's text gives it: a dialog link, a dot command of the chat, an admin command. Nothing here throws
 * on what a client may send.
 *
 * @param rest what follows the name, as typed; {@code null} when nothing does
 */
public record CommandLine(String name, String rest) {
    /** @return {@code null} for a blank text */
    public static CommandLine parse(String text) {
        final String[] parts = StringUtils.split(StringUtils.strip(text), null, 2);
        return parts.length == 0 ? null : new CommandLine(parts[0], ArrayUtils.get(parts, 1));
    }

    /** The words of {@link #rest()}. */
    public List<String> arguments() {
        return rest == null ? List.of() : List.of(StringUtils.split(rest));
    }

    /** Empty when there is no such argument or it is not a whole number of 32 bits. */
    public OptionalInt number(int index) {
        final List<String> arguments = arguments();
        if (index >= arguments.size()) {
            return OptionalInt.empty();
        }
        try {
            return OptionalInt.of(Integer.parseInt(arguments.get(index)));
        } catch (NumberFormatException e) {
            return OptionalInt.empty();
        }
    }
}
