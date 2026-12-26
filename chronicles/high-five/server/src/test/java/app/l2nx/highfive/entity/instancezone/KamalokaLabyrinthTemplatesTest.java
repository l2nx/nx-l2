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
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import lombok.Builder;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

class KamalokaLabyrinthTemplatesTest {
    private static final int ESCAPE_DEVICE = 32_496;

    private static final Places USUAL = Places.builder()
            .firstRoom(List.of(
                    new Location(-12381, -174973, -10955),
                    new Location(-12413, -174905, -10955),
                    new Location(-12377, -174838, -10953),
                    new Location(-12316, -174903, -10953),
                    new Location(-12326, -174786, -10953),
                    new Location(-12330, -175024, -10953),
                    new Location(-12211, -174900, -10955),
                    new Location(-12238, -174849, -10953),
                    new Location(-12233, -174954, -10953)))
            .secondRoom(List.of(
                    new Location(-14547, -174901, -10690),
                    new Location(-14543, -175030, -10690),
                    new Location(-14668, -174900, -10690),
                    new Location(-14538, -174774, -10690),
                    new Location(-14410, -174904, -10690)))
            .miniboss(new Location(-16874, -174900, -10427))
            .boss(new Location(-20659, -174903, -9983))
            .wayOut(new Location(-10865, -174905, -10944))
            .build();

    private static final Places OF_LEVEL_83 = Places.builder()
            .firstRoom(List.of(
                    new Location(20409, -174827, -10912),
                    new Location(20409, -174947, -10912),
                    new Location(20494, -174887, -10912),
                    new Location(20494, -174767, -10912),
                    new Location(20614, -174887, -10912),
                    new Location(20579, -174827, -10912),
                    new Location(20579, -174947, -10912),
                    new Location(20494, -175007, -10912),
                    new Location(20374, -174887, -10912)))
            .secondRoom(List.of(
                    new Location(18175, -174991, -10653),
                    new Location(18070, -174890, -10655),
                    new Location(18157, -174886, -10655),
                    new Location(18249, -174885, -10653),
                    new Location(18144, -174821, -10648)))
            .miniboss(new Location(15828, -174885, -10384))
            .boss(new Location(12047, -174887, -9944))
            .wayOut(new Location(21837, -174885, -10904))
            .build();

    @Builder(toBuilder = true)
    private record Places(
            List<Location> firstRoom, List<Location> secondRoom, Location miniboss, Location boss, Location wayOut) {}

    @ParameterizedTest
    @ValueSource(ints = {73, 74, 75, 76, 77, 78, 79, 134})
    void template_shouldHoldTheTimesAndTheEffectsThatStay(int id) {
        final InstanceTemplate actual = shipped(id);

        assertThat(actual.activityMinutes()).isEqualTo(45);
        assertThat(actual.emptyMillis()).isEqualTo(300_000);
        assertThat(actual.removeBuffType()).isEqualTo(InstanceRemoveBuffType.WHITELIST);
        assertThat(actual.buffExceptions())
                .containsExactlyInAnyOrder(
                        4322, 4323, 4324, 4325, 4326, 4327, 4328, 4329, 4330, 4331, 5632, 5637, 5950);
    }

    static Stream<Arguments> labyrinths() {
        return Stream.of(
                arguments(73, 22_486, 22_487, 25_616, 29_129, USUAL),
                arguments(74, 22_489, 22_490, 25_617, 29_132, USUAL),
                arguments(75, 22_492, 22_493, 25_618, 29_135, USUAL),
                arguments(76, 22_495, 22_496, 25_619, 29_138, USUAL),
                arguments(77, 22_498, 22_499, 25_620, 29_141, USUAL),
                arguments(78, 22_501, 22_502, 25_621, 29_144, USUAL),
                arguments(79, 22_504, 22_505, 25_622, 29_147, USUAL),
                arguments(134, 25_707, 25_708, 25_709, 25_710, OF_LEVEL_83));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("labyrinths")
    void template_shouldHoldEveryNpcOfTheLabyrinth(
            int id, int firstRoom, int secondRoom, int miniboss, int boss, Places places) {
        final List<InstanceNpc> expected = new ArrayList<>();
        places.firstRoom().forEach(place -> expected.add(npc("firstRoom", firstRoom, place, 25, -1)));
        places.secondRoom().forEach(place -> expected.add(npc("secondRoom", secondRoom, place, 0, -1)));
        expected.add(npc("miniboss", miniboss, places.miniboss(), 0, -1));
        expected.add(npc("boss", boss, places.boss(), 0, 100));
        expected.add(npc("wayOut", ESCAPE_DEVICE, places.wayOut(), 0, -1));

        final List<InstanceNpc> actual = shipped(id).npcs();

        assertThat(actual).containsExactlyInAnyOrderElementsOf(expected);
    }

    private static InstanceNpc npc(String group, int npcId, Location place, int respawn, int killDelayMillis) {
        return InstanceNpc.builder()
                .group(group)
                .npcId(npcId)
                .x(place.getX())
                .y(place.getY())
                .z(place.getZ())
                .respawn(respawn)
                .killDelayMillis(killDelayMillis)
                .randomWalk(false)
                .build();
    }

    private static InstanceTemplate shipped(int id) {
        final InstanceTemplates templates = new InstanceTemplates();
        templates.parseFile(
                Path.of("data/instances/Kamaloka/Kamaloka" + id + ".xml").toFile());
        final Instance instance = mock(Instance.class);
        templates.applyTo(instance, id);
        final ArgumentCaptor<InstanceTemplate> template = ArgumentCaptor.forClass(InstanceTemplate.class);
        verify(instance).apply(template.capture());
        return template.getValue();
    }
}
