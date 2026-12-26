/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.instancezone;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.entity.instancezone.InstanceTemplate.InstanceNpc;
import java.io.File;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;

class NornilsGardenTemplateTest {
    @Test
    void garden_shouldLastSeventyMinutes_closeFiveMinutesAfterTheLastPlayer_andTakeNoEffectsAway() {
        final InstanceTemplate garden = shipped();

        assertThat(garden.activityMinutes()).isEqualTo(70);
        assertThat(garden.emptyMillis()).isEqualTo(300_000);
        assertThat(garden.summonAllowed()).isFalse();
        assertThat(garden.removeBuffType()).isEqualTo(InstanceRemoveBuffType.NONE);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            firstGuard            | 18362 -109702 74696 -12528 49568
            ambushOfTheFirstGuard | 18363 -109899 74431 -12528 16488, 18483 -109701 74501 -12528 24576, \
            18483 -109892 74886 -12528 0, 18363 -109703 74879 -12528 49336
            ambushOfSpiculasGuard | 18363 -110393 78276 -12848 49152, 18363 -110561 78276 -12848 49152, \
            18362 -110414 78495 -12905 48112, 18362 -110545 78489 -12903 48939, 18483 -110474 78601 -12915 49488, \
            18362 -110474 78884 -12915 49338, 18483 -110389 79131 -12915 48539, 18483 -110551 79134 -12915 49151
            ambushAtTheMidwayGate | 18483 -107798 80721 -12912 0, 18483 -107798 80546 -12912 0, \
            18347 -108033 80644 -12912 0, 18363 -108520 80647 -12912 0, 18483 -108740 80752 -12912 0, \
            18363 -109016 80642 -12912 0, 18483 -108740 80546 -12912 0
            ambushAtTheLastGate   | 18362 -110082 83998 -12928 0, 18362 -110082 84210 -12928 0, \
            18363 -109963 84102 -12896 0, 18347 -109322 84102 -12880 0, 18362 -109131 84097 -12880 0, \
            18483 -108932 84101 -12880 0, 18483 -109313 84488 -12880 0, 18362 -109122 84490 -12880 0, \
            18347 -108939 84489 -12880 0
            """)
    void group_shouldStandAtItsPlaces_andNotComeBack(String group, String npcs) {
        final List<InstanceNpc> actual = shipped().npcs().stream()
                .filter(npc -> npc.group().equals(group))
                .toList();

        assertThat(actual).allMatch(npc -> npc.respawn() == 0);
        assertThat(actual)
                .extracting(npc -> "%d %d %d %d %d".formatted(npc.npcId(), npc.x(), npc.y(), npc.z(), npc.heading()))
                .containsExactlyInAnyOrder(npcs.split(", "));
    }

    @Test
    void npcsFromTheBeginning_shouldNotStandTwiceInOnePlace() {
        assertThat(shipped().npcs())
                .filteredOn(npc -> npc.group().equals("general"))
                .extracting(npc -> "%d %d %d %d".formatted(npc.npcId(), npc.x(), npc.y(), npc.z()))
                .isNotEmpty()
                .doesNotHaveDuplicates();
    }

    private static InstanceTemplate shipped() {
        final InstanceTemplates templates = new InstanceTemplates();
        templates.parseFile(new File("data/instances/NornilsGarden.xml"));
        final Instance instance = mock(Instance.class);
        templates.applyTo(instance, 11);
        final ArgumentCaptor<InstanceTemplate> template = ArgumentCaptor.forClass(InstanceTemplate.class);
        verify(instance).apply(template.capture());
        return template.getValue();
    }
}
