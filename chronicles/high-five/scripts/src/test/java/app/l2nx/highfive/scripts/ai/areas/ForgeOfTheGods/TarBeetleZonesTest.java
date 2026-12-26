/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.ForgeOfTheGods;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.logging.RecordedLogs;
import ch.qos.logback.classic.spi.ILoggingEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TarBeetleZonesTest {
    @TempDir
    private Path folder;

    @ParameterizedTest(name = "{1}")
    @CsvSource(
            quoteCharacter = '\'',
            value = {
                "'<zone maxZ=\"-5676\"><point x=\"3\" y=\"4\" /></zone>', zone 2 of spawnZone 1 has no minZ",
                "'<zone minZ=\"-5876\" maxZ=\"-5676\"><point y=\"4\" /></zone>', point 1 of zone 2 of spawnZone 1 has no x"
            })
    void parseFile_shouldNameTheFileThePlaceAndTheNumber_whenARequiredNumberIsMissing(String zone, String expected)
            throws IOException {
        final Path file = Files.writeString(folder.resolve("tar_beetle.xml"), """
            <list><spawnZone maxNpcCount="4">
                <zone minZ="-5565" maxZ="-5365"><point x="1" y="2" /></zone>
                %s
            </spawnZone></list>
            """.formatted(zone));

        try (RecordedLogs logs = RecordedLogs.of(TarBeetleZones.class)) {
            new TarBeetleZones().parseFile(file.toFile());

            assertThat(logs.events())
                    .extracting(ILoggingEvent::getFormattedMessage)
                    .contains("Error parsing tar_beetle.xml: " + expected);
        }
    }
}
