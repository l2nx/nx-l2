/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.geo.classic;

import static app.l2nx.engine.geo.classic.fixture.TestTile.world;
import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.engine.geo.classic.fixture.InstanceObstacles;
import app.l2nx.engine.geo.classic.fixture.TestTile;
import app.l2nx.engine.geo.classic.fixture.TestTile.Layer;
import app.l2nx.engine.geo.classic.geodata.Direction;
import app.l2nx.engine.geo.classic.geodata.Geodata;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

/** The swimmer goes from cell 5 to cell 15 of a sea 800 deep; each case builds something into cell 10 and beyond. */
class StraightSwimTest {
    private static final ClassicGeoSettings SETTINGS = ClassicGeoSettings.builder()
            .pathfinding(false)
            .pathBufferSizes(List.of(100, 128))
            .build();
    private static final Layer BED = new Layer(-800, Direction.ALL);
    private static final Layer ROOF = new Layer(-8, Direction.ALL);
    private static final int EAST_ONLY_CLOSED = Direction.ALL & ~Direction.EAST;
    private static final int WEST_ONLY_CLOSED = Direction.ALL & ~Direction.WEST;

    @TempDir
    private Path directory;

    static Stream<Arguments> ways() {
        return Stream.of(
                way("open sea", tile -> tile, -8, -8, 15, -8),
                way("a dive ends on the bottom", tile -> tile, -8, -2_000, 15, -800),
                way("a beach", tile -> beyond(tile, new Layer(-40, Direction.ALL)), -8, -8, 15, -8),
                way("a step up to the shore", tile -> beyond(tile, new Layer(24, Direction.ALL)), -8, -8, 15, 24),
                way("a quay too high", tile -> beyond(tile, new Layer(96, Direction.ALL)), -8, -8, 9, -8),
                way(
                        "a house on the shore, closed to the sea",
                        tile -> beyond(tile, new Layer(-16, WEST_ONLY_CLOSED)),
                        -8,
                        -8,
                        9,
                        -8),
                way("a pier well above", tile -> beyond(tile, BED, new Layer(96, Direction.ALL)), -8, -8, 15, -8),
                way("a pier just above", tile -> beyond(tile, BED, new Layer(16, Direction.ALL)), -8, -8, 15, -8),
                way(
                        "up into a pier",
                        tile -> tile.cells(0, 0, 20, 10, BED, new Layer(16, Direction.ALL)),
                        -8,
                        400,
                        15,
                        15),
                way(
                        "from below the ground of a beach",
                        tile -> tile.cells(0, 0, 20, 10, new Layer(-40, Direction.ALL)),
                        -140,
                        -140,
                        15,
                        -40),
                way(
                        "shallow water under a deck",
                        tile -> tile.cells(0, 0, 20, 10, new Layer(-40, Direction.ALL))
                                .cells(10, 0, 20, 10, new Layer(-40, Direction.ALL), new Layer(16, Direction.ALL)),
                        -16,
                        -16,
                        15,
                        -16),
                way(
                        "a harbour step from shallow water",
                        tile -> tile.cells(0, 0, 20, 10, new Layer(-40, Direction.ALL))
                                .cells(10, 0, 20, 10, new Layer(24, Direction.ALL)),
                        -8,
                        -8,
                        15,
                        24),
                way(
                        "a closed edge under an island in the sky",
                        tile -> tile.cells(0, 0, 20, 10, BED, new Layer(8_000, Direction.ALL))
                                .cells(9, 0, 9, 10, new Layer(-800, EAST_ONLY_CLOSED), new Layer(8_000, Direction.ALL)),
                        -8,
                        -8,
                        15,
                        -8),
                way("a pillar of a pier", tile -> tile.cell(10, 5, new Layer(96, Direction.ALL)), -8, -8, 9, -8),
                way("a cliff under water", tile -> beyond(tile, new Layer(-400, WEST_ONLY_CLOSED)), -8, -8, 15, -8),
                way(
                        "rock with a floor far above",
                        tile -> beyond(tile, new Layer(2_400, Direction.ALL), new Layer(4_000, Direction.ALL)),
                        -8,
                        -8,
                        9,
                        -8),
                way(
                        "along the bottom to a closed side",
                        tile -> tile.cell(9, 5, new Layer(-800, EAST_ONLY_CLOSED)),
                        -790,
                        -790,
                        9,
                        -790),
                way(
                        "over that closed side",
                        tile -> tile.cell(9, 5, new Layer(-800, EAST_ONLY_CLOSED)),
                        -8,
                        -8,
                        15,
                        -8),
                way(
                        "along the bottom down a slope that is too steep to climb",
                        tile -> beyond(tile, new Layer(-816, Direction.ALL))
                                .cells(10, 0, 10, 10, new Layer(-816, WEST_ONLY_CLOSED)),
                        -800,
                        -800,
                        15,
                        -800),
                way(
                        "along the bottom up that slope",
                        tile -> beyond(tile, new Layer(-784, Direction.ALL))
                                .cells(9, 0, 9, 10, new Layer(-800, EAST_ONLY_CLOSED)),
                        -800,
                        -800,
                        15,
                        -784),
                way(
                        "along the bottom to a fence on a slope",
                        tile -> beyond(tile, new Layer(-816, WEST_ONLY_CLOSED))
                                .cells(9, 0, 9, 10, new Layer(-800, EAST_ONLY_CLOSED)),
                        -800,
                        -800,
                        9,
                        -800),
                way(
                        "down a steep slope in a flooded cave",
                        tile -> tile.cells(0, 0, 9, 10, BED, ROOF)
                                .cells(10, 0, 10, 10, new Layer(-816, WEST_ONLY_CLOSED), ROOF)
                                .cells(11, 0, 20, 10, new Layer(-816, Direction.ALL), ROOF),
                        -400,
                        -400,
                        15,
                        -400),
                way(
                        "along the bottom up a cliff that ends below the goal",
                        tile -> beyond(tile, new Layer(-560, Direction.ALL))
                                .cells(9, 0, 9, 10, new Layer(-800, EAST_ONLY_CLOSED)),
                        -800,
                        -560,
                        15,
                        -560),
                way(
                        "up along a cliff that ends above the goal",
                        tile -> beyond(tile, new Layer(-200, Direction.ALL)),
                        -800,
                        -400,
                        9,
                        -400),
                way(
                        "up a cliff to a fence on its edge",
                        tile -> beyond(tile, new Layer(-560, WEST_ONLY_CLOSED))
                                .cells(9, 0, 9, 10, new Layer(-800, EAST_ONLY_CLOSED)),
                        -800,
                        -560,
                        9,
                        -560),
                way(
                        "up a cliff under a deck",
                        tile -> beyond(tile, new Layer(-560, Direction.ALL))
                                .cells(9, 0, 9, 10, BED, new Layer(-640, Direction.ALL)),
                        -800,
                        -560,
                        9,
                        -641),
                way("the wall of a flooded room", StraightSwimTest::room, -400, -400, 9, -400),
                way("through the ceiling of a room", StraightSwimTest::room, -400, 400, 9, -9));
    }

