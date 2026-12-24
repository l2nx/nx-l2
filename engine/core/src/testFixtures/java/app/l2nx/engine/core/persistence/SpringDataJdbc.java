/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence;

import java.util.concurrent.atomic.AtomicReference;
import javax.sql.DataSource;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.data.jdbc.core.convert.DataAccessStrategy;
import org.springframework.data.jdbc.core.convert.JdbcConverter;
import org.springframework.data.jdbc.core.convert.JdbcCustomConversions;
import org.springframework.data.jdbc.core.convert.QueryMappingConfiguration;
import org.springframework.data.jdbc.core.convert.RelationResolver;
import org.springframework.data.jdbc.core.dialect.JdbcDialect;
import org.springframework.data.jdbc.core.dialect.JdbcPostgresDialect;
import org.springframework.data.jdbc.core.mapping.JdbcMappingContext;
import org.springframework.data.jdbc.repository.config.JdbcConfiguration;
import org.springframework.data.jdbc.repository.support.JdbcRepositoryFactory;
import org.springframework.data.relational.RelationalManagedTypes;
import org.springframework.data.relational.core.mapping.DefaultNamingStrategy;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/** Spring Data JDBC over one data source, wired as Spring Boot wires it, for tests without an application context. */
public final class SpringDataJdbc {
    private final JdbcAggregateTemplate template;

    private SpringDataJdbc(JdbcAggregateTemplate template) {
        this.template = template;
    }

    public static SpringDataJdbc over(DataSource dataSource) {
        final NamedParameterJdbcTemplate operations = new NamedParameterJdbcTemplate(dataSource);
        final JdbcDialect dialect = JdbcPostgresDialect.INSTANCE;
        final JdbcCustomConversions conversions =
                JdbcConfiguration.createCustomConversions(dialect, InstantConverters.all());
        final JdbcMappingContext context = JdbcConfiguration.createMappingContext(
                RelationalManagedTypes.empty(), conversions, DefaultNamingStrategy.INSTANCE);
        // The converter resolves references through the strategy it is needed to build.
        final AtomicReference<DataAccessStrategy> strategy = new AtomicReference<>();
        final RelationResolver relations = (identifier, path) -> strategy.get().findAllByPath(identifier, path);
        final JdbcConverter converter =
                JdbcConfiguration.createConverter(context, operations, relations, conversions, dialect);
        strategy.set(JdbcConfiguration.createDataAccessStrategy(
                operations, converter, QueryMappingConfiguration.EMPTY, dialect));
        return new SpringDataJdbc(new JdbcAggregateTemplate(converter, strategy.get()));
    }

    public JdbcAggregateTemplate template() {
        return template;
    }

    /** A factory for each: one of them notes its queries in a plain list, and test classes ask for theirs side by side. */
    public <T> T repository(Class<T> type) {
        return new JdbcRepositoryFactory(template).getRepository(type);
    }
}
