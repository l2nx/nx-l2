/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.geo.classic;

import static app.l2nx.engine.geo.classic.fixture.TestTile.SIDE_CELLS;
import static app.l2nx.engine.geo.classic.fixture.TestTile.TILE_X;
import static app.l2nx.engine.geo.classic.fixture.TestTile.TILE_Y;
import static app.l2nx.engine.geo.classic.fixture.TestTile.world;
import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.GeoPath;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.engine.geo.Obstacles;
import app.l2nx.engine.geo.PathSearch;
import app.l2nx.engine.geo.classic.fixture.InstanceObstacles;
import app.l2nx.engine.geo.classic.fixture.TestTile;
import app.l2nx.engine.geo.classic.fixture.TestTile.Layer;
import app.l2nx.engine.geo.classic.geodata.Direction;
import app.l2nx.engine.geo.classic.geodata.Geodata;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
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
    private static final int LAST = SIDE_CELLS - 1;

    @TempDir
    private Path directory;

    private GeoEngine engine(TestTile tile) throws IOException {
        return engine(tile, InstanceObstacles.NONE, SETTINGS);
    }

    private GeoEngine engine(TestTile tile, Obstacles obstacles, ClassicGeoSettings settings) throws IOException {
        tile.write(directory);
        return new ClassicGeoEngine(Geodata.load(directory), obstacles, settings);
    }

    private static final int GROVE_CELLS = 80;

    /** Every eighth cell is a pillar, which its neighbours are closed to. */
    private static TestTile grove() {
        final SplittableRandom random = new SplittableRandom(694);
        final boolean[][] pillars = new boolean[GROVE_CELLS][GROVE_CELLS];
        for (boolean[] row : pillars) {
            for (int y = 0; y < GROVE_CELLS; y++) {
                row[y] = random.nextInt(8) == 0;
            }
        }

        final TestTile tile = new TestTile();
        for (int x = 1; x < (GROVE_CELLS - 1); x++) {
            for (int y = 1; y < (GROVE_CELLS - 1); y++) {
                final int open = Direction.ALL
                        & (pillars[x + 1][y] ? ~Direction.EAST : Direction.ALL)
                        & (pillars[x - 1][y] ? ~Direction.WEST : Direction.ALL)
                        & (pillars[x][y + 1] ? ~Direction.SOUTH : Direction.ALL)
                        & (pillars[x][y - 1] ? ~Direction.NORTH : Direction.ALL);
                tile.cell(x, y, pillars[x][y] ? PLATEAU : new Layer(0, open));
            }
        }
        return tile;
    }

    /** Any place on the ground of the grove, not only the middle of a cell. */
    private static GeoPoint inTheGrove(GeoEngine engine, SplittableRandom random) {
        while (true) {
            final int x = random.nextInt(32, (GROVE_CELLS - 2) * 16);
            final int y = random.nextInt(32, (GROVE_CELLS - 2) * 16);
            if (engine.height(x, y, 0) == 0) {
                return new GeoPoint(x, y, 0);
            }
        }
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
        void canMove_shouldNotCutACorner_ofTheNextTile() throws IOException {
            new TestTile()
                    .cell(0, 10, new Layer(0, Direction.ALL & ~Direction.SOUTH))
                    .write(directory, TILE_X + 1, TILE_Y);
            final GeoEngine engine = engine(new TestTile());

            assertThat(engine.canMove(world(LAST), world(10), 0, world(LAST + 1), world(11), 0, WORLD))
                    .isFalse();
        }

        @Test
        void canMove_shouldNotCutACorner_ofTheTileToTheSouth() throws IOException {
            new TestTile()
                    .cell(10, 0, new Layer(0, Direction.ALL & ~Direction.EAST))
                    .write(directory, TILE_X, TILE_Y + 1);
            final GeoEngine engine = engine(new TestTile());

            assertThat(engine.canMove(world(10), world(LAST), 0, world(11), world(LAST + 1), 0, WORLD))
                    .isFalse();
        }

        @Test
        void canMove_shouldCrossTheEdgeOfATile_whateverIsAtTheOppositeEdge() throws IOException {
            new TestTile().write(directory, TILE_X + 1, TILE_Y);
            final GeoEngine engine = engine(new TestTile().cell(0, 10, ENCLOSED));

            assertThat(engine.canMove(world(LAST), world(10), 0, world(LAST + 1), world(11), 0, WORLD))
                    .isTrue();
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
        void reachable_shouldStopBeforeTheOuterCornerOfALedge() throws IOException {
            final GeoEngine engine = engine(new TestTile().cells(20, 20, 30, 30, new Layer(48, Direction.ALL)));

            assertThat(engine.reachable(world(10), world(10), 0, world(25), world(25), 48, WORLD))
                    .isEqualTo(new GeoPoint(world(19), world(19), 0));
        }

        @Test
        void reachable_shouldCrossAHoleOfTwoCells_inTheLineOfTheWalk() throws IOException {
            final GeoEngine engine = engine(new TestTile().cells(20, 10, 21, 10, new Layer(48, Direction.ALL)));

            assertThat(engine.reachable(world(10), world(10), 0, world(25), world(10), 0, WORLD))
                    .isEqualTo(new GeoPoint(world(25), world(10), 0));
        }

        @ParameterizedTest(name = "from {0} {1} to {2} {3}")
        @CsvSource({"10,10,25,10", "10,10,25,25", "18,0,22,40"})
        void reachable_shouldStopInTheLastCellBeforeALedge_whoseCellsAreOpen(int x, int y, int targetX, int targetY)
                throws IOException {
            final GeoEngine engine = engine(new TestTile().cells(20, 0, 30, 60, new Layer(48, Direction.ALL)));

            final GeoPoint actual = engine.reachable(world(x), world(y), 0, world(targetX), world(targetY), 48, WORLD);

            // On the line of the walk, not in the middle of the cell, where another line leads.
            assertThat(actual.x()).isBetween(world(19) - 8, world(19) + 7);
            assertThat(actual.z()).isZero();
        }

        @Test
        void reachable_shouldPassACell_thatMissesTheLayerOfItsNeighbours() throws IOException {
            final GeoEngine engine = engine(new TestTile().cell(20, 10, PLATEAU));

            assertThat(engine.reachable(world(10), world(10), 0, world(25), world(10), 0, WORLD))
                    .isEqualTo(new GeoPoint(world(25), world(10), 0));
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
    class GroundAfterStep {
        /** A part of a line goes through a part of its cells: who was told of a way is stopped nowhere on it. */
        @Test
        void groundAfterStep_shouldBarNoStep_ofAWayThatWasTold() throws IOException {
            final GeoEngine engine = engine(grove());
            final SplittableRandom random = new SplittableRandom(1);

            for (int way = 0; way < 3_000; way++) {
                final GeoPoint start = inTheGrove(engine, random);
                final GeoPoint goal = inTheGrove(engine, random);
                final GeoPoint end = engine.reachable(start.x(), start.y(), 0, goal.x(), goal.y(), 0, WORLD);

                assertThat(stepsTo(engine, start, end))
                        .as("%s to %s", start, end)
                        .isTrue();
            }
        }

        private static boolean stepsTo(GeoEngine engine, GeoPoint start, GeoPoint end) {
            double x = start.x();
            double y = start.y();
            for (double left; (left = Math.hypot(end.x() - x, end.y() - y)) > 0; ) {
                final double part = Math.min(1, 6 / left);
                final double nextX = part == 1 ? end.x() : x + ((end.x() - x) * part);
                final double nextY = part == 1 ? end.y() : y + ((end.y() - y) * part);
                if (engine.groundAfterStep(x, y, 0, nextX, nextY, WORLD) == GeoEngine.NO_WAY) {
                    return false;
                }
                x = nextX;
                y = nextY;
            }
            return true;
        }

        @ParameterizedTest(name = "up {0}: {1}")
        @CsvSource({"40,40", "48,-2147483648"})
        void groundAfterStep_shouldAnswerTheGround_withinTheStepLimit(int height, int expected) throws IOException {
            final GeoEngine engine = engine(new TestTile().cells(11, 0, 30, 20, new Layer(height, Direction.ALL)));

            assertThat(engine.groundAfterStep(world(10) + 0.5, world(10), 0, world(11) - 0.5, world(10), WORLD))
                    .isEqualTo(expected);
        }

        @Test
        void groundAfterStep_shouldAskTheObstaclesOfTheInstance() throws IOException {
            final GeoEngine engine = engine(new TestTile(), new InstanceObstacles(-1, INSTANCE), SETTINGS);

            assertThat(engine.groundAfterStep(world(1), world(1), 0, world(2), world(1), INSTANCE))
                    .isEqualTo(GeoEngine.NO_WAY);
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

            final GeoPath actual = engine.straighten(
                    engine.pathSearch().findPath(world(10), world(25), 0, world(30), world(25), 0),
                    new GeoPoint(world(10), world(25), 0),
                    WORLD,
                    true);

            assertThat(actual.complete()).isTrue();
            assertThat(actual.turns()).hasSizeGreaterThan(1).last().isEqualTo(new GeoPoint(world(30), world(25), 0));
            GeoPoint from = new GeoPoint(world(10), world(25), 0);
            for (GeoPoint to : actual.turns()) {
                assertThat(engine.canMove(from.x(), from.y(), from.z(), to.x(), to.y(), to.z(), WORLD))
                        .as("%s to %s", from, to)
                        .isTrue();
                from = to;
            }
        }

        /** From the place itself, past the corners the search goes round by the sides. */
        @Test
        void straighten_shouldLeadThroughOpenCellsOnly() throws IOException {
            final GeoEngine engine = engine(grove());
            final PathSearch search = engine.pathSearch();
            final SplittableRandom random = new SplittableRandom(2);

            for (int way = 0; way < 500; way++) {
                final GeoPoint start = inTheGrove(engine, random);
                final GeoPoint goal = inTheGrove(engine, random);
                GeoPoint from = start;
                for (GeoPoint to : engine.straighten(
                                search.findPath(start.x(), start.y(), 0, goal.x(), goal.y(), 0), start, WORLD, false)
                        .turns()) {
                    assertThat(engine.canMove(from.x(), from.y(), from.z(), to.x(), to.y(), to.z(), WORLD))
                            .as("%s to %s on the way from %s to %s", from, to, start, goal)
                            .isTrue();
                    from = to;
                }
            }
        }

        @ParameterizedTest(name = "a ledge of {0}: {1}")
        @CsvSource({"40,true", "48,false"})
        void findPath_shouldClimbOnlyWithinTheStepLimit(int height, boolean expected) throws IOException {
            final GeoEngine engine = engine(new TestTile().cells(20, 0, 90, 90, new Layer(height, Direction.ALL)));

            final GeoPath actual = engine.pathSearch().findPath(world(15), world(20), 0, world(25), world(20), height);

            assertThat(actual.complete()).isEqualTo(expected);
        }

        @Test
        void findPath_shouldEndAtTheReachableCellNearestToTheTarget_whenTheTargetIsWalledIn() throws IOException {
            final GeoEngine engine = engine(new TestTile()
                    .cell(19, 10, new Layer(0, Direction.ALL & ~Direction.EAST))
                    .cell(21, 10, new Layer(0, Direction.ALL & ~Direction.WEST))
                    .cell(20, 9, new Layer(0, Direction.ALL & ~Direction.SOUTH))
                    .cell(20, 11, new Layer(0, Direction.ALL & ~Direction.NORTH)));

            final GeoPath actual = engine.pathSearch().findPath(world(10), world(10), 0, world(20), world(10), 0);

            assertThat(actual.complete()).isFalse();
            assertThat(actual.turns()).last().isEqualTo(new GeoPoint(world(19), world(10), 0));
        }

        @Test
        void findPath_shouldPreferTheTargetsFloor_toACellBelowIt() throws IOException {
            final GeoEngine engine = engine(new TestTile()
                    .cells(20, 5, 20, 15, new Layer(0, Direction.ALL), new Layer(800, 0))
                    .cells(12, 10, 13, 10, new Layer(0, Direction.ALL), new Layer(800, 0)));

            final GeoPath actual = engine.pathSearch().findPath(world(10), world(10), 0, world(20), world(10), 800);

            assertThat(actual.complete())
                    .as("the cell under the target is not the target")
                    .isFalse();
        }

        @Test
        void findPath_shouldLeaveObstaclesToTheCaller() throws IOException {
            final GeoEngine engine = engine(new TestTile(), new InstanceObstacles(-1, INSTANCE), SETTINGS);

            assertThat(engine.pathSearch()
                            .findPath(world(10), world(10), 0, world(20), world(10), 0)
                            .complete())
                    .isTrue();
            assertThat(engine.obstructed(world(10), world(10), 0, world(20), world(10), 0, INSTANCE))
                    .isTrue();
            assertThat(engine.obstructed(world(10), world(10), 0, world(20), world(10), 0, WORLD))
                    .isFalse();
        }

        /** They belong to the world, and a search may run beside it. */
        @Test
        void findPath_shouldNeverAskForObstacles() throws IOException {
            final Obstacles asked = new Obstacles() {
                @Override
                public boolean blockSight(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId) {
                    throw new AssertionError("asked for an obstacle to the sight");
                }

                @Override
                public boolean blockMovement(
                        int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId) {
                    throw new AssertionError("asked for an obstacle to a walk");
                }
            };

            final GeoPath actual = engine(walled(), asked, SETTINGS)
                    .pathSearch()
                    .findPath(world(10), world(25), 0, world(30), world(25), 0);

            assertThat(actual.turns()).hasSizeGreaterThan(1);
        }

        @Test
        void findPath_shouldFindTheSameWay_onManyThreadsWhileCellsAreEdited() throws Exception {
            walled().write(directory);
            final Geodata geodata = Geodata.load(directory);
            final GeoEngine engine = new ClassicGeoEngine(geodata, InstanceObstacles.NONE, SETTINGS);
            // Two threads in the memory of one search may never end.
            assertThat(engine.pathSearch()).isNotSameAs(engine.pathSearch());
            final GeoPath expected = engine.pathSearch().findPath(world(10), world(25), 0, world(30), world(25), 0);
            final Callable<Set<GeoPath>> searches = () -> {
                final PathSearch search = engine.pathSearch();
                final Set<GeoPath> found = new HashSet<>();
                for (int i = 0; i < 300; i++) {
                    found.add(search.findPath(world(10), world(25), 0, world(30), world(25), 0));
                }
                return found;
            };

            try (ExecutorService threads = Executors.newFixedThreadPool(4)) {
                final List<Future<Set<GeoPath>>> running = IntStream.range(0, 4)
                        .mapToObj(_ -> threads.submit(searches))
                        .toList();
                while (!running.stream().allMatch(Future::isDone)) {
                    geodata.close(Geodata.toGeoX(world(1_500)), Geodata.toGeoY(world(1_500)), 0, Direction.NORTH);
                    geodata.open(Geodata.toGeoX(world(1_500)), Geodata.toGeoY(world(1_500)), 0, Direction.NORTH);
                }
                for (Future<Set<GeoPath>> thread : running) {
                    assertThat(thread.get()).containsExactly(expected);
                }
            }
        }

        /** The door stands on the straight line, the way found leads past it. */
        @Test
        void straighten_shouldKeepATurn_whenAClosedDoorStandsOnTheShortcut() throws IOException {
            final GeoPoint start = new GeoPoint(world(10), world(10), 0);
            final GeoPoint turn = new GeoPoint(world(20), world(30), 0);
            final GeoPath past = new GeoPath(List.of(turn, turn, new GeoPoint(world(30), world(10), 0)), true);
            final Obstacles door = new Obstacles() {
                @Override
                public boolean blockSight(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId) {
                    return false;
                }

                @Override
                public boolean blockMovement(
                        int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId) {
                    return (instanceId == INSTANCE) && (y == targetY);
                }
            };
            final GeoEngine engine = engine(new TestTile(), door, SETTINGS);

            assertThat(engine.straighten(past, start, INSTANCE, true).turns())
                    .containsExactly(turn, past.turns().getLast());
            assertThat(engine.straighten(past, start, WORLD, true).turns())
                    .as("in an instance without the door")
                    .containsExactly(past.turns().getLast());
        }

        @Test
        void findPath_shouldSearchUpToTheLongestPath_andNotBeyond() throws IOException {
            final GeoEngine engine = engine(new TestTile());
            final int longest = engine.longestPath();

            assertThat(engine.pathSearch()
                            .findPath(world(10), world(10), 0, world(10) + longest, world(10), 0)
                            .complete())
                    .isTrue();
            assertThat(engine.pathSearch().findPath(world(10), world(10), 0, world(11) + longest, world(10), 0))
                    .isEqualTo(GeoPath.NONE);
        }

        @Test
        void findPath_shouldLeadNowhere_whenTheStartIsTheNearestReachableCell() throws IOException {
            final GeoEngine engine = engine(new TestTile()
                    .cells(20, 0, 20, 2047, new Layer(0, Direction.NORTH | Direction.SOUTH))
                    .cells(19, 0, 19, 2047, new Layer(0, Direction.ALL & ~Direction.EAST)));

            assertThat(engine.pathSearch().findPath(world(19), world(100), 0, world(25), world(100), 0))
                    .isEqualTo(GeoPath.NONE);
        }

        @Test
        void findPath_shouldEndAtTheTarget_whenTheStartIsInItsCell() throws IOException {
            final GeoEngine engine = engine(new TestTile());

            assertThat(engine.pathSearch()
                            .findPath(world(10) - 2, world(10), 0, world(10) + 2, world(10), 0)
                            .turns())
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
