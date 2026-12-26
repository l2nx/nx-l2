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
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;

class DarkCloudMansionTemplateTest {
    private static final int TEMPLATE_ID = 9;

    private static InstanceTemplate template;

    @BeforeAll
    static void readTheShippedFile() {
        final InstanceTemplates templates = new InstanceTemplates();
        templates.parseFile(new File("data/instances/DarkCloudMansion.xml"));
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
                .activityMinutes(30)
                .summonAllowed(false)
                .emptyMillis(30_000)
                .exit(new Location(139968, 150367, -3111))
                .doorIds(List.of(
                        24230001, 24230002, 24230005, 24230003, 24230004, 24230006, 24230007, 24230008, 24230009,
                        24230010, 24230011, 24230012, 24230013))
                .build();

        assertThat(template).usingRecursiveComparison().ignoringFields("npcs").isEqualTo(expected);
    }

    /** None is called {@code general}: nobody appears before the script asks. */
    @Test
    void groups_shouldBeThoseTheScriptAsksFor() {
        assertThat(template.npcs().stream().map(InstanceNpc::group).distinct())
                .containsExactly(
                        "start",
                        "hall",
                        "firstRoom",
                        "monoliths",
                        "thirdRoom",
                        "symbolOfFaith",
                        "symbolOfAdversity",
                        "symbolOfAdventure",
                        "symbolOfTruth");
    }

    @Test
    void npcs_shouldNotWanderAndStayDead() {
        assertThat(template.npcs()).isNotEmpty().allMatch(npc -> !npc.randomWalk() && (npc.respawn() == 0));
    }

    static Stream<Arguments> placesByGroup() {
        return Stream.of(
                arguments("start", """
                        22272 146817 180335 -6117 0
                        22272 146741 180589 -6117 0
                        """),
                arguments("hall", """
                        22273 147217 180112 -6117 0
                        22273 148521 180112 -6117 0
                        22273 148525 180910 -6117 0
                        22273 147242 180910 -6117 0
                        22274 147217 180209 -6117 0
                        22274 148435 180910 -6117 0
                        22274 147242 180819 -6117 0
                        22272 148521 180209 -6117 0
                        """),
                arguments("firstRoom", """
                        22264 147842 179837 -6117 0
                        22264 147711 179708 -6117 0
                        22264 147842 179552 -6117 0
                        22264 147964 179708 -6117 0
                        """),
                arguments("monoliths", """
                        32324 147800 181150 -6117 0
                        32324 147900 181215 -6117 0
                        32324 147900 181345 -6117 0
                        32324 147800 181410 -6117 0
                        32324 147700 181345 -6117 0
                        32324 147700 181215 -6117 0
                        """),
                arguments("thirdRoom", """
                        22273 148765 180450 -6117 0
                        22273 148995 180190 -6117 0
                        22273 148995 180705 -6117 0
                        22274 148865 180190 -6117 0
                        22274 148865 180705 -6117 0
                        22272 149090 180450 -6117 0
                        """),
                arguments("symbolOfFaith", "32288 147818 179643 -6117 0\n"),
                arguments("symbolOfAdversity", "32289 147808 181281 -6117 16383\n"),
                arguments("symbolOfAdventure", "32290 148910 178397 -6117 16383\n"),
                arguments("symbolOfTruth", "32291 148911 181940 -6117 16383\n"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("placesByGroup")
    void group_shouldStandAtItsPlaces(String group, String expected) {
        final String actual = template.npcs().stream()
                .filter(npc -> npc.group().equals(group))
                .map(npc -> "%d %d %d %d %d\n".formatted(npc.npcId(), npc.x(), npc.y(), npc.z(), npc.heading()))
                .collect(Collectors.joining());

        assertThat(actual).isEqualTo(expected);
    }
}
