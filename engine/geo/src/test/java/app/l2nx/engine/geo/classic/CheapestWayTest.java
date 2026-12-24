/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.geo.classic;

import static app.l2nx.engine.geo.classic.fixture.TestTile.world;
import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.GeoPath;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.engine.geo.PathSearch;
import app.l2nx.engine.geo.classic.fixture.InstanceObstacles;
import app.l2nx.engine.geo.classic.fixture.TestTile;
import app.l2nx.engine.geo.classic.fixture.TestTile.Layer;
import app.l2nx.engine.geo.classic.geodata.Direction;
import app.l2nx.engine.geo.classic.geodata.Geodata;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The way a search finds, against the same rules asked without any guess of the way that is left. */
class CheapestWayTest {
    private static final int SIDE = 40;
    private static final int MAPS = 25;
    private static final int WAYS = 40;
    private static final int NO_WAY = Integer.MAX_VALUE;
    private static final Layer PILLAR = new Layer(200, Direction.ALL);

    /** Nothing keeps a way off the walls, so it takes the shortest one. */
    private static final ClassicGeoSettings EVEN = settings(1, 1, 1, 1.414f);

    @TempDir
    private Path directory;

    private GeoEngine engine(TestTile tile, ClassicGeoSettings settings) throws IOException {
        tile.write(directory);
        return new ClassicGeoEngine(Geodata.load(directory), InstanceObstacles.NONE, settings);
    }

    private static ClassicGeoSettings settings(float low, float medium, float high, float diagonal) {
        return ClassicGeoSettings.builder()
                .pathfinding(true)
                .pathBufferSizes(List.of(100, 500))
                .lowWeight(low)
                .mediumWeight(medium)
                .highWeight(high)
                .diagonalWeight(diagonal)
                .maxPostfilterPasses(3)
                .build();
    }

    @ParameterizedTest(name = "low {0}, near a wall {1}, at a wall {2}, slantwise {3}")
    @CsvSource({"0.5,2,3,0.707", "2,1,3,4", "1,1,1,3", "3,3,1,0.3"})
    void findPath_shouldFindTheCheapestWay_andOneAWalkCanTake(float low, float medium, float high, float diagonal)
            throws IOException {
        final ClassicGeoSettings settings = settings(low, medium, high, diagonal);
        final SplittableRandom random = new SplittableRandom(829);
        for (int map = 0; map < MAPS; map++) {
            final Pillars pillars = new Pillars(random, 3 + random.nextInt(10), settings);
            final GeoEngine engine = engine(pillars.tile(), settings);
            final PathSearch search = engine.pathSearch();
            for (int way = 0; way < WAYS; way++) {
                final int from = pillars.anyGround(random);
                final int to = pillars.anyGround(random);

                final GeoPath actual = search.findPath(x(from), y(from), 0, x(to), y(to), 0);

                final int cheapest = pillars.cheapest(from, to);
                assertThat(actual.complete()).as("map %s way %s", map, way).isEqualTo(cheapest != NO_WAY);
                if (actual.complete()) {
                    assertThat(pillars.price(from, actual.turns()))
                            .as("map %s way %s: %s", map, way, actual)
                            .isEqualTo(cheapest);
                }
                assertThatAWalkCanTake(engine, new GeoPoint(x(from), y(from), 0), actual);
            }
        }
    }

    private static void assertThatAWalkCanTake(GeoEngine engine, GeoPoint start, GeoPath path) {
        GeoPoint from = start;
        for (GeoPoint to : path.turns()) {
            assertThat(engine.canMove(from.x(), from.y(), from.z(), to.x(), to.y(), to.z(), 0))
                    .as("%s to %s", from, to)
                    .isTrue();
            from = to;
        }
    }

    /** It took steps to the four sides only and looked at the whole square between them, more cells than it may. */
    @Test
    void findPath_shouldReachAFarGoal_slantwiseOverOpenGround() throws IOException {
        final GeoEngine engine = engine(new TestTile(), settings(0.5f, 2, 3, 0.707f));

        final GeoPath actual = engine.pathSearch().findPath(world(10), world(10), 0, world(130), world(130), 0);

        assertThat(actual).isEqualTo(new GeoPath(List.of(new GeoPoint(world(130), world(130), 0)), true));
    }

    @Test
    void findPath_shouldGoAroundACorner_notAcrossIt() throws IOException {
        final GeoEngine engine = engine(
                new TestTile()
                        .cell(20, 20, PILLAR)
                        .cell(20, 19, new Layer(0, Direction.ALL & ~Direction.SOUTH))
                        .cell(20, 21, new Layer(0, Direction.ALL & ~Direction.NORTH))
                        .cell(19, 20, new Layer(0, Direction.ALL & ~Direction.EAST))
                        .cell(21, 20, new Layer(0, Direction.ALL & ~Direction.WEST)),
                EVEN);

        final GeoPath actual = engine.pathSearch().findPath(world(20), world(19), 0, world(21), world(20), 0);

        assertThat(actual.turns())
                .containsExactly(new GeoPoint(world(21), world(19), 0), new GeoPoint(world(21), world(20), 0));
    }

    /** The cell it leaves is open to both sides, the one beside is not. */
    @Test
    void findPath_shouldGoAroundTheEndOfAWall_betweenTwoCells() throws IOException {
        final GeoEngine engine = engine(
                new TestTile()
                        .cells(21, 20, 60, 20, new Layer(0, Direction.ALL & ~Direction.SOUTH))
                        .cells(21, 21, 60, 21, new Layer(0, Direction.ALL & ~Direction.NORTH)),
                EVEN);

        final GeoPath actual = engine.pathSearch().findPath(world(20), world(20), 0, world(21), world(21), 0);

        assertThat(actual.turns())
                .containsExactly(new GeoPoint(world(20), world(21), 0), new GeoPoint(world(21), world(21), 0));
    }