    private static Arguments way(String name, UnaryOperator<TestTile> scene, int fromZ, int toZ, int cell, int z) {
        return Arguments.of(Named.of(name, scene), fromZ, toZ, cell, z);
    }

    private static TestTile beyond(TestTile tile, Layer... layers) {
        return tile.cells(10, 0, 20, 10, layers);
    }

    private static TestTile room(TestTile tile) {
        return tile.cells(0, 0, 20, 10, BED, ROOF).cells(9, 0, 9, 10, new Layer(-800, EAST_ONLY_CLOSED), ROOF);
    }

    @ParameterizedTest(name = "{0}: from {1} to {2}")
    @MethodSource("ways")
    void swim_shouldEndWhereSomethingBarsTheWay(UnaryOperator<TestTile> scene, int fromZ, int toZ, int cell, int z)
            throws IOException {
        scene.apply(new TestTile().cells(0, 0, 20, 10, BED)).write(directory);
        final ClassicGeoEngine engine = new ClassicGeoEngine(Geodata.load(directory), InstanceObstacles.NONE, SETTINGS);

        final GeoPoint actual = engine.swim(world(5), world(5), fromZ, world(15), world(5), toZ, 0);

        assertThat(actual).isEqualTo(new GeoPoint(world(cell), world(5), z));
    }

    /**
     * Along a slope that rises by 48 to the north and to the west, from cell 5 5 to cell 10 0: every cell on the way lies as
     * high as the last one. The pillars stand on both sides of its first corner. The goal is high enough for the way by
     * the upper side.
     */
    @ParameterizedTest(name = "pillar to the east {0}, to the north {1}: gets there {2}")
    @CsvSource({"false,false,true", "true,false,true", "false,true,true", "true,true,false"})
    void swim_shouldGoAlongASlope_pastWhatStandsBesideIt(boolean east, boolean north, boolean arrives)
            throws IOException {
        final TestTile tile = new TestTile();
        for (int x = 0; x <= 20; x++) {
            for (int y = 0; y <= 10; y++) {
                tile.cell(x, y, new Layer(-800 - ((x + y - 10) * 48), Direction.SOUTH | Direction.EAST));
            }
        }
        if (east) {
            tile.cell(6, 5, new Layer(200, Direction.ALL));
        }
        if (north) {
            tile.cell(5, 4, new Layer(200, Direction.ALL));
        }
        tile.write(directory);
        final ClassicGeoEngine engine = new ClassicGeoEngine(Geodata.load(directory), InstanceObstacles.NONE, SETTINGS);

        final GeoPoint actual = engine.swim(world(5), world(5), -800, world(10), world(0), -760, 0);

        assertThat(actual)
                .isEqualTo(arrives ? new GeoPoint(world(10), world(0), -760) : new GeoPoint(world(5), world(5), -760));
    }
}
