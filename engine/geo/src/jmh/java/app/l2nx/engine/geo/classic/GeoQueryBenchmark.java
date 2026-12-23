/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.geo.classic;

import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.engine.geo.Obstacles;
import app.l2nx.engine.geo.PathSearch;
import app.l2nx.engine.geo.classic.geodata.Geodata;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OperationsPerInvocation;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;
import org.openjdk.jmh.infra.Blackhole;

/**
 * The queries of the world loop over real tiles, spread over the whole world so that most of them miss the caches of the
 * CPU, as those of 10,000 players do. The tiles are not in the repository: {@code GEODATA_DIR} names their directory.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 5, time = 2)
@Measurement(iterations = 10, time = 2)
@Fork(
        value = 2,
        jvmArgsAppend = {"-Xms4g", "-Xmx4g"})
@State(Scope.Benchmark)
public class GeoQueryBenchmark {
    private static final int QUERIES = 8_192;
    private static final int LEGS = 20;
    private static final int LEG = 24;
    private static final int TILE_SIDE = 32_768;
    private static final int WORLD_MIN_X = -655_360;
    private static final int WORLD_MIN_Y = -589_824;
    // A monster looks for players and walks to them within this distance.
    private static final int REACH = 1_000;

    private final int[][] queries = new int[QUERIES][];
    private GeoEngine engine;
    private PathSearch search;

    @Setup
    public void setUp() {
        final String directory = System.getenv("GEODATA_DIR");
        if (directory == null) {
            throw new IllegalStateException("GEODATA_DIR must name a directory of .l2j files");
        }

        final Geodata geodata = Geodata.load(Path.of(directory));
        engine = new ClassicGeoEngine(
                geodata,
                NoObstacles.INSTANCE,
                ClassicGeoSettings.builder()
                        .pathfinding(true)
                        .pathBufferSizes(List.of(100, 128, 192, 256, 320, 384, 500))
                        .lowWeight(0.5f)
                        .mediumWeight(2)
                        .highWeight(3)
                        .diagonalWeight(0.707f)
                        .advancedDiagonalStrategy(true)
                        .maxPostfilterPasses(3)
                        .build());
        search = engine.pathSearch();

        final List<int[]> tiles = new ArrayList<>();
        for (int x = 0; x < 32; x++) {
            for (int y = 0; y < 32; y++) {
                if (geodata.hasTile(x, y)) {
                    tiles.add(new int[] {x, y});
                }
            }
        }

        final SplittableRandom random = new SplittableRandom(20_261_222L);
        for (int i = 0; i < QUERIES; i++) {
            final int[] tile = tiles.get(random.nextInt(tiles.size()));
            final int x = WORLD_MIN_X + (tile[0] * TILE_SIDE) + random.nextInt(TILE_SIDE);
            final int y = WORLD_MIN_Y + (tile[1] * TILE_SIDE) + random.nextInt(TILE_SIDE);
            final int z = engine.height(x, y, random.nextInt(-4_000, 4_000));
            final int targetX = x + random.nextInt(-REACH, REACH);
            final int targetY = y + random.nextInt(-REACH, REACH);
            queries[i] = new int[] {x, y, z, targetX, targetY, engine.height(targetX, targetY, z)};
        }
    }

    @Benchmark
    @OperationsPerInvocation(QUERIES)
    public void height(Blackhole blackhole) {
        for (int[] q : queries) {
            blackhole.consume(engine.height(q[0], q[1], q[2]));
        }
    }

    @Benchmark
    @OperationsPerInvocation(QUERIES)
    public void canSee(Blackhole blackhole) {
        for (int[] q : queries) {
            blackhole.consume(engine.canSee(q[0], q[1], q[2], q[3], q[4], q[5], 0));
        }
    }

    @Benchmark
    @OperationsPerInvocation(QUERIES)
    public void reachable(Blackhole blackhole) {
        for (int[] q : queries) {
            blackhole.consume(engine.reachable(q[0], q[1], q[2], q[3], q[4], q[5], 0));
        }
    }

    /** Two seconds of a walk, asked about as one straight line. */
    @Benchmark
    @OperationsPerInvocation(QUERIES)
    public void walkInOneLine(Blackhole blackhole) {
        for (int[] q : queries) {
            blackhole.consume(engine.reachable(q[0], q[1], q[2], q[0] + (LEG * LEGS), q[1], q[2], 0));
        }
    }

    /** The same walk in the steps of a client that holds a key down, each from where the one before has led. */
    @Benchmark
    @OperationsPerInvocation(QUERIES)
    public void walkInTwentyLegs(Blackhole blackhole) {
        for (int[] q : queries) {
            GeoPoint at = new GeoPoint(q[0], q[1], q[2]);
            for (int leg = 1; leg <= LEGS; leg++) {
                at = engine.reachable(at.x(), at.y(), at.z(), q[0] + (LEG * leg), q[1], at.z(), 0);
            }
            blackhole.consume(at);
        }
    }

    @Benchmark
    @OperationsPerInvocation(QUERIES / 32)
    public void findPath(Blackhole blackhole) {
        for (int i = 0; i < QUERIES; i += 32) {
            final int[] q = queries[i];
            blackhole.consume(engine.straighten(
                    search.findPath(q[0], q[1], q[2], q[3], q[4], q[5]), new GeoPoint(q[0], q[1], q[2]), 0, false));
        }
    }

    private enum NoObstacles implements Obstacles {
        INSTANCE;

        @Override
        public boolean blockSight(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId) {
            return false;
        }

        @Override
        public boolean blockMovement(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId) {
            return false;
        }
    }
}
