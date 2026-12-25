/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ClanLevelsTest {
    private static final Path PAGE = Path.of("data/scripts/village_master/ClanMaster/9000-03.htm");

    private final ClanLevels levels = ClanLevels.getInstance();

    @Test
    void prices_shouldHaveEveryLevelUpToTheHighest() {
        assertThat(levels.prices().keySet())
                .containsExactlyElementsOf(IntStream.rangeClosed(1, 11).boxed().toList());
        assertThat(levels.priceOf(12)).isNull();
    }

    @Test
    void page_shouldTellThePlayersWhatTheTableAsksFor() throws IOException {
        final List<String> page = Files.readAllLines(PAGE);

        assertThat(levels.prices()).allSatisfy((level, price) -> {
            final String line = page.stream()
                    .filter(each -> each.startsWith("Level " + level + " - "))
                    .findFirst()
                    .orElseThrow();
            for (long number : List.of(
                    (long) price.sp(),
                    (long) price.reputation(),
                    (long) price.members(),
                    price.item() == null ? 1 : price.item().getCount())) {
                if (number > 1) {
                    assertThat(line).contains(String.format(Locale.ROOT, "%,d", number));
                }
            }
            assertThat(line.contains("Territory Owner")).isEqualTo(price.territory());
        });
    }

    @ParameterizedTest(name = "{1} instead of {0}")
    @CsvSource(
            delimiter = '|',
            value = {
                "<level value=\"7\" | <level value=\"6\"",
                "<level value=\"7\" | <level value=\"12\"",
                "members=\"50\" | members=\"many\"",
                "</list> | </lost>"
            })
    void mistake_shouldStopTheStart_withTheFileAndTheLine(String right, String wrong, @TempDir Path folder)
            throws IOException {
        final String data = Files.readString(Path.of("data/ClanLevels.xml"));
        assertThat(data).contains(right);
        final Path file = folder.resolve("ClanLevels.xml");
        Files.writeString(
                file,
                data.replace(
                                "xsd/ClanLevels.xsd",
                                Path.of("data/xsd/ClanLevels.xsd").toUri().toString())
                        .replaceFirst(Pattern.quote(right), wrong));

        assertThatThrownBy(() -> new ClanLevels().parseFile(file.toFile()))
                .hasMessageContaining("ClanLevels.xml")
                .hasMessageContaining("line ");
    }
}
