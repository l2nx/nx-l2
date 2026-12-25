/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;

/** The label of a server in the list of the client, which takes several as the bits of one number. */
@RequiredArgsConstructor
public enum ServerType {
    NORMAL(0x01),
    RELAX(0x02),
    TEST(0x04),
    NO_LABEL(0x08),
    RESTRICTED(0x10),
    EVENT(0x20),
    FREE(0x40);

    private final int bit;

    public static int bits(Collection<ServerType> types) {
        return types.stream().mapToInt(type -> type.bit).reduce(0, (one, other) -> one | other);
    }

    /** As a game master types them, such as {@code nolabel}. A word that is no type is left out. */
    public static List<ServerType> named(String... words) {
        return Arrays.stream(values())
                .filter(type -> Arrays.stream(words)
                        .anyMatch(word -> type.name().replace("_", "").equalsIgnoreCase(word.trim())))
                .toList();
    }
}
