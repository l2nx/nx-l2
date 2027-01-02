/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.instancezone;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.instancezone.InstanceTemplate.InstanceNpc;
import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

class UrbanAreaTemplateTest {
    private static final int TEMPLATE_ID = 2;
    private static final int TOMBSTONE = 32_343;

    private static InstanceTemplate template;

    @BeforeAll
    static void readTheShippedFile() {
        final InstanceTemplates templates = new InstanceTemplates();
        templates.parseFile(new File("data/instances/UrbanArea.xml"));
        final Instance instance = mock(Instance.class);
        assertThat(templates.applyTo(instance, TEMPLATE_ID)).isTrue();
        final ArgumentCaptor<InstanceTemplate> applied = ArgumentCaptor.forClass(InstanceTemplate.class);
        verify(instance).apply(applied.capture());
        template = applied.getValue();
    }

    @Test
    void run_shouldKeepItsTimesAndItsExit() {
        final InstanceTemplate expected = InstanceTemplate.NONE.toBuilder()
                .id(TEMPLATE_ID)
                .activityMinutes(30)
                .summonAllowed(false)
                .emptyMillis(180_000)
                .exit(new Location(13725, 255403, -2023))
                .build();

        assertThat(template).usingRecursiveComparison().ignoringFields("npcs").isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"general, 4x22360 1x22361 1x32343 5x32358", "garrison, 40x22359 1x22449"})
    void group_shouldBringSoManyOfEachKind(String group, String expected) {
        final Map<Integer, Long> kinds = group(group).stream()
                .collect(Collectors.groupingBy(InstanceNpc::npcId, TreeMap::new, Collectors.counting()));

        assertThat(kinds.entrySet().stream()
                        .map(kind -> kind.getValue() + "x" + kind.getKey())
                        .collect(Collectors.joining(" ")))
                .isEqualTo(expected);
    }

    private static List<InstanceNpc> group(String name) {
        return template.npcs().stream().filter(npc -> npc.group().equals(name)).toList();
    }

    /** They come one by one, and any of the guards may call her. */
    @Test
    void amaskari_shouldComeBeforeTheGuards() {
        final InstanceNpc expected = InstanceNpc.builder()
                .group("garrison")
                .npcId(22449)
                .x(19424)
                .y(253360)
                .z(-2032)
                .heading(16860)
                .killDelayMillis(-1)
                .randomWalk(true)
                .build();

        assertThat(group("garrison").getFirst()).isEqualTo(expected);
    }

    @Test
    void tombstone_shouldComeBackAlone() {
        assertThat(template.npcs()).allMatch(npc -> npc.respawn() == (npc.npcId() == TOMBSTONE ? 60 : 0));
    }
}
