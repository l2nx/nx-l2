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
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;

class RimKamalokaTemplatesTest {
    private static final int REWARDER = 32_485;
    private static final int ANY_HEADING = -1;

    static Stream<Arguments> levels() {
        return Stream.of(
                arguments(
                        46,
                        22_452,
                        List.of(
                                new Location(8971, -219546, -8021),
                                new Location(9318, -219644, -8021),
                                new Location(9266, -220208, -8021),
                                new Location(9497, -220054, -8024)),
                        new Location(9261, -219862, -8021)),
                arguments(
                        47,
                        22_455,
                        List.of(
                                new Location(16107, -219574, -8021),
                                new Location(16769, -219885, -8021),
                                new Location(16363, -220219, -8021),
                                new Location(16610, -219523, -8021)),
                        new Location(16301, -219806, -8021)),
                arguments(
                        48,
                        22_458,
                        List.of(
                                new Location(23019, -219730, -7803),
                                new Location(23351, -220455, -7803),
                                new Location(23900, -219864, -7803),
                                new Location(23851, -220294, -7803)),
                        new Location(23478, -220079, -7799)),
                arguments(
                        49,
                        22_461,
                        List.of(
                                new Location(9514, -212478, -7803),
                                new Location(9236, -213348, -7803),
                                new Location(8868, -212683, -7803),
                                new Location(9719, -213042, -7803)),
                        new Location(9290, -212993, -7799)),
                arguments(
                        50,
                        22_464,
                        List.of(
                                new Location(16925, -212811, -7803),
                                new Location(16885, -213199, -7802),
                                new Location(16487, -213339, -7803),
                                new Location(16337, -212529, -7803)),
                        new Location(16598, -212997, -7802)),
                arguments(
                        51,
                        22_467,
                        List.of(
                                new Location(23958, -213282, -8009),
                                new Location(23292, -212782, -8012),
                                new Location(23844, -212781, -8009),
                                new Location(23533, -213301, -8009)),
                        new Location(23650, -213051, -8007)),
                arguments(
                        52,
                        22_470,
                        List.of(
                                new Location(8828, -205518, -8009),
                                new Location(8895, -205989, -8009),
                                new Location(9398, -205967, -8009),
                                new Location(9393, -205409, -8009)),
                        new Location(9136, -205733, -8007)),
                arguments(
                        53,
                        22_473,
                        List.of(
                                new Location(16185, -205472, -8009),
                                new Location(16808, -205929, -8009),
                                new Location(16324, -206042, -8009),
                                new Location(16782, -205454, -8009)),
                        new Location(16508, -205737, -8007)),
                arguments(
                        54,
                        22_476,
                        List.of(
                                new Location(23476, -206310, -7991),
                                new Location(23230, -205861, -7991),
                                new Location(22644, -205888, -7994),
                                new Location(23078, -206714, -7991)),
                        new Location(23229, -206316, -7991)),
                arguments(
                        55,
                        22_479,
                        List.of(
                                new Location(42981, -219308, -8759),
                                new Location(42320, -220160, -8759),
                                new Location(42434, -219181, -8759),
                                new Location(42101, -219550, -8759),
                                new Location(41859, -220236, -8759),
                                new Location(42881, -219942, -8759)),
                        new Location(42638, -219781, -8759)),
                arguments(
                        56,
                        22_482,
                        List.of(
                                new Location(48770, -219304, -8759),
                                new Location(49036, -220190, -8759),
                                new Location(49363, -219814, -8759),
                                new Location(49393, -219102, -8759),
                                new Location(49618, -220490, -8759),
                                new Location(48526, -220493, -8759)),
                        new Location(49014, -219737, -8759)));
    }

    @ParameterizedTest(name = "template {0}")
    @MethodSource("levels")
    void template_shouldHoldItsTimesItsKanabionsAndTheRewarder(
            int id, int kanabion, List<Location> kanabions, Location rewarder) {
        final InstanceTemplate expected = InstanceTemplate.NONE.toBuilder()
                .id(id)
                .activityMinutes(30)
                .summonAllowed(false)
                .emptyMillis(300_000)
                .reenterTime(new InstanceReenterTimeHolder(null, 6, 30))
                .npcs(kanabions.stream()
                        .map(place -> npc("kanabions", kanabion, place).toBuilder()
                                .heading(ANY_HEADING)
                                .respawn(30)
                                .build())
                        .toList())
                .npc(npc("rewarder", REWARDER, rewarder))
                .build();

        assertThat(shipped(id)).usingRecursiveComparison().isEqualTo(expected);
    }

    private static InstanceNpc npc(String group, int npcId, Location place) {
        return InstanceNpc.builder()
                .group(group)
                .npcId(npcId)
                .x(place.getX())
                .y(place.getY())
                .z(place.getZ())
                .killDelayMillis(-1)
                .randomWalk(true)
                .build();
    }

    private static InstanceTemplate shipped(int id) {
        final InstanceTemplates templates = new InstanceTemplates();
        templates.parseFile(new File("data/instances/RimKamaloka/RimKamaloka%d.xml".formatted(id)));
        final Instance instance = mock(Instance.class);
        templates.applyTo(instance, id);
        final ArgumentCaptor<InstanceTemplate> template = ArgumentCaptor.forClass(InstanceTemplate.class);
        verify(instance).apply(template.capture());
        return template.getValue();
    }
}
