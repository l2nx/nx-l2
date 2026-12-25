/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.residence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ResidencePricesTest {
    private final ResidencePrices prices = ResidencePrices.getInstance();

    @Test
    void of_shouldTellWhatALevelCosts_andForHowLong() {
        final RentTerms actual = prices.of(ResidenceKind.CLAN_HALL, Rental.FRONT_PLATFORM);

        assertThat(actual.days()).isEqualTo(3);
        assertThat(actual.periodMillis()).isEqualTo(Duration.ofDays(3).toMillis());
        assertThat(actual.feeOf(1)).isEqualTo(1_300);
        assertThat(actual.feeOf(2)).isEqualTo(4_000);
    }

    @Test
    void levelsAt_shouldBeThoseOfTheGrade_theLowestFirst() {
        final RentTerms hp = prices.of(ResidenceKind.CLAN_HALL, Rental.HP);

        assertThat(IntStream.rangeClosed(0, 3).mapToObj(hp::levelsAt))
                .containsExactly(
                        List.of(20, 40, 220),
                        List.of(40, 100, 160),
                        List.of(80, 140, 200, 260),
                        List.of(80, 120, 180, 240, 300));
    }

    @Test
    void levelsAt_shouldBeAllOfThem_inAFortress() {
        assertThat(prices.of(ResidenceKind.FORTRESS, Rental.EXP).levelsAt(0)).containsExactly(45, 50);
    }

    @Test
    void ofUpgrade_shouldTellThePriceOfTheLevel() {
        assertThat(prices.ofUpgrade(CastlePart.INNER_DOOR, 5)).isEqualTo(1_000_000);
        assertThat(prices.ofUpgrade(CastlePart.TRAP, 4)).isEqualTo(6_000_000);
    }

    @Test
    void unknownLevel_shouldBeNamed() {
        final RentTerms hp = prices.of(ResidenceKind.CASTLE, Rental.HP);

        assertThatThrownBy(() -> hp.feeOf(20)).hasMessage("There is no level 20 of HP of a CASTLE");
        assertThatThrownBy(() -> prices.ofUpgrade(CastlePart.WALL, 4)).hasMessage("There is no level 4 of WALL");
        assertThatThrownBy(() -> prices.of(ResidenceKind.CASTLE, Rental.CURTAINS))
                .hasMessage("A CASTLE has no CURTAINS");
    }

    @ParameterizedTest(name = "{1} instead of {0}")
    @CsvSource(
            delimiter = '|',
            value = {
                "<function name=\"MP\" days=\"7\"> | <function name=\"HP\" days=\"7\">",
                "<function name=\"MP\" days=\"7\"> | <function name=\"CURTAINS\" days=\"7\">",
                "<upgrade part=\"TRAP\"> | <upgrade part=\"WALL\">",
                "</castle> | </castel>"
            })
    void mistake_shouldStopTheStart_withTheFileAndTheLine(String right, String wrong, @TempDir Path folder)
            throws IOException {
        final String data = Files.readString(Path.of("data/ResidenceFunctions.xml"));
        assertThat(data).contains(right);
        final Path file = folder.resolve("ResidenceFunctions.xml");
        Files.writeString(
                file,
                data.replace(
                                "xsd/ResidenceFunctions.xsd",
                                Path.of("data/xsd/ResidenceFunctions.xsd")
                                        .toUri()
                                        .toString())
                        .replaceFirst(Pattern.quote(right), wrong));

        assertThatThrownBy(() -> new ResidencePrices().parseFile(file.toFile()))
                .hasMessageContaining("ResidenceFunctions.xml")
                .hasMessageContaining("line ");
    }
}
