/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.instancezone;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.data.holders.InstanceReenterTimeHolder;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.instancezone.InstanceTemplate.InstanceNpc;
import java.io.File;
import java.time.DayOfWeek;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;

class SeedOfDestructionTemplateTest {
    private static final int TEMPLATE_ID = 110;

    private static InstanceTemplate template;

    @BeforeAll
    static void readTheShippedFile() {
        final InstanceTemplates templates = new InstanceTemplates();
        templates.parseFile(new File("data/instances/SeedOfDestruction.xml"));
        final Instance instance = mock(Instance.class);
        assertThat(templates.applyTo(instance, TEMPLATE_ID)).isTrue();
        final ArgumentCaptor<InstanceTemplate> applied = ArgumentCaptor.forClass(InstanceTemplate.class);
        verify(instance).apply(applied.capture());
        template = applied.getValue();
    }

    @Test
    void run_shouldKeepItsTimesItsExitItsResetsAndItsDoors() {
        final InstanceTemplate expected = InstanceTemplate.NONE.toBuilder()
                .id(TEMPLATE_ID)
                .activityMinutes(130)
                .summonAllowed(false)
                .emptyMillis(900_000)
                .exit(new Location(-248717, 250260, 4337))
                .reenterType(InstanceReenterType.ON_FINISH)
                .reenterTimes(List.of(
                        new InstanceReenterTimeHolder(DayOfWeek.WEDNESDAY, 6, 30),
                        new InstanceReenterTimeHolder(DayOfWeek.SATURDAY, 6, 30)))
                .doorIds(IntStream.rangeClosed(12240001, 12240031).boxed().toList())
                .build();

        assertThat(template).usingRecursiveComparison().ignoringFields("npcs").isEqualTo(expected);
    }

    @Test
    void npcs_shouldNotWanderAndStayDead() {
        assertThat(template.npcs()).hasSize(582).allMatch(npc -> !npc.randomWalk() && (npc.respawn() == 0));
    }

    /** None is called {@code general}: nobody appears before the script asks. */
    @Test
    void groups_shouldBeThoseTheScriptAsksFor() {
        assertThat(template.npcs().stream().map(InstanceNpc::group).distinct())
                .containsExactlyElementsOf(
                        kindsByGroup().map(group -> group.get()[0].toString()).toList());
    }

    /** How many of which NPC. */
    static Stream<Arguments> kindsByGroup() {
        return Stream.of(
                arguments("entranceHall", "5x22541 5x22550 5x22551 5x22552 1x22596"),
                arguments("entranceRoom", "3x22541 3x22544 3x22597 1x32601"),
                arguments("entranceWalls", "6x22549 1x22593"),
                arguments("square", "1x18776 1x32528 1x32601"),
                arguments("squareMonsters", "7x22540 13x22541 5x22542 13x22543 14x22544 5x22547"),
                arguments("squareHalf", "4x22540 7x22541 7x22543 7x22544 4x22547"),
                arguments("corridorWalls", "2x22547 62x22549 20x22593"),
                arguments(
                        "corridors",
                        "3x18777 5x22539 8x22540 21x22541 2x22543 7x22544 18x22546 1x22547 20x22548 20x22596 7x22597"),
                arguments("scoutWalls", "12x22549 7x22593"),
                arguments("scoutPass", "4x22538 4x22539 4x22540 2x22546"),
                arguments(
                        "beforeTheFortress",
                        "2x22536 4x22537 2x22538 3x22539 5x22540 6x22541 3x22542 2x22543 5x22544 15x22546 3x22547 3x22548"),
                arguments("fortressWalls", "2x18778 1x22537 44x22549 16x22593"),
                arguments("fortress", "4x22536 4x22537 5x22547 6x22549 9x22593 19x22596 10x22597"),
                arguments("throne", "6x22536 6x22537 12x22541 12x22543 4x22546 2x22547 4x29162 1x29163"),
                arguments("portals", "2x18696"),
                arguments("morePortals", "4x18696"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("kindsByGroup")
    void group_shouldBringSoManyOfEachKind(String group, String expected) {
        final Map<Integer, Long> kinds = template.npcs().stream()
                .filter(npc -> npc.group().equals(group))
                .collect(Collectors.groupingBy(InstanceNpc::npcId, TreeMap::new, Collectors.counting()));

        assertThat(kinds.entrySet().stream()
                        .map(kind -> kind.getValue() + "x" + kind.getKey())
                        .collect(Collectors.joining(" ")))
                .isEqualTo(expected);
    }
}
