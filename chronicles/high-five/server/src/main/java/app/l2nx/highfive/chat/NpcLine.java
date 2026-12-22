/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import lombok.Builder;

/** What an NPC says or the screen shows: a text of the server, or a string the client shows in its own language. */
public sealed interface NpcLine {
    record Text(String text) implements NpcLine {}

    /** @param parameters fill {@code $s1}, {@code $s2} of the string in order */
    @Builder(toBuilder = true)
    record Localized(NpcStringId string, List<String> parameters) implements NpcLine {
        public Localized {
            parameters = List.copyOf(parameters);
        }
    }

    /** A {@code null} parameter is left out: many callers have one only for some of the strings they choose from. */
    static Localized localized(NpcStringId string, String... parameters) {
        return new Localized(
                string, Arrays.stream(parameters).filter(Objects::nonNull).toList());
    }
}
