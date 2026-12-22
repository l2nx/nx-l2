/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import app.l2nx.highfive.message.DatapackMessages;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The datapack names messages by numbers, which only fail when a player meets them. */
class MessagesOfTheDatapackTest {
    private static final Pattern MESSAGE =
            Pattern.compile("\\b(?:msgId|sysMessageId|locId)=\"(\\d+)\"|name=\"(?:enter|leave)MsgId\" val=\"(\\d+)\"");

    @Test
    void everyNumber_shouldHaveAKey() throws IOException {
        final Set<Integer> numbers = new TreeSet<>();
        for (Path folder : List.of(Path.of("data"), Path.of("config"))) {
            try (Stream<Path> files = Files.walk(folder)) {
                for (Path file :
                        files.filter(path -> path.toString().endsWith(".xml")).toList()) {
                    MESSAGE.matcher(Files.readString(file, StandardCharsets.UTF_8))
                            .results()
                            .map(found -> found.group(1) == null ? found.group(2) : found.group(1))
                            .map(Integer::valueOf)
                            .filter(number -> number != 0)
                            .forEach(numbers::add);
                }
            }
        }

        assertThat(numbers)
                .isNotEmpty()
                .allSatisfy(number ->
                        assertThatCode(() -> DatapackMessages.key(number)).doesNotThrowAnyException());
    }
}
