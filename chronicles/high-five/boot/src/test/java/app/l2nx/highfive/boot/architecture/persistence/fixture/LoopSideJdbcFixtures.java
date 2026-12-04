/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.architecture.persistence.fixture;

import java.util.List;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;

public final class LoopSideJdbcFixtures {
    private LoopSideJdbcFixtures() {}

    public interface LoopSide {}

    public static final class Clean implements LoopSide {
        private final List<String> names = List.of();

        int size() {
            return names.size();
        }
    }

    public static final class UsesJdbcClient implements LoopSide {
        private JdbcClient jdbc;
    }

    public static final class UsesJdbcTemplate implements LoopSide {
        int count(JdbcTemplate jdbc) {
            return jdbc.queryForObject("SELECT 1", Integer.class);
        }
    }

    public static final class UsesDataSource implements LoopSide {
        private DataSource dataSource;
    }

    public static final class UsesRepository implements LoopSide {
        private final ItemRepository items = new ItemRepository();

        int count() {
            return items.count();
        }
    }

    public static final class HoldsJdbcInANestedClass implements LoopSide {
        public static final class Rows {
            private JdbcClient jdbc;
        }
    }

    public static final class NotLoopSide {
        private JdbcClient jdbc;
    }

    public static final class ItemRepository {
        int count() {
            return 0;
        }
    }
}
