/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.ImperialTomb.FourSepulchers;

import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.scripts.ai.areas.ImperialTomb.FourSepulchers.SepulcherRooms.Monster;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class SepulcherRoomsTest {
    private final SepulcherRooms rooms = new SepulcherRooms();

    @ParameterizedTest(name = "tomb {0}: {1}")
    @CsvSource({
        "1, 15 10 26 22 35 23 1 58",
        "2, 15 10 26 22 35 23 1 58",
        "3, 15 10 25 22 35 23 1 60",
        "4, 15 10 25 22 35 23 1 60"
    })
    void rooms_shouldHaveTheirMonsters(int tomb, String numbers) {
        assertThat(IntStream.rangeClosed(1, 8)
                        .mapToObj(room -> String.valueOf(rooms.of(tomb, room).size())))
                .containsExactly(numbers.split(" "));
    }

    @ParameterizedTest(name = "tomb {0}")
    @ValueSource(ints = {1, 2, 3, 4})
    void room_shouldHoldWhoOpensTheWayOn(int tomb) {
        assertThat(kindsOf(tomb, 1)).containsEntry(18120, 1L);
        assertThat(kindsOf(tomb, 2)).isEqualTo(Map.of(18141, 10L));
        assertThat(kindsOf(tomb, 3)).containsEntry(18150, 1L);
        assertThat(kindsOf(tomb, 4))
                .containsAllEntriesOf(Map.of(18177, 1L, 18196, 1L, 18197, 1L, 18198, 1L, 18199, 1L));
        assertThat(kindsOf(tomb, 5)).containsEntry(18232, 8L);
        assertThat(kindsOf(tomb, 6)).containsAllEntriesOf(Map.of(18212, 1L, 18232, 3L));
        assertThat(kindsOf(tomb, 8)).containsOnlyKeys(18256);
    }

    private Map<Integer, Long> kindsOf(int tomb, int room) {
        return rooms.of(tomb, room).stream().collect(groupingBy(Monster::npcId, counting()));
    }

    @Test
    void monster_shouldStandWhereTheFileSays() {
        assertThat(rooms.of(1, 1).getFirst()).isEqualTo(new Monster(18120, new Location(182214, -85572, -7219, 53601)));
    }

    @ParameterizedTest(name = "the tomb of the {0} from {1}")
    @CsvSource({"conquerors, 200122", "lords, 200126", "savants, 200130", "magistrates, 200134"})
    void charms_shouldHaveTheirEffectZones(String tomb, int first) throws IOException {
        final List<String> zones = Pattern.compile("<zone name=\"" + tomb
                        + "_\\w+\" id=\"(\\d+)\" type=\"EffectZone\"[^\0]*?\"skillIdLvl\" val=\"(\\d+)-")
                .matcher(Files.readString(Path.of("data/zones/effect.xml")))
                .results()
                .map(zone -> zone.group(1) + " " + zone.group(2))
                .sorted()
                .toList();

        assertThat(zones)
                .containsExactly(first + " 4145", (first + 1) + " 4146", (first + 2) + " 4148", (first + 3) + " 4624");
    }
}
