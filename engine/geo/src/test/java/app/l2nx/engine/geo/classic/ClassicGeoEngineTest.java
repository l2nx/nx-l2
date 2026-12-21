/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.geo.classic;

import static app.l2nx.engine.geo.classic.fixture.TestTile.world;
import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.engine.geo.Obstacles;
import app.l2nx.engine.geo.classic.fixture.InstanceObstacles;
import app.l2nx.engine.geo.classic.fixture.TestTile;
import app.l2nx.engine.geo.classic.fixture.TestTile.Layer;
import app.l2nx.engine.geo.classic.geodata.Direction;
import app.l2nx.engine.geo.classic.geodata.Geodata;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ClassicGeoEngineTest {
    private static final int WORLD = 0;
    private static final int INSTANCE = 7;
    private static final ClassicGeoSettings SETTINGS = ClassicGeoSettings.builder()
            .pathfinding(true)
            .pathBufferSizes(List.of(100, 128))
            .lowWeight(0.5f)
            .mediumWeight(2)
            .highWeight(3)
            .diagonalWeight(0.707f)
            .advancedDiagonalStrategy(false)
            .maxPostfilterPasses(3)
            .build();
    private static final Layer PLATEAU = new Layer(200, Direction.ALL);
    private static final Layer ENCLOSED = new Layer(0, 0);

    @TempDir
    private Path directory;

    private GeoEngine engine(TestTile tile) throws IOException {
        return engine(tile, InstanceObstacles.NONE, SETTINGS);
    }

    private GeoEngine engine(TestTile tile, Obstacles obstacles, ClassicGeoSettings settings) throws IOException {
        tile.write(directory);
        return new ClassicGeoEngine(Geodata.load(directory), obstacles, settings);
    }

    private static TestTile walled() {
        return new TestTile()
                .cells(20, 0, 22, 30, PLATEAU)
                .cells(19, 0, 19, 30, new Layer(0, Direction.ALL & ~Direction.EAST))
                .cells(23, 0, 23, 30, new Layer(0, Direction.ALL & ~Direction.WEST));
    }

    @Nested
    class Height {
        @ParameterizedTest(name = "asked at {0}: {1}")
        @CsvSource({"0,0", "90,0", "110,200", "500,200"})
        void height_shouldAnswerTheNearestLayer_whenTheCellHasSeveral(int z, int expected) throws IOException {
            final GeoEngine engine = engine(new TestTile().cell(3, 5, new Layer(0, Direction.ALL), PLATEAU));

            assertThat(engine.height(world(3), world(5), z)).isEqualTo(expected);
        }

        @Test
        void height_shouldTakeTheLayerBelow_whenTheNearestIsAnotherFloorAbove() throws IOException {
            final GeoEngine engine =
                    engine(new TestTile().cell(3, 5, new Layer(-4000, Direction.ALL), new Layer(1200, Direction.ALL)));

            assertThat(engine.height(world(3), world(5), 0)).isEqualTo(-4000);
        }
    }

    @Nested
    class CanSee {
        @Test
        void canSee_shouldStopAtAWall() throws IOException {
            final GeoEngine engine = engine(walled());

            assertThat(engine.canSee(world(10), world(10), 0, world(30), world(10), 0, WORLD))
                    .as("through the wall")
                    .isFalse();
            assertThat(engine.canSee(world(10), world(40), 0, world(30), world(40), 0, WORLD))
                    .as("past its end")
                    .isTrue();
        }

        @Test
        void canSee_shouldAskTheObstaclesOfTheInstance() throws IOException {
            final GeoEngine engine = engine(new TestTile(), new InstanceObstacles(INSTANCE, -1), SETTINGS);

            assertThat(engine.canSee(world(1), world(1), 0, world(5), world(1), 0, INSTANCE))
                    .isFalse();
            assertThat(engine.canSee(world(1), world(1), 0, world(5), world(1), 0, WORLD))
                    .isTrue();
        }
    }

    @Nested
    class CanMove {
        @ParameterizedTest(name = "a step of {0}: {1}")
        @CsvSource({"40,true", "48,false"})
        void canMove_shouldClimbOnlyWithinTheStepLimit(int height, boolean expected) throws IOException {
            final GeoEngine engine = engine(new TestTile().cells(20, 0, 30, 20, new Layer(height, Direction.ALL)));

            assertThat(engine.canMove(world(10), world(10), 0, world(25), world(10), height, WORLD))
                    .isEqualTo(expected);
        }

        @Test
        void canMove_shouldStop_whereACellIsClosedInTheDirectionOfTheMove() throws IOException {
            final GeoEngine engine = engine(new TestTile().cell(12, 10, new Layer(0, Direction.ALL & ~Direction.EAST)));

            assertThat(engine.canMove(world(10), world(10), 0, world(15), world(10), 0, WORLD))
                    .as("east")
                    .isFalse();
            assertThat(engine.canMove(world(15), world(10), 0, world(10), world(10), 0, WORLD))
                    .as("west")
                    .isTrue();
        }

        @Test
        void canMove_shouldNotCutACorner() throws IOException {
            final GeoEngine engine =
                    engine(new TestTile().cell(11, 10, new Layer(0, Direction.ALL & ~Direction.SOUTH)));

            assertThat(engine.canMove(world(10), world(10), 0, world(11), world(11), 0, WORLD))
                    .isFalse();
        }

        @Test
        void canMove_shouldAskTheObstaclesOfTheInstance() throws IOException {
            final GeoEngine engine = engine(new TestTile(), new InstanceObstacles(-1, INSTANCE), SETTINGS);

            assertThat(engine.canMove(world(1), world(1), 0, world(5), world(1), 0, INSTANCE))
                    .isFalse();
            assertThat(engine.canMove(world(1), world(1), 0, world(5), world(1), 0, WORLD))
                    .isTrue();
        }
    }

    @Nested
    class Reachable {
        @Test
        void reachable_shouldStopInTheLastCellBeforeAWall() throws IOException {
            final GeoEngine engine = engine(walled());

            assertThat(engine.reachable(world(10), world(10), 0, world(30), world(10), 0, WORLD))
                    .isEqualTo(new GeoPoint(world(19), world(10), 0));
        }

        @Test
        void reachable_shouldStopBeforeAnEnclosedCell() throws IOException {
            final GeoEngine engine = engine(new TestTile().cell(12, 10, ENCLOSED));

            assertThat(engine.reachable(world(10), world(10), 0, world(12), world(10), 0, WORLD))
                    .isEqualTo(new GeoPoint(world(11), world(10), 0));
        }

        @Test
        void reachable_shouldBeTheTarget_whenNothingIsInTheWay() throws IOException {
            final GeoEngine engine = engine(new TestTile());

            assertThat(engine.reachable(world(10), world(10), 0, world(30) + 3, world(12) - 5, 0, WORLD))
                    .isEqualTo(new GeoPoint(world(30) + 3, world(12) - 5, 0));
        }

        @Test
        void reachable_shouldStayAtTheStart_whenAnObstacleOfTheInstanceIsInTheWay() throws IOException {
            final GeoEngine engine = engine(new TestTile(), new InstanceObstacles(-1, INSTANCE), SETTINGS);

            assertThat(engine.reachable(world(1), world(1), 0, world(5), world(1), 0, INSTANCE))
                    .isEqualTo(new GeoPoint(world(1), world(1), 0));
        }
    }

    @Nested
    class Standable {
        @Test
        void standable_shouldRejectAnEnclosedCell() throws IOException {
            final GeoEngine engine = engine(new TestTile().cell(12, 10, ENCLOSED));

            assertThat(engine.standable(world(12), world(10), 0)).isFalse();
            assertThat(engine.standable(world(13), world(10), 0)).isTrue();
        }
    }

    @Nested
    class FindPath {
        @Test
        void findPath_shouldLeadAroundAWall() throws IOException {
            final GeoEngine engine = engine(walled());

            final List<GeoPoint> actual =
                    engine.findPath(world(10), world(25), 0, world(30), world(25), 0, WORLD, true);

            assertThat(actual).hasSizeGreaterThan(1).last().isEqualTo(new GeoPoint(world(30), world(25), 0));
            GeoPoint from = new GeoPoint(world(10), world(25), 0);
            for (GeoPoint to : actual) {
                assertThat(engine.canMove(from.x(), from.y(), from.z(), to.x(), to.y(), to.z(), WORLD))
                        .as("%s to %s", from, to)
                        .isTrue();
                from = to;
            }
        }

        @Test
        void findPath_shouldBeEmpty_whenTheTargetIsWalledIn() throws IOException {
            final GeoEngine engine = engine(new TestTile()
                    .cell(19, 10, new Layer(0, Direction.ALL & ~Direction.EAST))
                    .cell(21, 10, new Layer(0, Direction.ALL & ~Direction.WEST))
                    .cell(20, 9, new Layer(0, Direction.ALL & ~Direction.SOUTH))
                    .cell(20, 11, new Layer(0, Direction.ALL & ~Direction.NORTH)));

            assertThat(engine.findPath(world(10), world(10), 0, world(20), world(10), 0, WORLD, true))
                    .isEmpty();
        }

        @Test
        void findPath_shouldEndAtTheTarget_whenTheStartIsInItsCell() throws IOException {
            final GeoEngine engine = engine(new TestTile());

            assertThat(engine.findPath(world(10) - 2, world(10), 0, world(10) + 2, world(10), 0, WORLD, true))
                    .containsExactly(new GeoPoint(world(10), world(10), 0));
        }
    }

    @Nested
    class Pathfinding {
        @Test
        void pathfinding_shouldBeOff_whenTheSettingsDisableIt() throws IOException {
            final GeoEngine engine = engine(
                    new TestTile(),
                    InstanceObstacles.NONE,
                    SETTINGS.toBuilder().pathfinding(false).build());

            assertThat(engine.pathfinding()).isFalse();
        }

        @Test
        void pathfinding_shouldBeOff_andEveryDirectionOpen_whenNoTileIsLoaded() {
            final GeoEngine engine = new ClassicGeoEngine(Geodata.load(directory), InstanceObstacles.NONE, SETTINGS);

            assertThat(engine.pathfinding()).isFalse();
            assertThat(engine.covers(world(1), world(1))).isFalse();
            assertThat(engine.height(world(1), world(1), 123)).isEqualTo(123);
            assertThat(engine.standable(world(1), world(1), 123)).isTrue();
            assertThat(engine.canSee(world(1), world(1), 0, world(90), world(50), 900, WORLD))
                    .isTrue();
            assertThat(engine.canMove(world(1), world(1), 0, world(90), world(50), 900, WORLD))
                    .isTrue();
            assertThat(engine.reachable(world(1), world(1), 0, world(90), world(50), 900, WORLD))
                    .isEqualTo(new GeoPoint(world(90), world(50), 900));
        }
    }
}
