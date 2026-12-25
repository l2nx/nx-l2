/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.events;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class EventPeriodsTest {
    private static final Path EVENTS = Path.of("../datapack/data/scripts/events");
    private static final Pattern PERIOD =
            Pattern.compile("(active|dropPeriod)=\"(\\d\\d \\d\\d \\d{4})-(\\d\\d \\d\\d \\d{4})\"");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MM yyyy", Locale.ROOT);

    /** Nothing would come of an event, or none of its drops. */
    @Test
    void periods_shouldNotEndBeforeTheyBegin() throws IOException {
        int periods = 0;
        try (DirectoryStream<Path> configs = Files.newDirectoryStream(EVENTS)) {
            for (Path event : configs) {
                final Path config = event.resolve("config.xml");
                if (!Files.exists(config)) {
                    continue;
                }
                final Matcher period = PERIOD.matcher(Files.readString(config));
                while (period.find()) {
                    periods++;
                    assertThat(LocalDate.parse(period.group(3), DATE))
                            .as("the end of %s of %s", period.group(1), event.getFileName())
                            .isAfterOrEqualTo(LocalDate.parse(period.group(2), DATE));
                }
            }
        }
        assertThat(periods).isPositive();
    }
}
