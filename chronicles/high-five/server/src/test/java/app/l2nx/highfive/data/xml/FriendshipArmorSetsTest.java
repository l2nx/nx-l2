/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.data.holders.ArmorSet;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FriendshipArmorSetsTest {
    private static final ArmorSetData DATA = ArmorSetData.getInstance();
    private static final Path FILES = Path.of("data/stats/armorsets");
    private static final Pattern CHEST = Pattern.compile("<chest id=\"(\\d+)\"");

    @Nested
    class Load {
        @ParameterizedTest(name = "chest {0}, skill {1}")
        @CsvSource({"21775, 3554", "21793, 3417"})
        void load_shouldGiveTheBonusOfTheShieldWithTheShield(int chest, int skill) {
            final ArmorSet set = DATA.getSet(chest);

            assertThat(set.getShieldSkillId())
                    .extracting(SkillHolder::getSkillId)
                    .containsExactly(skill);
            assertThat(set.getSkills()).extracting(SkillHolder::getSkillId).doesNotContain(skill);
        }

        @Test
        void load_shouldGiveNoSkillOfAShieldForTheArmorAlone() throws IOException {
            final List<ArmorSet> sets = sets();

            final Set<Integer> ofShields = sets.stream()
                    .flatMap(set -> set.getShieldSkillId().stream())
                    .map(SkillHolder::getSkillId)
                    .collect(Collectors.toSet());

            assertThat(ofShields).isNotEmpty();
            assertThat(sets)
                    .allSatisfy(set -> assertThat(set.getSkills())
                            .as("set of the chest %d", set.getChestId())
                            .extracting(SkillHolder::getSkillId)
                            .doesNotContainAnyElementsOf(ofShields));
        }

        private static List<ArmorSet> sets() throws IOException {
            try (Stream<Path> files = Files.list(FILES)) {
                return files.map(FriendshipArmorSetsTest::read)
                        .flatMap(text -> CHEST.matcher(text).results())
                        .map(chest -> DATA.getSet(Integer.parseInt(chest.group(1))))
                        // A chest that stands only in a comment of the file has none.
                        .filter(Objects::nonNull)
                        .toList();
            }
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
