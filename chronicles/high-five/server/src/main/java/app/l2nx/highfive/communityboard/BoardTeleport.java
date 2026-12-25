/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communityboard;

import app.l2nx.highfive.entity.Location;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Where the board takes a player.
 *
 * @param name as the links of its page have it
 */
public record BoardTeleport(String name, int x, int y, int z) {
    private static final Pattern WRITTEN = Pattern.compile("(\\w+) (-?\\d{1,9}) (-?\\d{1,9}) (-?\\d{1,9})");

    /** @param written {@code Giran 82698 148638 -3473}: the name, then x, y and z */
    public static BoardTeleport of(String written) {
        final Matcher parts = WRITTEN.matcher(written.trim());
        if (!parts.matches()) {
            throw new IllegalArgumentException(
                    "'" + written + "' names no place and its coordinates, as Giran 82698 148638 -3473 does");
        }
        return new BoardTeleport(
                parts.group(1),
                Integer.parseInt(parts.group(2)),
                Integer.parseInt(parts.group(3)),
                Integer.parseInt(parts.group(4)));
    }

    Location location() {
        return new Location(x, y, z);
    }
}
