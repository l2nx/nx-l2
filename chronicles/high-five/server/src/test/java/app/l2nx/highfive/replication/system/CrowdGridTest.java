/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import app.l2nx.highfive.entity.ChosenViewers;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CrowdGridTest {
    /** A player may stand anywhere in its cell, and so may the one it is compared with. */
    private static final double ERROR = 2 * Math.sqrt(2) * (1 << CrowdGrid.CELL_SHIFT);

    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private final CrowdGrid grid = new CrowdGrid();
    private int numbers;

    @ParameterizedTest
    @ValueSource(ints = {700, 3_000})
    void nearest_shouldLeaveOutNobodyNearer_whereverTheCrowdStands(int radius) {
        final Random random = new Random(radius);
        final List<Player> crowd = IntStream.range(0, 900)
                .mapToObj(i -> player(random.nextInt(-radius, radius), random.nextInt(-radius, radius)))
                .toList();
        final Player center = crowd.getFirst();

        final List<Player> actual = nearest(crowd, center, 400);

        assertThat(actual).hasSize(400).doesNotHaveDuplicates().doesNotContain(center);
        final double farthest = actual.stream()
                .mapToDouble(player -> distance(center, player))
                .max()
                .orElseThrow();
        assertThat(crowd)
                .filteredOn(player -> player != center && !actual.contains(player))
                .allSatisfy(left -> assertThat(distance(center, left)).isGreaterThan(farthest - ERROR));
    }

    /** The grid is laid out for speed, so it is held against the plain way: every cell looked up in a map. */
    @ParameterizedTest
    @CsvSource({
        "0, 0, 650, 0",
        "0, 0, 3000, 0",
        "-1000, -1000, 9000, 0",
        "113000, 145000, 2000, 0",
        // Two crowds so far apart that their cells share the places in the grid.
        "0, 0, 2000, 32768",
        "-294000, -261000, 650, 32768",
        "-294000, -261000, 3000, 65536"
    })
    void nearest_shouldChooseTheSameInTheSameOrder_asCellByCell(int x, int y, int radius, int apart) {
        final Random random = new Random(radius + x);
        final List<Player> crowd = IntStream.range(0, 1_000)
                .mapToObj(i -> player(
                        x + (i % 2) * apart + random.nextInt(-radius, radius), y + random.nextInt(-radius, radius)))
                .toList();
        fill(crowd);

        for (Player center : crowd.subList(0, 50)) {
            assertThat(nearest(center, 400)).isEqualTo(cellByCell(crowd, center, 400));
        }
    }

    private static List<Player> cellByCell(List<Player> crowd, Player center, int limit) {
        final Map<List<Integer>, List<Player>> cells = crowd.stream()
                .collect(Collectors.groupingBy(player ->
                        List.of(player.getX() >> CrowdGrid.CELL_SHIFT, player.getY() >> CrowdGrid.CELL_SHIFT)));
        return IntStream.rangeClosed(-33, 33)
                .boxed()
                .flatMap(dx -> IntStream.rangeClosed(-33, 33).mapToObj(dy -> List.of(dx, dy)))
                .sorted(Comparator.comparingInt(at -> at.get(0) * at.get(0) + at.get(1) * at.get(1)))
                .map(at -> cells.getOrDefault(
                        List.of(
                                (center.getX() >> CrowdGrid.CELL_SHIFT) + at.get(0),
                                (center.getY() >> CrowdGrid.CELL_SHIFT) + at.get(1)),
                        List.of()))
                .flatMap(cell -> IntStream.range(0, cell.size())
                        .mapToObj(i -> cell.get((center.getObjectId() + i) % cell.size())))
                .filter(player -> player != center)
                .limit(limit)
                .toList();
    }

    /** Otherwise the same 400 clients would get everything, and the rest nothing. */
    @Test
    void nearest_shouldShareTheViewersOut_whenAllStandInOneCell() {
        final List<Player> crowd = IntStream.range(0, 1_000)
                .mapToObj(id -> {
                    final Player player = player(20, 20);
                    when(player.getObjectId()).thenReturn(id);
                    return player;
                })
                .toList();
        final Map<Player, Integer> shown = new IdentityHashMap<>();

        fill(crowd);
        for (Player center : crowd) {
            final List<Player> viewers = nearest(center, 400);
            assertThat(viewers).hasSize(400);
            viewers.forEach(viewer -> shown.merge(viewer, 1, Integer::sum));
        }

        assertThat(shown).hasSize(1_000);
        assertThat(shown.values()).allSatisfy(players -> assertThat(players).isBetween(390, 410));
    }

    @Test
    void refill_shouldKnowGameMastersAndObservers_andLeaveOutAnOfflineShop() {
        final Player gameMaster = player(0, 0);
        when(gameMaster.isGM()).thenReturn(true);
        final Player observer = player(0, 0);
        WorldLoopExtension.runInPass(() -> Observers.begin(observer));
        final Player shop = player(0, 0);
        when(shop.isInOfflineMode()).thenReturn(true);
        final Player center = player(0, 0);

        final List<Player> found = nearest(List.of(gameMaster, observer, shop, center), center, 400);

        assertThat(found).containsExactlyInAnyOrder(gameMaster, observer);
        assertThat(WorldLoopExtension.callInPass(() -> List.copyOf(grid.watchers())))
                .containsExactly(gameMaster, observer);
    }

    @Test
    void nearest_shouldFindAll_whenThereAreFewerThanTheLimit() {
        final Player center = player(-1, -1);
        final List<Player> others = List.of(player(0, 0), player(-4_000, 4_000));

        assertThat(nearest(List.of(center, others.get(0), others.get(1)), center, 400))
                .containsExactlyElementsOf(others);
    }

    private List<Player> nearest(List<Player> crowd, Player center, int limit) {
        fill(crowd);
        return nearest(center, limit);
    }

    private void fill(List<Player> crowd) {
        WorldLoopExtension.runInPass(() -> grid.refill(crowd));
    }

    private List<Player> nearest(Player center, int limit) {
        return WorldLoopExtension.callInPass(() -> {
            final ChosenViewers found = new ChosenViewers();
            grid.nearest(center, limit, player -> player != center, found);
            final List<Player> players = new ArrayList<>();
            found.forEach(players::add);
            return players;
        });
    }

    private static double distance(Player from, Player to) {
        return Math.hypot(to.getX() - from.getX(), to.getY() - from.getY());
    }

    private Player player(int x, int y) {
        // A crowd asked over and over: an ordinary mock would remember every call.
        final Player player = mock(Player.class, withSettings().stubOnly());
        when(player.getX()).thenReturn(x);
        when(player.getY()).thenReturn(y);
        when(player.getObjectId()).thenReturn(numbers);
        WorldTestObjects.numberView(player, numbers++);
        return player;
    }
}
