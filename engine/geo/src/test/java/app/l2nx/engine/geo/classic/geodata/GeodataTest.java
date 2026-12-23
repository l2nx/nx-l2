/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.geo.classic.geodata;

import static app.l2nx.engine.geo.classic.fixture.TestTile.TILE_X;
import static app.l2nx.engine.geo.classic.fixture.TestTile.TILE_Y;
import static app.l2nx.engine.geo.classic.fixture.TestTile.world;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.engine.geo.classic.fixture.TestTile;
import app.l2nx.engine.geo.classic.fixture.TestTile.Layer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GeodataTest {
    private static final int GEO_X = Geodata.toGeoX(world(3));
    private static final int GEO_Y = Geodata.toGeoY(world(5));

    @TempDir
    private Path directory;

    @Nested
    class Close {
        @Test
        void close_shouldTouchOnlyTheNearestLayer() throws IOException {
            new TestTile()
                    .cell(3, 5, new Layer(0, Direction.ALL), new Layer(200, Direction.ALL))
                    .write(directory);
            final Geodata geodata = Geodata.load(directory);

            geodata.close(GEO_X, GEO_Y, 190, Direction.NORTH);

            assertThat(geodata.openDirections(GEO_X, GEO_Y, 200)).isEqualTo(Direction.ALL & ~Direction.NORTH);
            assertThat(geodata.openDirections(GEO_X, GEO_Y, 0)).isEqualTo(Direction.ALL);
            assertThat(geodata.nearestZ(GEO_X, GEO_Y, 190)).isEqualTo(200);
        }

        @Test
        void close_shouldTakeNoMemory_whenTheCellIsClosedAlready() throws IOException {
            new TestTile().cell(3, 5, new Layer(0, Direction.EAST)).write(directory);
            final Geodata geodata = Geodata.load(directory);
            final long expected = geodata.memoryUsed();

            geodata.close(GEO_X, GEO_Y, 0, Direction.WEST);

            assertThat(geodata.memoryUsed()).isEqualTo(expected);
        }

        @Test
        void close_shouldLeaveTheOtherBlocksOpen_thatHadTheSameCells() throws IOException {
            new TestTile()
                    .cells(0, 0, 15, 7, new Layer(0, Direction.ALL), new Layer(200, Direction.ALL))
                    .write(directory);
            final Geodata geodata = Geodata.load(directory);

            geodata.close(GEO_X, GEO_Y, 200, Direction.NORTH);

            assertThat(geodata.openDirections(GEO_X, GEO_Y, 200)).isEqualTo(Direction.ALL & ~Direction.NORTH);
            assertThat(geodata.openDirections(GEO_X + 8, GEO_Y, 200)).isEqualTo(Direction.ALL);
        }

        @Test
        void close_shouldSplitAFlatBlock_leavingItsOtherCellsOpen() throws IOException {
            new TestTile().write(directory);
            final Geodata geodata = Geodata.load(directory);

            geodata.close(GEO_X, GEO_Y, 0, Direction.WEST);

            assertThat(geodata.openDirections(GEO_X, GEO_Y, 0)).isEqualTo(Direction.ALL & ~Direction.WEST);
            assertThat(geodata.openDirections(GEO_X + 1, GEO_Y, 0)).isEqualTo(Direction.ALL);
        }
    }

    @Nested
    class MemoryUsed {
        @Test
        void memoryUsed_shouldCountEqualBlocksOnce() throws IOException {
            final Layer[] floors = {new Layer(0, Direction.ALL), new Layer(200, Direction.EAST)};
            new TestTile().cells(0, 0, 7, 7, floors).write(directory);
            final long one = Geodata.load(directory).memoryUsed();
            new TestTile().cells(0, 0, 63, 63, floors).write(directory);

            assertThat(Geodata.load(directory).memoryUsed()).isEqualTo(one);
        }
    }

    @Nested
    class SaveTile {
        @Test
        void saveTile_shouldWriteAFileThatLoadsBack() throws IOException {
            new TestTile()
                    .cell(3, 5, new Layer(-16, Direction.EAST))
                    .cell(30, 5, new Layer(-800, Direction.SOUTH), new Layer(200, Direction.ALL))
                    .write(directory);
            final Path file = directory.resolve(Geodata.fileName(TILE_X, TILE_Y));
            final byte[] expected = Files.readAllBytes(file);
            final Geodata geodata = Geodata.load(directory);
            Files.delete(file);

            geodata.saveTile(TILE_X, TILE_Y, file);

            assertThat(Files.readAllBytes(file)).isEqualTo(expected);
        }
    }

    @Nested
    class PutTile {
        @Test
        void putTile_shouldDropTheEdits() throws IOException {
            new TestTile().write(directory);
            final Geodata geodata = Geodata.load(directory);
            geodata.close(GEO_X, GEO_Y, 0, Direction.WEST);

            geodata.putTile(TILE_X, TILE_Y, geodata.readTile(TILE_X, TILE_Y));

            assertThat(geodata.openDirections(GEO_X, GEO_Y, 0)).isEqualTo(Direction.ALL);
        }

        @Test
        void readTile_shouldNameTheFile_whenItIsCorrupted() throws IOException {
            new TestTile().write(directory);
            final Geodata geodata = Geodata.load(directory);
            Files.write(directory.resolve(Geodata.fileName(TILE_X, TILE_Y)), new byte[] {9});

            assertThatThrownBy(() -> geodata.readTile(TILE_X, TILE_Y))
                    .hasMessageContaining(Geodata.fileName(TILE_X, TILE_Y));
        }
    }
}
