/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.olympiad;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.*;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.config.OlympiadConfig;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.managers.*;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.*;
import app.l2nx.highfive.repository.olympiad.*;
import app.l2nx.highfive.util.StatSet;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith(WorldLoopExtension.class)
class CycleEndPriceTest {
    @Test
    void price() throws Exception {
        final IdentityRegistry registry =
                new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
        final IdManager ids = new IdManager(registry);
        final List<Runnable> writes = new ArrayList<>();
        final BackgroundQueries queries = new BackgroundQueries(writes::add, mock(TaskScheduler.class));
        final var constructor = PlayerPersistenceManager.class.getDeclaredConstructors()[0];
        constructor.setAccessible(true);
        final Object[] arguments = Arrays.stream(constructor.getParameterTypes())
                .map(type -> type == IdManager.class ? ids : type == BackgroundQueries.class ? queries : type == List.class ? List.of() : mock(type))
                .toArray();
        constructor.newInstance(arguments);
        final var ofHero = Hero.class.getDeclaredConstructors()[0];
        ofHero.setAccessible(true);
        ofHero.newInstance(Arrays.stream(ofHero.getParameterTypes())
                .map(type -> type == IdManager.class ? ids : type == BackgroundQueries.class ? queries : type == List.class ? List.of() : mock(type))
                .toArray());
        final StringBuilder report = new StringBuilder();
        final CharInfoTable names = mock(CharInfoTable.class);
        when(names.getNameById(anyInt())).thenReturn("noble");
        OlympiadConfig.OLYMPIAD_MIN_MATCHES = 5;
        OlympiadConfig.OLYMPIAD_RANK1_POINTS = 100;
        OlympiadConfig.OLYMPIAD_RANK2_POINTS = 75;
        OlympiadConfig.OLYMPIAD_RANK3_POINTS = 55;
        OlympiadConfig.OLYMPIAD_RANK4_POINTS = 40;
        OlympiadConfig.OLYMPIAD_RANK5_POINTS = 30;
        OlympiadConfig.OLYMPIAD_GP_PER_POINT = 1000;
        try (MockedStatic<CharInfoTable> bridge = mockStatic(CharInfoTable.class)) {
            bridge.when(CharInfoTable::getInstance).thenReturn(names);
            for (int count : new int[] {500, 2_000, 5_000}) {
                final Map<String, List<Double>> times = new LinkedHashMap<>();
                for (int round = 0; round < 60; round++) {
                    writes.clear();
                    final Olympiad olympiad = new Olympiad(
                            mock(OlympiadStatusRepository.class),
                            mock(OlympiadNobleRepository.class),
                            mock(OlympiadNobleSnapshotRepository.class),
                            mock(OlympiadFightRepository.class),
                            mock(CharacterVariableRepository.class),
                            queries,
                            mock(JdbcAggregateOperations.class));
                    final Random random = new Random(round);
                    for (int i = 0; i < count; i++) {
                        final StatSet stats = new StatSet();
                        stats.set(Olympiad.CLASS_ID, 88 + random.nextInt(31));
                        stats.set(Olympiad.CHAR_NAME, "noble" + i);
                        stats.set(Olympiad.POINTS, 1 + random.nextInt(200));
                        stats.set(Olympiad.COMP_DONE, random.nextInt(60));
                        stats.set(Olympiad.COMP_WON, random.nextInt(30));
                        stats.set(Olympiad.COMP_LOST, 0);
                        stats.set(Olympiad.COMP_DRAWN, 0);
                        olympiad.addNobleStats(registry.handleOf(EntityIds.next()), stats);
                    }
                    olympiad.period = 1;
                    WorldLoopExtension.runInPass(() -> {
                        double all = 0;
                        for (String step : List.of("sortHerosToBe", "updateMonthlyData", "rankNobles", "grantPasses")) {
                            final long start = System.nanoTime();
                            try {
                                final var method = Olympiad.class.getDeclaredMethod(step);
                                method.setAccessible(true);
                                method.invoke(olympiad);
                            } catch (ReflectiveOperationException e) {
                                throw new IllegalStateException(e);
                            }
                            final double millis = (System.nanoTime() - start) / 1e6;
                            all += millis;
                            times.computeIfAbsent(step, _ -> new ArrayList<>()).add(millis);
                        }
                        times.computeIfAbsent("all", _ -> new ArrayList<>()).add(all);
                    });
                }
                times.forEach((step, all) -> {
                    final List<Double> warm = all.subList(20, 60).stream().sorted().toList();
                    report.append(String.format("PRICE nobles=%d %s: first %.1f ms, median %.1f, max %.1f; ",
                            count, step, all.getFirst(), warm.get(20), warm.getLast()));
                });
                report.append("writes asked for " + writes.size() + "; ");
            }
        }
        throw new AssertionError(report.toString());
    }
}
