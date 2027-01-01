/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.skill;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toMap;
import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.data.xml.EnchantSkillGroupsData;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.handlers.EffectMasterHandler;
import app.l2nx.highfive.util.DocumentSkill;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import java.util.zip.CRC32;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;

/** The client shows a player the numbers of a skill from its own files, so the server has to use the same ones. */
@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class SkillWindowTest {
    private static final Pattern SKILL = Pattern.compile("(?:skillId|skill id)=\"(\\d+)\"");

    private static Map<Integer, TreeMap<Integer, Skill>> skills;

    @BeforeAll
    static void loadTheDatapack() {
        final List<Skill> loaded = new ArrayList<>();
        WorldLoopExtension.runInPass(() -> {
            EffectMasterHandler.main(new String[0]);
            EnchantSkillGroupsData.getInstance()
                    .loadRoutes(() -> filesIn("data/stats/skills").forEach(file -> {
                        final DocumentSkill document = new DocumentSkill(file.toFile());
                        document.parse();
                        loaded.addAll(document.getSkills());
                    }));
        });
        // A level that two files define is the one of the later file, as on the server.
        skills = loaded.stream()
                .collect(groupingBy(
                        Skill::getId, toMap(Skill::getLevel, skill -> skill, (_, later) -> later, TreeMap::new)));
    }

    @Test
    void skills_shouldHaveTheNumbersOfTheSkillWindow() throws IOException {
        final List<String> expected = lines("/skill-window.txt");

        assertThat(expected.stream().map(SkillWindowTest::asLoaded)).containsExactlyElementsOf(expected);
    }

    /**
     * A line is the id of a skill and a checksum of its numbers. After a change compare the new numbers with the skill
     * window of the client, then replace the line of the skill by the one this test prints.
     */
    @Test
    void numbersOfPlayerSkills_shouldNotChangeUnnoticed() throws IOException {
        final List<String> pinned = lines("/player-skills.txt");
        final List<String> found =
                playerSkills().stream().map(id -> id + " " + checksum(id)).toList();

        assertThat(found).filteredOn(line -> !pinned.contains(line)).isEmpty();
        assertThat(found).hasSameSizeAs(pinned);
    }

    /** The same line with what the server has: skill, number, first level, the values from there on. */
    private static String asLoaded(String line) {
        final String[] words = line.split(" ");
        final Map<Integer, Skill> levels = skills.get(Integer.parseInt(words[0]));
        final int first = Integer.parseInt(words[2]);
        return Stream.of(words).limit(3).collect(joining(" ", "", " "))
                + IntStream.range(first, (first + words.length) - 3)
                        .mapToObj(level -> String.valueOf(number(levels.get(level), words[1])))
                        .collect(joining(" "));
    }

    private static int number(Skill skill, String name) {
        return switch (name) {
            case "mana" -> skill.getMpInitialConsume() + skill.getMpConsume();
            case "health" -> skill.getHpConsume();
            case "castRange" -> skill.getCastRange();
            case "castTime" -> skill.getHitTime();
            case "power" -> (int) skill.getPower();
            case "duration" -> skill.getAbnormalTime();
            default -> throw new IllegalArgumentException(name);
        };
    }

    private static String checksum(int skillId) {
        final String numbers = skills.get(skillId).values().stream()
                .map(skill -> Stream.of(
                                skill.getLevel(),
                                skill.getMpInitialConsume(),
                                skill.getMpConsume(),
                                skill.getHpConsume(),
                                skill.getCastRange(),
                                skill.getHitTime(),
                                skill.getPower(),
                                skill.getPower(true, false),
                                skill.getAbnormalTime())
                        .map(String::valueOf)
                        .collect(joining(" ")))
                .collect(joining("\n"));
        final CRC32 sum = new CRC32();
        sum.update(numbers.getBytes(StandardCharsets.UTF_8));
        return "%08x".formatted(sum.getValue());
    }

    /** What a player learns, and what it can do in another form. */
    private static Set<Integer> playerSkills() {
        return Stream.concat(filesIn("data/stats/players/skillTrees"), filesIn("data/stats/transformations"))
                .filter(file -> !file.getFileName().toString().startsWith("gameMaster"))
                .map(SkillWindowTest::read)
                .flatMap(file -> SKILL.matcher(file).results())
                .map(found -> Integer.valueOf(found.group(1)))
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private static Stream<Path> filesIn(String directory) {
        try (Stream<Path> files = Files.walk(Path.of(directory))) {
            return files.filter(file -> file.toString().endsWith(".xml")).sorted().toList().stream();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<String> lines(String resource) throws IOException {
        try (var file = SkillWindowTest.class.getResourceAsStream(resource)) {
            return new String(file.readAllBytes(), StandardCharsets.UTF_8)
                    .lines()
                    .toList();
        }
    }
}
