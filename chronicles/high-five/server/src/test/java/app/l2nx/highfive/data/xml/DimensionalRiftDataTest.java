/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.highfive.data.holders.RiftRoomTemplate;
import app.l2nx.highfive.data.holders.SpawnPoint;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DimensionalRiftDataTest {

    private static final DimensionalRiftData DATA = DimensionalRiftData.getInstance();

    @Nested
    class Load {

        @Test
        void load_shouldReadEveryImportedRoom() {
            assertThat(DATA.getRooms()).hasSize(56);
        }

        @Test
        void load_shouldKeepEverySpawn() {
            final int actual = DATA.getRooms().stream()
                    .mapToInt(room -> room.spawns().size())
                    .sum();

            assertThat(actual).isEqualTo(150);
        }

        @Test
        void load_shouldReadRoomBounds() {
            final RiftRoomTemplate actual = DATA.getRoom(1, 9);

            assertThat(actual.xMin()).isEqualTo(-110688);
            assertThat(actual.xMax()).isEqualTo(-109136);
            assertThat(actual.yMin()).isEqualTo(-181968);
            assertThat(actual.yMax()).isEqualTo(-181072);
            assertThat(actual.zMin()).isEqualTo(-6816);
            assertThat(actual.zMax()).isEqualTo(-6240);
            assertThat(actual.teleport())
                    .isEqualTo(
                            SpawnPoint.builder().x(-109912).y(-181520).z(-6752).build());
        }

        @ParameterizedTest(name = "area {0} room {1} boss={2}")
        @CsvSource({"1, 8, false", "1, 9, true", "6, 9, true", "0, 0, false"})
        void load_shouldReadBossFlag(int type, int roomId, boolean expected) {
            final boolean actual = DATA.getRoom(type, roomId).boss();

            assertThat(actual).isEqualTo(expected);
        }

        @Test
        void load_shouldLeaveTeleportNull_whenRoomIsRiftBounds() {
            final RiftRoomTemplate actual = DATA.getRoom(0, 1);

            assertThat(actual.teleport()).isNull();
            assertThat(actual.spawns()).isEmpty();
        }
    }

    @Nested
    class ParseFile {
        private static final String ROOM =
                "<room id=\"%d\" xMin=\"0\" xMax=\"1\" yMin=\"0\" yMax=\"1\" zMin=\"0\" zMax=\"1\" %s/>";
        private static final String WHOLE_PLACE = "teleportX=\"1\" teleportY=\"2\" teleportZ=\"3\"";

        /** Whoever enters the world is looked for in the waiting room and in the rift zone. */
        @ParameterizedTest(name = "area 0 with room {0} alone has no room {1}")
        @CsvSource({"1, 0", "0, 1"})
        void parseFile_shouldRefuseTheFile_whenAreaZeroLacksARoom(int present, int missing, @TempDir Path folder) {
            final String room = ROOM.formatted(present, WHOLE_PLACE);

            assertThatThrownBy(() -> parse(folder, 0, room))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("DimensionalRift.xml, area 0 has no room " + missing);
        }

        @ParameterizedTest(name = "area {0} room {1} with \"{2}\"")
        @CsvSource({
            "0, 0, ''",
            "1, 1, ''",
            "0, 1, 'teleportX=\"1\"'",
            "0, 0, 'teleportX=\"1\" teleportY=\"2\"'",
            "1, 1, 'teleportY=\"2\" teleportZ=\"3\"'"
        })
        void parseFile_shouldRefuseTheFile_whenARoomHasNoWholePlaceToArrive(
                int area, int room, String place, @TempDir Path folder) {
            assertThatThrownBy(() -> parse(folder, area, ROOM.formatted(room, place)))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("DimensionalRift.xml, area " + area + " room " + room + " has no place");
        }

        // Only files that are refused: the reader is shared, and one that is taken would replace its rooms.
        private static void parse(Path folder, int area, String room) throws IOException {
            final Path file = Files.writeString(folder.resolve("DimensionalRift.xml"), """
                    <rift xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:noNamespaceSchemaLocation="%s">
                    <area type="%d">%s</area>
                    </rift>
                    """.formatted(
                            Path.of("data/xsd/DimensionalRift.xsd").toUri(), area, room));
            DATA.parseFile(file.toFile());
        }
    }
}
