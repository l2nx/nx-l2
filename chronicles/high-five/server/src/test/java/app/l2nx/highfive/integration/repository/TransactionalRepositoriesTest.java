/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.model.ClanPlace;
import app.l2nx.highfive.repository.clan.model.ClanRow;
import app.l2nx.highfive.repository.item.ItemElementalRepository;
import app.l2nx.highfive.repository.item.model.ItemElemental;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import net.ttddyy.dsproxy.support.ProxyDataSourceBuilder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/** The repositories as Spring makes them: without its proxy a lost {@code @Transactional} goes unnoticed. */
class TransactionalRepositoriesTest extends RepositoryTest {
    private static final String CHARACTER = "SELECT to_jsonb(c)::text FROM characters c WHERE id = ?";
    private static final ItemElemental FIRE = new ItemElemental((byte) 0, 150);
    private static final ItemElemental WATER = new ItemElemental((byte) 1, 60);

    private final AtomicInteger statements = new AtomicInteger();
    private final AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
    private CharacterRepository characters;
    private ItemElementalRepository elementals;

    @EnableTransactionManagement
    static class Transactions {}

    @BeforeEach
    void start() {
        final DataSource failing = ProxyDataSourceBuilder.create(DATA_SOURCE)
                .beforeQuery((_, _) -> {
                    if (statements.incrementAndGet() == 2) {
                        throw new IllegalStateException("the second statement fails");
                    }
                })
                .build();
        context.register(Transactions.class, CharacterRepository.class, ItemElementalRepository.class);
        context.registerBean(PlatformTransactionManager.class, () -> new DataSourceTransactionManager(failing));
        context.registerBean(JdbcClient.class, () -> JdbcClient.create(failing));
        context.registerBean(JdbcTemplate.class, () -> new JdbcTemplate(failing));
        context.registerBean(
                JdbcAggregateOperations.class,
                () -> SpringDataJdbc.over(failing).template());
        context.registerBean(IdentityRegistry.class, () -> registry);
        context.refresh();
        characters = context.getBean(CharacterRepository.class);
        elementals = context.getBean(ItemElementalRepository.class);
        statements.set(0);
    }

    @AfterEach
    void stop() {
        context.close();
    }

    @Test
    void removeFromClan_shouldKeepTheMember_whenItFailsHalfway() {
        final UUID member = insertMember(insertClan());

        assertChangesNothing(() -> characters.removeFromClan(registry.handleOf(member), null, null), CHARACTER, member);
    }

    @Test
    void expelFromClan_shouldKeepTheMember_whenItFailsHalfway() {
        final UUID clan = insertClan();
        final UUID member = insertMember(clan);

        assertChangesNothing(() -> characters.expelFromClan(member, clan, null, NOW), CHARACTER, member);
    }

    @Test
    void foundClan_shouldLeaveNoClan_whenItFailsHalfway() {
        final UUID clan = EntityIds.next();
        final ClanRow row = ClanRow.builder()
                .id(clan)
                .name("k" + clan.toString().replace("-", "").substring(16))
                .leaderCharacterId(insertCharacter())
                .build();

        assertChangesNothing(
                () -> characters.foundClan(row), "SELECT to_jsonb(c)::text FROM clans c WHERE id = ?", clan);
    }

    @Test
    void updateClanPlaces_shouldMoveNobody_whenItFailsHalfway() {
        final UUID clan = insertClan();
        final UUID first = insertMember(clan);
        final ClanPlace place = ClanPlace.builder()
                .characterId(first)
                .clanId(clan)
                .pledgeType(-1)
                .build();
        final ClanPlace next = place.toBuilder().characterId(insertMember(clan)).build();

        assertChangesNothing(() -> characters.updateClanPlaces(List.of(place, next)), CHARACTER, first);
    }

    @Test
    void replaceAll_shouldKeepTheElementals_whenItFailsHalfway() {
        final UUID item = insertItem(insertCharacter(), 1, 1);
        JDBC.sql("INSERT INTO item_elementals (item_id, element, element_value) VALUES (?, ?, ?)")
                .params(item, FIRE.element(), FIRE.value())
                .update();

        assertChangesNothing(
                () -> elementals.replaceAll(item, List.of(WATER)),
                "SELECT to_jsonb(e)::text FROM item_elementals e WHERE item_id = ?",
                item);
    }

    private void assertChangesNothing(Runnable change, String query, UUID id) {
        final List<String> before = rows(query, id);

        assertThatThrownBy(change::run).hasStackTraceContaining("the second statement fails");

        assertThat(rows(query, id)).isEqualTo(before);
    }

    private static List<String> rows(String query, UUID id) {
        return JDBC.sql(query).param(id).query(String.class).list();
    }

    private static UUID insertMember(UUID clan) {
        final UUID member = insertCharacter();
        JDBC.sql("UPDATE characters SET clan_id = ? WHERE id = ?")
                .params(clan, member)
                .update();
        return member;
    }
}
