/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.item;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.repository.pet.PetRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import javax.sql.DataSource;
import net.ttddyy.dsproxy.ExecutionInfo;
import net.ttddyy.dsproxy.QueryInfo;
import net.ttddyy.dsproxy.listener.QueryExecutionListener;
import net.ttddyy.dsproxy.support.ProxyDataSourceBuilder;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Throwaway: what one save of items sends to the database. */
class ItemStatementsMeasureTest extends RepositoryTest {
    private final Map<String, int[]> sent = new TreeMap<>();
    private final DataSource counted = ProxyDataSourceBuilder.create(DATA_SOURCE)
            .listener(new QueryExecutionListener() {
                @Override
                public void beforeQuery(ExecutionInfo info, List<QueryInfo> queries) {}

                @Override
                public void afterQuery(ExecutionInfo info, List<QueryInfo> queries) {
                    final String sql = queries.getFirst().getQuery().replaceAll("\\s+", " ");
                    final String[] words = sql.split(" ");
                    final String key = words[0] + " " + (words[0].equals("UPDATE") ? words[1] : words[2]);
                    final int[] counts = sent.computeIfAbsent(key.replace("\"", ""), _ -> new int[2]);
                    counts[0]++;
                    counts[1] += Math.max(1, info.getBatchSize());
                }
            })
            .build();
    private final SpringDataJdbc data = SpringDataJdbc.over(counted);
    private final ItemRepository items = new ItemRepository(JdbcClient.create(counted), new org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate(counted),
            registry,
            data.template(),
            new PetRepository(JdbcClient.create(counted), registry));

    @Test
    void statements() {
        final UUID owner = insertCharacter();
        final List<ItemEntity> stored = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            insertItem(owner, 1_000 + i, 5);
        }
        stored.addAll(items.findOwned(owner, Set.of(ItemLocation.INVENTORY)));
        final TransactionTemplate transaction = new TransactionTemplate(new DataSourceTransactionManager(counted));
        final app.l2nx.highfive.repository.pet.model.PetEntity pet = app.l2nx.highfive.repository.pet.model.PetEntity.builder()
                .name("Rex").level(5).currentHp(100).currentMp(50).exp(1_000).sp(10).fed(70)
                .skillSaves(List.of()).build();
        stored.set(0, items.save(stored.getFirst().toBuilder().pet(pet).build()));
        for (int size : new int[] {-1, -6, 1, 1, 5, 100, 100}) {
            final List<ItemEntity> now = stored.subList(size < 0 ? 0 : 0, Math.abs(size)).stream()
                    .map(item -> (size < 0) && (item.pet() != null) ? item.toBuilder().pet(item.pet().toBuilder().exp(item.pet().exp() + 1).build()).build() : item.toBuilder().count(item.count() + 1).build())
                    .toList();
            final List<ItemEntity> before = List.copyOf(stored.subList(0, Math.abs(size)));
            sent.clear();
            final long start = System.nanoTime();
            final List<ItemEntity> written = transaction.execute(_ -> items.update(now, before));
            final long micros = (System.nanoTime() - start) / 1_000;
            for (int i = 0; i < Math.abs(size); i++) {
                stored.set(i, written.get(i));
            }
            final StringBuilder line = new StringBuilder();
            sent.forEach((sql, counts) -> line.append(sql)
                    .append(" x")
                    .append(counts[0])
                    .append("/")
                    .append(counts[1])
                    .append("; "));
            System.out.println("STATEMENTS items=" + size + " round trips="
                    + sent.values().stream().mapToInt(c -> c[0]).sum() + " us=" + micros + " | " + line);
        }
    }
}
