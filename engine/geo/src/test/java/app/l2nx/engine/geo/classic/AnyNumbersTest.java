/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.geo.classic;

import static app.l2nx.engine.geo.classic.fixture.TestTile.world;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.GeoPath;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.engine.geo.classic.fixture.InstanceObstacles;
import app.l2nx.engine.geo.classic.fixture.TestTile;
import app.l2nx.engine.geo.classic.geodata.Geodata;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Example;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.lifecycle.AfterContainer;
import net.jqwik.api.lifecycle.BeforeContainer;

/** What a client may send: any number at all, most of them far outside the world. */
class AnyNumbersTest {
    private static final Duration LIMIT = Duration.ofSeconds(5);
    private static final int WORLD_SIDE = 1 << 20;
    private static final int LONGEST_LINE = 16_384;
    // Two tiles away from the only one with cells.
    private static final int UNMAPPED = 65_536;

    private static Path directory;
    private static GeoEngine engine;

    @BeforeContainer
    static void load() throws IOException {
        directory = Files.createTempDirectory("geodata");
        new TestTile().write(directory);
        engine = new ClassicGeoEngine(
                Geodata.load(directory),
                InstanceObstacles.NONE,
                ClassicGeoSettings.builder()
                        .pathfinding(true)
                        .pathBufferSizes(List.of(100, 128))
                        .lowWeight(0.5f)
                        .mediumWeight(2)
                        .highWeight(3)
                        .diagonalWeight(0.707f)
                        .advancedDiagonalStrategy(false)
                        .maxPostfilterPasses(3)
                        .build());
    }

    @AfterContainer
    static void delete() throws IOException {
        try (var files = Files.list(directory)) {
            for (Path file : files.toList()) {
                Files.delete(file);
            }
        }
        Files.delete(directory);
    }

    @Property
    void everyQuestion_shouldBeAnsweredSoon(
            @ForAll("coordinates") int x,
            @ForAll("coordinates") int y,
            @ForAll("coordinates") int z,
            @ForAll("coordinates") int targetX,
            @ForAll("coordinates") int targetY,
            @ForAll("coordinates") int targetZ) {
        assertTimeoutPreemptively(LIMIT, () -> {
            engine.covers(x, y);
            engine.height(x, y, z);
            engine.standable(x, y, z);
            engine.canSee(x, y, z, targetX, targetY, targetZ, 0);
            engine.canMove(x, y, z, targetX, targetY, targetZ, 0);
            engine.reachable(x, y, z, targetX, targetY, targetZ, 0);
            engine.pathSearch().findPath(x, y, z, targetX, targetY, targetZ);
        });
    }

    @Property
    void aPlaceOutsideTheWorld_shouldBeOutOfReach(
            @ForAll("coordinates") int x, @ForAll("coordinates") int y, @ForAll("outside") int outside) {
        assertThat(List.of(
                        engine.standable(x, y, outside),
                        engine.canSee(8, 8, 0, x, y, outside, 0),
                        engine.canSee(x, y, outside, 8, 8, 0, 0),
                        engine.canMove(8, 8, 0, outside, y, 0, 0),
                        engine.canMove(8, 8, 0, x, outside, 0, 0)))
                .containsOnly(false);
        assertThat(engine.reachable(8, 8, 0, x, y, outside, 0)).isEqualTo(new GeoPoint(8, 8, 0));
        assertThat(engine.pathSearch().findPath(8, 8, 0, x, y, outside)).isEqualTo(GeoPath.NONE);
    }

    @Example
    void aLine_shouldBeRefused_onlyWhenItIsLongerThanTheLongest() {
        assertThat(engine.canSee(8, 8, 0, 8 + LONGEST_LINE, 8, 0, 0)).isTrue();
        assertThat(engine.canMove(8, 8, 0, 8, 8 + LONGEST_LINE, 0, 0)).isTrue();

        assertThat(engine.canSee(8, 8, 0, 9 + LONGEST_LINE, 8, 0, 0)).isFalse();
        assertThat(engine.canMove(8, 8, 0, 8, 9 + LONGEST_LINE, 0, 0)).isFalse();
    }

    @Example
    void aSteepLine_shouldBeOpen_whereThereIsNoGeodata() {
        assertThat(engine.canSee(
                        UNMAPPED, UNMAPPED, Short.MIN_VALUE, UNMAPPED + world(3), UNMAPPED, Short.MAX_VALUE, 0))
                .isTrue();
    }

    @Provide
    Arbitrary<Integer> coordinates() {
        return Arbitraries.oneOf(
                Arbitraries.integers(),
                Arbitraries.integers().between(-WORLD_SIDE, WORLD_SIDE),
                Arbitraries.integers().between(-40_000, 80_000));
    }

    @Provide
    Arbitrary<Integer> outside() {
        return Arbitraries.oneOf(
                Arbitraries.integers().lessOrEqual(-WORLD_SIDE),
                Arbitraries.integers().greaterOrEqual(WORLD_SIDE));
    }
}
