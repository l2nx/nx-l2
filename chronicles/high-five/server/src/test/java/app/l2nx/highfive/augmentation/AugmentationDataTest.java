/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.augmentation;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** What is in the code follows the datapack. */
class AugmentationDataTest {
    private static final Path DATA = Path.of("data");
    private static final Pattern STONE = Pattern.compile("<stone id=\"(\\d+)\"");

    @Test
    void lifeStones_shouldBeThoseWithChances() throws IOException {
        final Set<Integer> weapons = new TreeSet<>();
        final Set<Integer> jewelry = new TreeSet<>();
        LifeStone.BY_TEMPLATE.forEach(
                (id, stone) -> (stone.grade() == LifeStone.Grade.JEWELRY ? jewelry : weapons).add(id));

        assertThat(weapons).isEqualTo(stones("retailchances.xml"));
        assertThat(jewelry).isEqualTo(stones("retailchances_accessory.xml"));
    }

    private static Set<Integer> stones(String file) throws IOException {
        return STONE.matcher(Files.readString(DATA.resolve("stats/augmentation").resolve(file)))
                .results()
                .map(stone -> Integer.valueOf(stone.group(1)))
                .collect(Collectors.toCollection(TreeSet::new));
    }

    @ParameterizedTest(name = "{0}: {1}, {2}")
    @CsvSource({
        "8723, NONE, 0",
        "8742, MID, 9",
        "8743, HIGH, 0",
        "8762, TOP, 9",
        "9576, TOP, 10",
        "10484, MID, 11",
        "14168, HIGH, 12",
        "16163, TOP, 13",
        "16164, NONE, 13",
        "12763, JEWELRY, 9",
        "12822, JEWELRY, 11",
        "12851, JEWELRY, 11",
        "14008, JEWELRY, 12",
        "16178, JEWELRY, 13"
    })
    void lifeStone_shouldHaveItsGradeAndLevel(int id, LifeStone.Grade grade, int level) {
        assertThat(LifeStone.of(id)).isEqualTo(new LifeStone(grade, level));
    }

    @Test
    void blacksmiths_shouldBeThoseWhosePageOffersIt() throws IOException {
        final Set<Integer> offering = new TreeSet<>();
        try (Stream<Path> pages = Files.walk(DATA.resolve("html/trainer"))) {
            for (Path page : pages.filter(Files::isRegularFile).toList()) {
                if (Files.readString(page).contains("augmentation_01")) {
                    offering.add(Integer.valueOf(page.getFileName().toString().split("[-.]")[0]));
                }
            }
        }

        assertThat(offering).isEqualTo(new TreeSet<>(Augmentations.BLACKSMITHS));
    }
}
