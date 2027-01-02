/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.instancezone;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.instancezone.InstanceTemplate.InstanceNpc;
import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;

class PailakaDevilsLegacyTemplateTest {
    private static final int TEMPLATE_ID = 44;
    private static final int KEG = 18_622;
    private static final int LEMATAN = 18_633;
    private static final int CHEST = 32_495;

    private static InstanceTemplate template;

    @BeforeAll
    static void readTheShippedFile() {
        final InstanceTemplates templates = new InstanceTemplates();
        templates.parseFile(new File("data/instances/Pailaka/PailakaDevilsLegacy.xml"));
        final Instance instance = mock(Instance.class);
        assertThat(templates.applyTo(instance, TEMPLATE_ID)).isTrue();
        final ArgumentCaptor<InstanceTemplate> applied = ArgumentCaptor.forClass(InstanceTemplate.class);
        verify(instance).apply(applied.capture());
        template = applied.getValue();
    }

    @Test
    void run_shouldKeepItsTimesItsExitAndItsDoors() {
        final InstanceTemplate expected = InstanceTemplate.NONE.toBuilder()
                .id(TEMPLATE_ID)
                .activityMinutes(90)
                .summonAllowed(false)
                .emptyMillis(900_000)
                .exit(new Location(85039, 147543, -3400))
                .doorIds(IntStream.rangeClosed(22110100, 22110105).boxed().toList())
                .build();

        assertThat(template).usingRecursiveComparison().ignoringFields("npcs").isEqualTo(expected);
    }

    /** How many of which NPC. */
    static Stream<Arguments> kindsByGroup() {
        return Stream.of(
                arguments("general", "8x18622 1x18629 1x18630 1x18631 1x18632 1x18633 1x32501 3x32508"),
                arguments("isle", "6x18623 27x18624 56x18625 25x18626 24x18627 25x32495"),
                arguments("followers", "8x18634"),
                arguments("adventurer", "1x32511"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("kindsByGroup")
    void group_shouldBringSoManyOfEachKind(String group, String expected) {
        final Map<Integer, Long> kinds = npcs(npc -> npc.group().equals(group)).stream()
                .collect(Collectors.groupingBy(InstanceNpc::npcId, TreeMap::new, Collectors.counting()));

        assertThat(kinds.entrySet().stream()
                        .map(kind -> kind.getValue() + "x" + kind.getKey())
                        .collect(Collectors.joining(" ")))
                .isEqualTo(expected);
    }

    private static List<InstanceNpc> npcs(Predicate<InstanceNpc> which) {
        return template.npcs().stream().filter(which).toList();
    }

    @Test
    void lematanAndThoseWhoFollowHisFight_shouldStandAtTheirPlaces() {
        assertThat(placesOf(LEMATAN)).containsExactly(new Location(88108, -209252, -3744, 6425));
        assertThat(placesOf(18_634))
                .containsExactly(
                        new Location(85067, -208943, -3336, 20106),
                        new Location(84904, -208944, -3336, 10904),
                        new Location(85062, -208538, -3336, 44884),
                        new Location(84897, -208542, -3336, 52973),
                        new Location(84808, -208633, -3339, 65039),
                        new Location(84808, -208856, -3339, 0),
                        new Location(85144, -208855, -3341, 33380),
                        new Location(85139, -208630, -3339, 31777));
        assertThat(placesOf(32_511)).containsExactly(new Location(84983, -208736, -3336, 49915));
    }

    private static List<Location> placesOf(int npcId) {
        return npcs(npc -> npc.npcId() == npcId).stream()
                .map(npc -> new Location(npc.x(), npc.y(), npc.z(), npc.heading()))
                .toList();
    }

    @Test
    void kegs_shouldComeBackAlone() {
        assertThat(template.npcs()).allMatch(npc -> npc.respawn() == (npc.npcId() == KEG ? 60 : 0));
    }

    @Test
    void chests_shouldTellOfTheirDeathAtOnce() {
        assertThat(template.npcs()).allMatch(npc -> npc.killDelayMillis() == (npc.npcId() == CHEST ? 100 : -1));
    }
}
