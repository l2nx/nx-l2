/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.EnergySeeds;

import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.joining;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.highfive.entity.Location;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class SeedPlacesTest {
    private static final List<Integer> ALL_ELEMENTS = List.of(18_678, 18_679, 18_680, 18_681, 18_682, 18_683);

    private final SeedPlaces places = new SeedPlaces();

    static Stream<Arguments> numbers() {
        return Stream.of(
                Arguments.of(
                        Seed.INFINITY,
                        Map.of(
                                List.of(18_678), 21L,
                                List.of(18_679), 25L,
                                List.of(18_680), 18L,
                                List.of(18_681), 19L,
                                List.of(18_682), 17L,
                                List.of(18_683), 16L,
                                List.of(32_542), 22L,
                                List.of(32_547), 1L)),
                Arguments.of(
                        Seed.DESTRUCTION,
                        Map.ofEntries(
                                Map.entry(List.of(18_678, 18_679), 8L),
                                Map.entry(List.of(18_679, 18_680), 8L),
                                Map.entry(List.of(18_680, 18_681), 4L),
                                Map.entry(List.of(18_681, 18_682), 16L),
                                Map.entry(List.of(18_682, 18_683), 4L),
                                Map.entry(List.of(18_683, 18_678), 16L),
                                Map.entry(List.of(18_678, 18_679, 18_680), 12L),
                                Map.entry(List.of(18_679, 18_680, 18_681), 8L),
                                Map.entry(List.of(18_680, 18_681, 18_682), 8L),
                                Map.entry(List.of(18_681, 18_682, 18_683), 8L),
                                Map.entry(List.of(18_682, 18_683, 18_678), 4L),
                                Map.entry(List.of(18_683, 18_678, 18_679), 4L),
                                Map.entry(List.of(32_602), 2L))),
                Arguments.of(Seed.BISTAKON, Map.of(ALL_ELEMENTS, 54L)),
                Arguments.of(Seed.REPTILIKON, Map.of(ALL_ELEMENTS, 66L)),
                Arguments.of(Seed.COKRAKON, Map.of(ALL_ELEMENTS, 79L)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("numbers")
    void seed_shouldHaveItsPlaces_byWhatStandsThere(Seed seed, Map<List<Integer>, Long> numbers) {
        assertThat(places.of(seed)).extracting(Place::seed).containsOnly(seed);
        assertThat(places.of(seed).stream().collect(groupingBy(Place::npcIds, counting())))
                .isEqualTo(numbers);
    }

    @Test
    void place_shouldBeKnownByANumberOfItsOwn() {
        assertThat(Arrays.stream(Seed.values()).flatMap(seed -> places.of(seed).stream()))
                .extracting(Place::number)
                .hasSize(440)
                .doesNotHaveDuplicates();
    }

    @ParameterizedTest(name = "{0}: {1} {2} {3}")
    @CsvSource({
        "DESTRUCTION, -251416, 217672, -12296, 18679 18680 and 18683 18678",
        "REPTILIKON, -185894, 178538, -15336, "
                + "18678 18679 18680 18681 18682 18683 and 18678 18679 18680 18681 18682 18683"
    })
    void twoOfThem_shouldBeAtTheSamePlace(Seed seed, int x, int y, int z, String whatStandsThere) {
        assertThat(places.of(seed).stream()
                        .filter(place -> place.where().equals(new Location(x, y, z)))
                        .map(SeedPlacesTest::npcsOf)
                        .collect(joining(" and ")))
                .isEqualTo(whatStandsThere);
    }

    private static String npcsOf(Place place) {
        return place.npcIds().stream().map(String::valueOf).collect(joining(" "));
    }

    @Test
    void stabilizedSeedsAndTheTumor_shouldLookTheirWay() {
        assertThat(places.of(Seed.INFINITY).stream()
                        .filter(place -> place.npcIds().getFirst() > 32_000)
                        .map(place -> "%s at %d %d %d looks %d"
                                .formatted(
                                        npcsOf(place),
                                        place.where().getX(),
                                        place.where().getY(),
                                        place.where().getZ(),
                                        place.where().getHeading())))
                .containsExactlyElementsOf("""
                    32542 at -179779 212540 -15520 looks 49151
                    32542 at -177028 211135 -15520 looks 36863
                    32542 at -176355 208043 -15520 looks 28672
                    32542 at -179284 205990 -15520 looks 16384
                    32542 at -182268 208218 -15520 looks 4096
                    32542 at -182069 211140 -15520 looks 61439
                    32542 at -179659 211061 -12784 looks 49151
                    32542 at -178418 211653 -12029 looks 49151
                    32542 at -178417 206558 -12032 looks 16384
                    32542 at -180911 206551 -12028 looks 16384
                    32542 at -180911 211652 -12028 looks 49151
                    32542 at -176036 210002 -11948 looks 36863
                    32542 at -176039 208203 -11948 looks 28672
                    32542 at -183288 208205 -11939 looks 4096
                    32542 at -183290 210004 -11939 looks 61439
                    32542 at -186327 208286 -9536 looks -16096
                    32542 at -184429 211155 -9536 looks -27768
                    32542 at -182811 213871 -9504 looks -16376
                    32542 at -180921 216789 -9536 looks -28008
                    32542 at -177264 217760 -9536 looks 0
                    32542 at -173727 218169 -9536 looks -16384
                    32542 at -187776 205696 -9536 looks 0
                    32547 at -179538 211313 -15488 looks 16384
                    """.lines().toList());
    }

    @Test
    void mistake_shouldStopTheStart_withTheNameOfTheFile(@TempDir Path folder) throws IOException {
        final Path file = folder.resolve("Broken.xml");
        Files.writeString(
                file, """
                <list xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:noNamespaceSchemaLocation="%s">
                    <seed name="NOWHERE"><group npcIds="18678"><place x="1" y="2" z="3" /></group></seed>
                </list>
                """.formatted(Path.of("data/xsd/energySeeds.xsd").toUri()));

        assertThatThrownBy(() -> places.parseFile(file.toFile()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Broken.xml")
                .hasMessageContaining("NOWHERE");
    }
}
