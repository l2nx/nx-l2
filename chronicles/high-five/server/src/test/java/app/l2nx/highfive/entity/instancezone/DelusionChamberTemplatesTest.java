/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.instancezone;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.data.holders.InstanceReenterTimeHolder;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.instancezone.InstanceTemplate.InstanceNpc;
import java.io.File;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;

class DelusionChamberTemplatesTest {
    private enum Chamber {
        EAST(
                127,
                "1x32664 1x32665 1x32666 1x32667 1x32668",
                "10x22708 3x22709 2x22710 3x22711 4x22712 1x22713 1x22718 1x25690"),
        WEST(
                128,
                "1x32669 1x32670 1x32671 1x32672 1x32673",
                "1x18817 7x22708 2x22709 4x22710 1x22711 1x22713 8x22714 1x22718 1x25691"),
        SOUTH(
                129,
                "1x32674 1x32675 1x32676 1x32677 1x32678",
                "1x18817 8x22708 3x22709 3x22710 1x22711 4x22712 2x22715 2x22717 2x22718 1x25692"),
        NORTH(
                130,
                "1x32679 1x32680 1x32681 1x32682 1x32683",
                "1x18817 7x22708 2x22709 5x22710 1x22711 1x22712 1x22713 2x22715 2x22717 1x22718 1x25693"),
        SQUARE(
                131,
                "1x32684 1x32685 1x32686 1x32687 1x32688 1x32689 1x32690 1x32691 1x32692",
                "1x18818 13x22719 4x22720 3x22721 6x22722 5x22723 7x22724 3x22725 2x22726 3x22728 2x22729 1x25694"),
        TOWER(
                132,
                "1x32693 1x32694 1x32695 1x32696 1x32697 1x32698 1x32699 1x32700 1x32701",
                "18x22730 6x22731 5x22732 7x22733 7x22734 6x22735 8x22736 3x22737 2x22739 6x22740 1x25695");

        private final int id;
        private final String managers;
        private final String monsters;

        Chamber(int id, String managers, String monsters) {
            this.id = id;
            this.managers = managers;
            this.monsters = monsters;
        }

        private String chests() {
            return switch (this) {
                case SQUARE -> "4x18820";
                case TOWER -> "4x18823";
                default -> "4x18838";
            };
        }

        private InstanceTemplate read() {
            final InstanceTemplates templates = new InstanceTemplates();
            final String name = name().charAt(0) + name().substring(1).toLowerCase(Locale.ROOT);
            templates.parseFile(new File("data/instances/ChamberOfDelusion/ChamberOfDelusion" + name + ".xml"));
            final Instance instance = mock(Instance.class);
            assertThat(templates.applyTo(instance, id)).isTrue();
            final ArgumentCaptor<InstanceTemplate> applied = ArgumentCaptor.forClass(InstanceTemplate.class);
            verify(instance).apply(applied.capture());
            return applied.getValue();
        }
    }

    @ParameterizedTest
    @EnumSource
    void chamber_shouldKeepItsTimesItsExitAndItsReset(Chamber chamber) {
        final boolean isGreat = chamber.id > 130;
        final InstanceTemplate expected = InstanceTemplate.NONE.toBuilder()
                .id(chamber.id)
                .activityMinutes(isGreat ? 60 : 40)
                .summonAllowed(false)
                .emptyMillis(chamber == Chamber.SQUARE ? 60_000 : 1_200_000)
                .exit(new Location(-114592, -152509, -6723))
                .reenterTimes(isGreat ? List.of(new InstanceReenterTimeHolder(null, 6, 30)) : List.of())
                .build();

        assertThat(chamber.read())
                .usingRecursiveComparison()
                .ignoringFields("npcs")
                .isEqualTo(expected);
    }

    /** The managers alone come with the chamber: its timers and links ask for them. */
    @ParameterizedTest
    @EnumSource
    void groups_shouldBringSoManyOfEachKind(Chamber chamber) {
        final Map<String, Map<Integer, Long>> kinds = chamber.read().npcs().stream()
                .collect(Collectors.groupingBy(
                        InstanceNpc::group,
                        Collectors.groupingBy(InstanceNpc::npcId, TreeMap::new, Collectors.counting())));

        assertThat(kinds.keySet()).containsExactlyInAnyOrder("general", "monsters", "boxes");
        assertThat(inWords(kinds.get("general"))).isEqualTo(chamber.managers);
        assertThat(inWords(kinds.get("monsters"))).isEqualTo(chamber.monsters);
        assertThat(inWords(kinds.get("boxes"))).isEqualTo(chamber.chests());
    }

    private static String inWords(Map<Integer, Long> kinds) {
        return kinds.entrySet().stream()
                .map(kind -> kind.getValue() + "x" + kind.getKey())
                .collect(Collectors.joining(" "));
    }
}