    /** The two pillars touch with their corners, and nobody fits between. */
    @Test
    void findPath_shouldNotSlipBetweenTwoCorners() throws IOException {
        final boolean[][] pillars = new boolean[SIDE][SIDE];
        for (int cell = 0; cell < SIDE; cell++) {
            pillars[cell][SIDE - 1 - cell] = true;
        }
        final Pillars wall = new Pillars(pillars, settings(0.5f, 2, 3, 0.707f));
        final GeoEngine engine = engine(wall.tile(), wall.settings);

        final GeoPath actual = engine.pathSearch().findPath(world(10), world(10), 0, world(30), world(30), 0);

        assertThat(actual.complete()).isFalse();
    }

    private static int x(int cell) {
        return world(cell / SIDE);
    }

    private static int y(int cell) {
        return world(cell % SIDE);
    }

    /** Ground with pillars, a closed ring of them around it. */
    private static final class Pillars {
        private static final int[][] STEPS = {
            {1, 0, Direction.EAST},
            {0, 1, Direction.SOUTH},
            {-1, 0, Direction.WEST},
            {0, -1, Direction.NORTH},
            {1, 1, Direction.SOUTH | Direction.EAST},
            {-1, 1, Direction.SOUTH | Direction.WEST},
            {1, -1, Direction.NORTH | Direction.EAST},
            {-1, -1, Direction.NORTH | Direction.WEST}
        };

        private final boolean[][] pillars;
        private final ClassicGeoSettings settings;

        private Pillars(SplittableRandom random, int oneIn, ClassicGeoSettings settings) {
            this(new boolean[SIDE][SIDE], settings);
            for (boolean[] row : pillars) {
                for (int y = 0; y < SIDE; y++) {
                    row[y] |= random.nextInt(oneIn) == 0;
                }
            }
        }

        private Pillars(boolean[][] pillars, ClassicGeoSettings settings) {
            this.pillars = pillars;
            this.settings = settings;
            for (int i = 0; i < SIDE; i++) {
                pillars[i][0] = true;
                pillars[i][SIDE - 1] = true;
                pillars[0][i] = true;
                pillars[SIDE - 1][i] = true;
            }
        }

        private TestTile tile() {
            final TestTile tile = new TestTile();
            for (int x = 0; x < SIDE; x++) {
                for (int y = 0; y < SIDE; y++) {
                    tile.cell(x, y, pillars[x][y] ? PILLAR : new Layer(0, open(x, y)));
                }
            }
            return tile;
        }

        private int anyGround(SplittableRandom random) {
            while (true) {
                final int cell = random.nextInt(SIDE * SIDE);
                if (!pillars[cell / SIDE][cell % SIDE]) {
                    return cell;
                }
            }
        }

        private int open(int x, int y) {
            if (pillars[x][y]) {
                return Direction.ALL;
            }
            return (pillars[x + 1][y] ? 0 : Direction.EAST)
                    | (pillars[x - 1][y] ? 0 : Direction.WEST)
                    | (pillars[x][y + 1] ? 0 : Direction.SOUTH)
                    | (pillars[x][y - 1] ? 0 : Direction.NORTH);
        }

        private boolean leads(int x, int y, int[] step) {
            if (step[0] == 0 || step[1] == 0) {
                return !pillars[x + step[0]][y + step[1]];
            }
            return !pillars[x + step[0]][y] && !pillars[x][y + step[1]] && !pillars[x + step[0]][y + step[1]];
        }

        private int price(int x, int y, boolean slantwise) {
            final float weight;
            if (open(x, y) != Direction.ALL) {
                weight = settings.highWeight();
            } else if (Arrays.stream(STEPS, 0, 4).anyMatch(side -> open(x + side[0], y + side[1]) != Direction.ALL)) {
                weight = settings.mediumWeight();
            } else {
                weight = slantwise ? settings.diagonalWeight() : settings.lowWeight();
            }
            return (int) (weight * 1000);
        }

        private int price(int start, List<GeoPoint> turns) {
            int x = start / SIDE;
            int y = start % SIDE;
            int price = 0;
            for (GeoPoint turn : turns) {
                while (world(x) != turn.x() || world(y) != turn.y()) {
                    final int stepX = Integer.signum(turn.x() - world(x));
                    final int stepY = Integer.signum(turn.y() - world(y));
                    x += stepX;
                    y += stepY;
                    price += price(x, y, stepX != 0 && stepY != 0);
                }
            }
            return price;
        }

        /** Dijkstra. */
        private int cheapest(int from, int to) {
            final int[] prices = new int[SIDE * SIDE];
            Arrays.fill(prices, NO_WAY);
            prices[from] = 0;
            final PriorityQueue<int[]> next = new PriorityQueue<>(Comparator.comparingInt(entry -> entry[1]));
            next.add(new int[] {from, 0});
            while (!next.isEmpty()) {
                final int[] entry = next.poll();
                final int cell = entry[0];
                if (entry[1] > prices[cell]) {
                    continue;
                }
                for (int[] step : STEPS) {
                    final int x = cell / SIDE + step[0];
                    final int y = cell % SIDE + step[1];
                    if (!leads(cell / SIDE, cell % SIDE, step)) {
                        continue;
                    }
                    final int price = prices[cell] + price(x, y, step[0] != 0 && step[1] != 0);
                    if (price < prices[x * SIDE + y]) {
                        prices[x * SIDE + y] = price;
                        next.add(new int[] {x * SIDE + y, price});
                    }
                }
            }
            return prices[to];
        }
    }
}
