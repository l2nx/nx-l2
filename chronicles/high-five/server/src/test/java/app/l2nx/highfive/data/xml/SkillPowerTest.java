/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** The damage of a skill is worked out from the numbers of the skill. One inside the effect, or under another name, is read by nobody. */
class SkillPowerTest {
    private static final Path SKILLS = Path.of("../datapack/data/stats/skills");
    private static final Set<String> DAMAGE = Set.of("MagicalDamage", "PhysicalDamage");
    private static final String BERSERKER_SPIRIT_OF_ELCADIA = "6717";
    private static final String FERAL_BERSERKER_SPIRIT = "6671";

    private static final String POWER_OF_RAGE = "5711";

    private static final Map<String, Element> BY_ID = new HashMap<>();

    @BeforeAll
    static void read() throws Exception {
        final DocumentBuilder reader = DocumentBuilderFactory.newInstance().newDocumentBuilder();
        for (Path file : files()) {
            within(reader.parse(file.toFile()).getDocumentElement(), "skill")
                    .forEach(skill -> BY_ID.put(skill.getAttribute("id"), skill));
        }
    }

    @Test
    void attack_shouldNameItsNumbersWhereTheyAreRead() {
        assertThat(BY_ID.values())
                .filteredOn(skill -> damageOf(skill).findAny().isPresent())
                .hasSizeGreaterThan(500)
                .filteredOn(skill -> within(skill, "attributePower").findAny().isPresent()
                        || damageOf(skill)
                                .anyMatch(damage -> Stream.of("power", "criticalChance")
                                        .anyMatch(number ->
                                                within(damage, number).findAny().isPresent())))
                .extracting(skill -> skill.getAttribute("id"))
                .isEmpty();
    }

    /** Of the first level. */
    @ParameterizedTest(name = "{0}: power {1}, critical chance {2}, attribute {3}")
    @CsvSource({
        "5716, 3553, , 20",
        "5717, 107, , 20",
        "6263, 2959, , ",
        "6602, 46, , 180",
        "6608, 46, , 180",
        "6744, 200, , 120",
        "6747, 11600, 30, 120",
        "6759, 5132, 15, 120",
        "6819, 120, , "
    })
    void attackOfAnNpc_shouldHaveItsNumbers(String id, String power, String criticalChance, String attribute) {
        final Element skill = BY_ID.get(id);

        assertThat(numberOf(skill, "power")).isEqualTo(power);
        assertThat(numberOf(skill, "baseCritRate")).isEqualTo(criticalChance);
        assertThat(numberOf(skill, "elementPower")).isEqualTo(attribute);
    }

    /** Their texts are the same. */
    @Test
    void berserkerSpiritOfElcadia_shouldHaveTheNumbersOfItsText() {
        assertThat(modifiersOf(BERSERKER_SPIRIT_OF_ELCADIA))
                .isNotEmpty()
                .containsExactlyInAnyOrderElementsOf(modifiersOf(FERAL_BERSERKER_SPIRIT));
    }

    /** "Greatly", as much as in the text of Anger (5718). */
    @Test
    void powerOfRage_shouldRaiseTheAttack() {
        assertThat(modifiersOf(POWER_OF_RAGE)).containsExactly("mul pAtk 1.50");
    }

    private static List<String> modifiersOf(String id) {
        return within(BY_ID.get(id), "effect")
                .flatMap(effect -> within(effect, "*"))
                .map(modifier ->
                        modifier.getTagName() + " " + modifier.getAttribute("stat") + " " + modifier.getTextContent())
                .toList();
    }

    private static Stream<Element> damageOf(Element skill) {
        return within(skill, "effect").filter(effect -> DAMAGE.contains(effect.getAttribute("name")));
    }

    /** @return {@code null} when the skill itself does not name it */
    private static String numberOf(Element skill, String name) {
        return within(skill, name)
                .filter(number -> number.getParentNode() == skill)
                .map(Element::getTextContent)
                .map(number -> number.startsWith("#") ? firstOf(skill, number) : number)
                .findAny()
                .orElse(null);
    }

    private static String firstOf(Element skill, String table) {
        return within(skill, "table")
                .filter(candidate -> candidate.getAttribute("name").equals(table))
                .map(found -> found.getTextContent().trim().split("\\s+")[0])
                .findAny()
                .orElseThrow();
    }

    private static Stream<Element> within(Element parent, String tag) {
        final NodeList found = parent.getElementsByTagName(tag);
        return IntStream.range(0, found.getLength()).mapToObj(i -> (Element) found.item(i));
    }

    private static List<Path> files() throws IOException {
        try (Stream<Path> files = Files.list(SKILLS)) {
            return files.filter(file -> file.toString().endsWith(".xml")).toList();
        }
    }
}
