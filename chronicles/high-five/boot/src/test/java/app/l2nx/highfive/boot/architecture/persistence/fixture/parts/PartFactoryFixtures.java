/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.persistence.fixture.parts;

import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;

public final class PartFactoryFixtures {
    private PartFactoryFixtures() {}

    public static final class ReadsThroughTheRepository {
        private final RowRepository rows = new RowRepository();

        AggregatePart<Integer, String> part(PartWriter<String> writer) {
            return new AggregatePart<>("rows", Map.of(), Map::of, writer, held -> rows.findAll());
        }
    }

    public static final class WritesThroughTheRepository {
        private final RowRepository rows = new RowRepository();

        AggregatePart<Integer, String> part(PartWriter<String> writer) {
            return new AggregatePart<>(
                    "rows",
                    Map.of(),
                    () -> {
                        rows.saveAll(List.of());
                        return Map.of();
                    },
                    writer,
                    held -> rows.findAll());
        }
    }

    public static final class HoldsJdbcClient {
        private JdbcClient jdbc;

        AggregatePart<Integer, String> part(PartWriter<String> writer) {
            return new AggregatePart<>("rows", Map.of(), Map::of, writer, held -> Map.of());
        }
    }

    public static final class NotAPartFactory {
        private final RowRepository rows = new RowRepository();
        private JdbcClient jdbc;

        void save() {
            rows.saveAll(List.of());
        }
    }

    public static final class RowRepository {
        Map<Integer, String> findAll() {
            return Map.of();
        }

        void saveAll(List<String> rows) {}
    }
}
