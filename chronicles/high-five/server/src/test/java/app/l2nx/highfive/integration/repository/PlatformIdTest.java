/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.repository.pet.PetRepository;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

// A start of the ground in another test deletes the rows of dropped items.
@ResourceLock("ground_items")
class PlatformIdTest extends RepositoryTest {
    private static final int ADENA = 57;

    private final ItemRepository items = new ItemRepository(
            JDBC,
            new NamedParameterJdbcTemplate(JDBC_TEMPLATE),
            registry,
            SpringDataJdbc.over(DATA_SOURCE).template(),
            new PetRepository(JDBC, registry));

    @Test
    void insert_shouldNumberEveryKindFromOneSpace() {
        final UUID character = insertCharacter();

        final List<Long> actual = List.of(
                platformId("characters", character),
                platformId("clans", insertClan()),
                platformId("items", insertItem(character, ADENA, 1)),
                platformId("mails", insertMail(character)));

        assertThat(actual).doesNotHaveDuplicates().allMatch(id -> id > 0);
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(
            value = ItemLocation.class,
            names = {"WAREHOUSE", "VOID"})
    void save_shouldKeepThePlatformId_whenTheItemGoesThereAndBack(ItemLocation location) {
        final UUID item = insertItem(insertCharacter(), ADENA, 10);
        final long before = platformId("items", item);
        final UUID receiver = insertCharacter();

        final ItemEntity away = items.save(stored(item).toBuilder()
                .ownerId(location == ItemLocation.VOID ? null : receiver)
                .location(location)
                .locationSlot(null)
                .build());
        items.save(away.toBuilder()
                .ownerId(receiver)
                .location(ItemLocation.INVENTORY)
                .locationSlot(0)
                .build());

        assertThat(items.findOwned(receiver, Set.of(ItemLocation.INVENTORY)))
                .extracting(ItemEntity::id)
                .containsExactly(item);
        assertThat(platformId("items", item)).isEqualTo(before);
    }

    private ItemEntity stored(UUID item) {
        return items.findHeld(Set.of(EntityIds.next()), Set.of(item)).getFirst();
    }

    private static long platformId(String table, UUID id) {
        return JDBC.sql("SELECT platform_id FROM " + table + " WHERE id = ?")
                .param(id)
                .query(Long.class)
                .single();
    }

    private static UUID insertMail(UUID receiver) {
        final UUID id = EntityIds.next();
        JDBC.sql("""
            INSERT INTO mails (id, type, receiver_id, receiver_name, subject, attachments, sent_at, expires_at)
            VALUES (?, 'SYSTEM', ?, 'receiver', 'subject', 'NONE', ?, ?)\
            """)
                .param(id)
                .param(receiver)
                .param(JdbcTimes.utc(NOW))
                .param(JdbcTimes.utc(NOW))
                .update();
        return id;
    }
}
