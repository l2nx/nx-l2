/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.instancezone;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.data.holders.InstanceReenterTimeHolder;
import app.l2nx.highfive.entity.instancezone.InstanceTemplate.InstanceNpc;
import java.io.File;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

class KamalokaHallTemplatesTest {
    private static final List<Integer> BUFFS_OF_THE_NEWBIE_GUIDE_AND_THE_BIRTHDAY_CAKE =
            List.of(4322, 4323, 4324, 4325, 4326, 4327, 4328, 4329, 4330, 4331, 5632, 5637, 5950);

    @ParameterizedTest(name = "template {0}")
    @CsvSource({
        "57, 18554, -88998, -220077, -7892",
        "58, 18555, -81891, -220078, -7893",
        "60, 18558, -89183, -213564, -8100",
        "61, 18559, -81937, -213566, -8100",
        "63, 18562, -89054, -206144, -8115",
        "64, 18564, -81937, -206077, -8100",
        "66, 18566, -56281, -219859, -8115",
        "67, 18568, -49336, -220260, -8068",
        "69, 18571, -56415, -212939, -8068",
        "70, 18573, -56281, -206140, -8115",
        "72, 18577, -49084, -206140, -8115"
    })
    void hall_shouldHaveItsBossItsTimesAndTheEffectsThatStay(int id, int boss, int x, int y, int z) {
        final InstanceTemplate expected = InstanceTemplate.NONE.toBuilder()
                .id(id)
                .activityMinutes(30)
                .summonAllowed(false)
                .emptyMillis(300_000)
                .reenterTime(new InstanceReenterTimeHolder(null, 6, 30))
                .removeBuffType(InstanceRemoveBuffType.WHITELIST)
                .buffExceptions(BUFFS_OF_THE_NEWBIE_GUIDE_AND_THE_BIRTHDAY_CAKE)
                .npc(InstanceNpc.builder()
                        .group("boss")
                        .npcId(boss)
                        .x(x)
                        .y(y)
                        .z(z)
                        .killDelayMillis(100)
                        .build())
                .build();

        assertThat(shipped(id)).usingRecursiveComparison().isEqualTo(expected);
    }

    private static InstanceTemplate shipped(int id) {
        final InstanceTemplates templates = new InstanceTemplates();
        templates.parseFile(new File("data/instances/Kamaloka/Kamaloka%d.xml".formatted(id)));
        final Instance instance = mock(Instance.class);
        templates.applyTo(instance, id);
        final ArgumentCaptor<InstanceTemplate> template = ArgumentCaptor.forClass(InstanceTemplate.class);
        verify(instance).apply(template.capture());
        return template.getValue();
    }
}
