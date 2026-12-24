/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.repository.item;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.repository.item.model.GroundPlace;
import app.l2nx.highfive.repository.item.model.ItemAugmentation;
import app.l2nx.highfive.repository.item.model.ItemColumns;
import app.l2nx.highfive.repository.item.model.ItemElemental;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.repository.item.model.LotteryTicket;
import app.l2nx.highfive.repository.pet.PetRepository;
import app.l2nx.highfive.repository.pet.model.PetEntity;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.util.Streamable;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Items are saved as aggregates under their version; the set-based SQL below bumps the version of every row it
 * changes. Rows attached to a mail belong to the mail module: no bulk delete here touches one.
 */
@Repository
@RequiredArgsConstructor
public class ItemRepository implements PartWriter<ItemEntity> {
    // An item in the bag of a pet has no slot, and those come before the equipped ones.
    private static final String SELECT_ITEMS = """
        SELECT id, owner_id, mail_id, item_template_id, count, location, location_slot, enchant_level,
               custom_type1, custom_type2, mana_left, expires_at, transmog_id, version
        FROM items
        WHERE %s
        ORDER BY location_slot NULLS FIRST\
        """;
    private static final String BY_OWNERS = "owner_id IN (:owners)";
    private static final String BY_OWNERS_OR_HELD = "owner_id IN (:owners) OR id IN (:held)";
    private static final String BY_OWNER_AND_LOCATIONS = "owner_id = :owner AND location IN (:locations)";
    private static final String BY_IDS = "id IN (:ids)";
    private static final String SELECT_AUGMENTATIONS =
            "SELECT item_id, augmentation_id FROM item_augmentations WHERE item_id IN (:items)";
    private static final String SELECT_ELEMENTALS =
            "SELECT item_id, element, element_value FROM item_elementals WHERE item_id IN (:items)";
    private static final String SELECT_VERSION = "SELECT version FROM items WHERE id = ?";
    private static final String SELECT_OWNER_BY_TEMPLATE =
            "SELECT owner_id FROM items WHERE item_template_id = ? AND owner_id IS NOT NULL LIMIT 1";
    private static final String SELECT_LOTTERY_TICKETS = """
        SELECT enchant_level, custom_type2
        FROM items
        WHERE item_template_id = ? AND custom_type1 = ?\
        """;
    // A row stored meanwhile is left as it is: a value transaction may insert an unsaved item before its own save.
    private static final String INSERT_ITEM = """
        INSERT INTO items (
            id, owner_id, mail_id, item_template_id, count, location, location_slot, enchant_level,
            custom_type1, custom_type2, mana_left, expires_at, transmog_id)
        VALUES (:id, :ownerId, :mailId, :itemTemplateId, :count, :location, :locationSlot, :enchantLevel,
                :customType1, :customType2, :manaLeft, :expiresAt, :transmogId)
        ON CONFLICT (id) DO NOTHING\
        """;
    private static final String UPDATE_ITEM = """
        UPDATE items SET
            owner_id = :ownerId, mail_id = :mailId, item_template_id = :itemTemplateId, count = :count, location = :location,
            location_slot = :locationSlot, enchant_level = :enchantLevel, custom_type1 = :customType1, custom_type2 = :customType2,
            mana_left = :manaLeft, expires_at = :expiresAt, transmog_id = :transmogId, version = version + 1
        WHERE id = :id AND version = :version\
        """;
    // Equipped items only: other locations have no slot to keep.
    private static final String UNEQUIP_ALL =
            "UPDATE items SET location = 'INVENTORY', version = version + 1 WHERE owner_id = ? AND location ="
                    + " 'PAPERDOLL'";
    private static final String DELETE_VOID_WITHOUT_PLACE = """
        DELETE FROM items i
        WHERE i.location = 'VOID' AND NOT EXISTS (SELECT 1 FROM ground_items g WHERE g.item_id = i.id)\
        """;
    private static final String DELETE_LEFT_BY_MONSTERS = """
        DELETE FROM items i USING ground_items g WHERE g.item_id = i.id AND g.dropped_by IS NULL\
        """;
    private static final String DELETE_LAID_DOWN_BEFORE = """
        DELETE FROM items i USING ground_items g
        WHERE g.item_id = i.id AND g.dropped_by IS NOT NULL AND g.dropped_at < :before
          AND NOT i.item_template_id = ANY(:spared)\
        """;
    private static final String SELECT_ON_GROUND =
            "SELECT item_id FROM ground_items WHERE item_id > :last ORDER BY item_id LIMIT :count";
    private static final String SELECT_PLACES =
            "SELECT item_id, x, y, z, dropped_at, dropped_by FROM ground_items WHERE item_id IN (:items)";
    // PostgreSQL takes at most 65,535 parameters in a statement.
    private static final int IDS_PER_QUERY = 10_000;
    private static final String DELETE_BY_OWNER = "DELETE FROM items WHERE owner_id = ? RETURNING id";
    private static final String DELETE_BY_OWNER_AND_TEMPLATE =
            "DELETE FROM items WHERE owner_id = ? AND item_template_id = ?";
    private static final String SELECT_OWNERS_OF_TEMPLATES = """
        SELECT DISTINCT owner_id FROM items WHERE item_template_id IN (:templateIds) AND owner_id IN (:owners)\
        """;
    // Items in a mail move value and are purged through the mail ledger, never here.
    private static final String DELETE_BY_TEMPLATES_EXCEPT_STAFF = """
        DELETE FROM items i
        WHERE i.item_template_id IN (:templateIds)
          AND i.mail_id IS NULL
          AND NOT EXISTS (SELECT 1 FROM characters c WHERE c.id = i.owner_id AND c.access_level > 0)\
        """;
    private static final String AND_NOT_OWNED_BY = " AND (i.owner_id IS NULL OR i.owner_id NOT IN (:owners))";
    private static final String AND_OWNED_BY = " AND i.owner_id = :owner";

    private final JdbcClient jdbcClient;
    private final NamedParameterJdbcOperations batches;
    private final IdentityRegistry registry;
    private final JdbcAggregateOperations template;
    private final PetRepository pets;

    /**
     * Inserts an item of version {@code 0}, updates a stored one under its version.
     *
     * @throws OptimisticLockingFailureException when another write moved the row since the item was read
     */
    public ItemEntity save(ItemEntity item) {
        return template.save(item);
    }

    /**
     * Deletes the item with its children and, for a pet control item, the pet.
     *
     * @throws OptimisticLockingFailureException when another write moved the row since the item was read
     */
    public void delete(ItemEntity item) {
        template.delete(item);
    }

    @Override
    public List<ItemEntity> insert(List<ItemEntity> items) {
        return Streamable.of(template.saveAll(items)).toList();
    }

    @Override
    public List<ItemEntity> update(List<ItemEntity> items) {
        return Streamable.of(template.saveAll(items)).toList();
    }

    /**
     * Most changes are of a count or a place: those rows go in one batch. The template would clear every table beside
     * {@code items}, so it writes only an item whose rows there have changed.
     *
     * @throws OptimisticLockingFailureException when another write moved a row since the item was read
     */
    @Override
    public List<ItemEntity> update(List<ItemEntity> items, List<ItemEntity> replaced) {
        final List<ItemEntity> alone = new ArrayList<>();
        final List<ItemEntity> whole = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            (items.get(i).hasTheChildrenOf(replaced.get(i)) ? alone : whole).add(items.get(i));
        }
        updateAlone(alone);
        // Together: the tables beside are cleared once for all of them.
        final Map<UUID, ItemEntity> written = new HashMap<>();
        update(whole).forEach(item -> written.put(item.id(), item));
        alone.forEach(item -> written.put(
                item.id(), item.toBuilder().version(item.version() + 1).build()));
        return items.stream().map(item -> written.get(item.id())).toList();
    }

    private void updateAlone(List<ItemEntity> items) {
        final int[] updated = batches.batchUpdate(
                UPDATE_ITEM, items.stream().map(ItemRepository::columns).toArray(SqlParameterSource[]::new));
        for (int i = 0; i < updated.length; i++) {
            if (updated[i] == 0) {
                throw new OptimisticLockingFailureException("items has no row %s of version %d to update"
                        .formatted(items.get(i).id(), items.get(i).version()));
            }
        }
    }

    // With their types: a null without one would have the driver prepare the statement anew from row to row.
    private static SqlParameterSource columns(ItemEntity item) {
        return new MapSqlParameterSource()
                .addValue("id", item.id())
                .addValue("version", item.version())
                .addValue("ownerId", item.ownerId(), Types.OTHER)
                .addValue("mailId", item.mailId(), Types.OTHER)
                .addValue("itemTemplateId", item.itemTemplateId())
                .addValue("count", item.count())
                .addValue("location", item.location().name())
                .addValue("locationSlot", item.locationSlot(), Types.INTEGER)
                .addValue("enchantLevel", item.enchantLevel())
                .addValue("customType1", item.customType1())
                .addValue("customType2", item.customType2())
                .addValue("manaLeft", item.manaLeft(), Types.INTEGER)
                .addValue("expiresAt", JdbcTimes.utc(item.expiresAt()), Types.TIMESTAMP_WITH_TIMEZONE)
                .addValue("transmogId", item.transmogId(), Types.INTEGER);
    }

    @Override
    public void delete(Collection<ItemEntity> items) {
        items.forEach(template::delete);
    }

    /** The rows these characters own, plus those of {@code held} that belong to another owner or none. */
    public List<ItemEntity> findHeld(Set<UUID> ownerIds, Set<UUID> held) {
        return held.isEmpty()
                ? find(BY_OWNERS, Map.of("owners", ownerIds))
                : find(BY_OWNERS_OR_HELD, Map.of("owners", ownerIds, "held", held));
    }

    public Optional<ItemEntity> find(UUID itemId) {
        return find(BY_IDS, Map.of("ids", List.of(itemId))).stream().findFirst();
    }

    public Optional<Long> findVersion(UUID itemId) {
        return jdbcClient.sql(SELECT_VERSION).param(itemId).query(Long.class).optional();
    }

    /** The items the owner keeps in those locations, unslotted first, then by slot. */
    public List<ItemEntity> findOwned(UUID ownerId, Collection<ItemLocation> locations) {
        return find(BY_OWNER_AND_LOCATIONS, byOwnerAndLocations(ownerId, locations));
    }

    public Optional<Integer> findAnyOwner(int itemId) {
        return jdbcClient
                .sql(SELECT_OWNER_BY_TEMPLATE)
                .param(itemId)
                .query((rs, rowNum) -> registry.handleOf(rs.getObject("owner_id", UUID.class)))
                .optional();
    }

    public List<LotteryTicket> findLotteryTickets(int ticketItemId, int lotteryId) {
        return jdbcClient
                .sql(SELECT_LOTTERY_TICKETS)
                .param(ticketItemId)
                .param(lotteryId)
                .query((rs, rowNum) -> LotteryTicket.builder()
                        .enchantLevel(rs.getInt("enchant_level"))
                        .customType2(rs.getInt("custom_type2"))
                        .build())
                .list();
    }

    /** @return {@code false} when the row is stored already, which is left as it is */
    public boolean insert(ItemColumns columns) {
        return jdbcClient
                        .sql(INSERT_ITEM)
                        .param("id", columns.id())
                        .param("ownerId", columns.ownerId())
                        .param("mailId", columns.mailId())
                        .param("itemTemplateId", columns.itemTemplateId())
                        .param("count", columns.count())
                        .param("location", columns.location().name())
                        .param("locationSlot", columns.locationSlot())
                        .param("enchantLevel", columns.enchantLevel())
                        .param("customType1", columns.customType1())
                        .param("customType2", columns.customType2())
                        .param("manaLeft", columns.manaLeft())
                        .param("expiresAt", JdbcTimes.utc(columns.expiresAt()))
                        .param("transmogId", columns.transmogId())
                        .update()
                == 1;
    }

    public void unequipAll(int characterId) {
        registry.findId(characterId)
                .ifPresent(id -> jdbcClient.sql(UNEQUIP_ALL).param(id).update());
    }

    /**
     * @return the handles of the deleted items that are in use, for the caller to release once the deletion commits
     */
    public List<Integer> deleteByOwner(int ownerId) {
        return deletedHandles(ownerId, DELETE_BY_OWNER);
    }

    public int deleteByOwner(UUID ownerId, int itemId) {
        return jdbcClient
                .sql(DELETE_BY_OWNER_AND_TEMPLATE)
                .param(ownerId)
                .param(itemId)
                .update();
    }

    public Set<UUID> findOwnersOfTemplates(Collection<Integer> itemIds, Collection<UUID> owners) {
        if (itemIds.isEmpty() || owners.isEmpty()) {
            return Set.of();
        }
        return Set.copyOf(jdbcClient
                .sql(SELECT_OWNERS_OF_TEMPLATES)
                .param("templateIds", itemIds)
                .param("owners", owners)
                .query(UUID.class)
                .list());
    }

    public void deleteByItemIdExcept(int itemId, Collection<Integer> keptObjectIds, Collection<UUID> keptOwners) {
        final Map<String, Object> params = new HashMap<>();
        params.put("templateId", itemId);
        String where = "item_template_id = :templateId AND mail_id IS NULL";
        if (!keptOwners.isEmpty()) {
            // One array: everybody in memory would take more parameters than a statement may have.
            where += " AND (owner_id IS NULL OR owner_id <> ALL (:owners))";
            params.put("owners", keptOwners.toArray(UUID[]::new));
        }
        deleteExcept(where, params, keptObjectIds);
    }

    public void deleteOfOwnerByItemIdExcept(int itemId, UUID ownerId, Collection<Integer> keptObjectIds) {
        final Map<String, Object> params = new HashMap<>();
        params.put("templateId", itemId);
        params.put("owner", ownerId);
        deleteExcept("item_template_id = :templateId AND owner_id = :owner", params, keptObjectIds);
    }

    private void deleteExcept(String where, Map<String, Object> params, Collection<Integer> keptObjectIds) {
        final List<UUID> kept = keptObjectIds.stream()
                .map(registry::findId)
                .flatMap(Optional::stream)
                .toList();
        String sql = "DELETE FROM items WHERE " + where;
        if (!kept.isEmpty()) {
            sql += " AND id NOT IN (:kept)";
            params.put("kept", kept);
        }
        jdbcClient.sql(sql).params(params).update();
    }

    public void deleteExceptStaff(Collection<Integer> itemIds) {
        deleteExceptStaff(itemIds, List.of());
    }

    public void deleteExceptStaff(Collection<Integer> itemIds, Collection<UUID> keptOwners) {
        if (itemIds.isEmpty()) {
            return;
        }

        if (keptOwners.isEmpty()) {
            jdbcClient
                    .sql(DELETE_BY_TEMPLATES_EXCEPT_STAFF)
                    .param("templateIds", itemIds)
                    .update();
            return;
        }
        jdbcClient
                .sql(DELETE_BY_TEMPLATES_EXCEPT_STAFF + AND_NOT_OWNED_BY)
                .param("templateIds", itemIds)
                .param("owners", keptOwners)
                .update();
    }

    public void deleteOfOwnerExceptStaff(Collection<Integer> itemIds, UUID ownerId) {
        if (itemIds.isEmpty()) {
            return;
        }

        jdbcClient
                .sql(DELETE_BY_TEMPLATES_EXCEPT_STAFF + AND_OWNED_BY)
                .param("templateIds", itemIds)
                .param("owner", ownerId)
                .update();
    }

    public void deleteVoidWithoutPlace() {
        jdbcClient.sql(DELETE_VOID_WITHOUT_PLACE).update();
    }

    public void deleteLeftByMonsters() {
        jdbcClient.sql(DELETE_LEFT_BY_MONSTERS).update();
    }

    /** @param spared templates that never vanish */
    public void deleteLaidDownBefore(Instant before, Collection<Integer> spared) {
        jdbcClient
                .sql(DELETE_LAID_DOWN_BEFORE)
                .param("before", JdbcTimes.utc(before))
                .param("spared", spared.toArray(Integer[]::new))
                .update();
    }

    /** All that has a place, some thousands at a time: there may be more than fit into memory twice. */
    public void readOnGround(Consumer<List<ItemEntity>> portions) {
        UUID last = new UUID(0, 0);
        List<UUID> ids;
        do {
            ids = jdbcClient
                    .sql(SELECT_ON_GROUND)
                    .param("last", last)
                    .param("count", IDS_PER_QUERY)
                    .query(UUID.class)
                    .list();
            if (!ids.isEmpty()) {
                last = ids.getLast();
                portions.accept(find(BY_IDS, Map.of("ids", ids)));
            }
        } while (ids.size() == IDS_PER_QUERY);
    }

    private List<Integer> deletedHandles(int handle, String sql) {
        return registry
                .findId(handle)
                .map(id -> jdbcClient
                        .sql(sql)
                        .param(id)
                        .query((rs, rowNum) -> rs.getObject("id", UUID.class))
                        .list())
                .orElse(List.of())
                .stream()
                .flatMap(itemId -> registry.findHandle(itemId).stream().boxed())
                .toList();
    }

    // One query per table: the template would read the collections of every item with queries of their own.
    private List<ItemEntity> find(String condition, Map<String, ?> params) {
        final List<ItemEntity> items = items(condition, params);
        if (items.isEmpty()) {
            return items;
        }
        final List<UUID> itemIds = items.stream().map(ItemEntity::id).toList();
        final Map<UUID, ItemAugmentation> augmentations = new HashMap<>();
        jdbcClient.sql(SELECT_AUGMENTATIONS).param("items", itemIds).query((RowCallbackHandler) rs -> augmentations.put(
                rs.getObject("item_id", UUID.class), new ItemAugmentation(rs.getInt("augmentation_id"))));
        final Map<UUID, Set<ItemElemental>> elementals = children(
                SELECT_ELEMENTALS,
                itemIds,
                (rs, rowNum) -> ItemElemental.builder()
                        .element(rs.getByte("element"))
                        .value(rs.getInt("element_value"))
                        .build());
        final Map<UUID, PetEntity> petsByItem = pets.findByItems(itemIds);
        final Map<UUID, GroundPlace> places = places(items);
        return items.stream()
                .map(item -> item.toBuilder()
                        .augmentation(augmentations.get(item.id()))
                        .elementals(elementals.getOrDefault(item.id(), Set.of()))
                        .pet(petsByItem.get(item.id()))
                        .ground(places.get(item.id()))
                        .build())
                .toList();
    }

    // Next to no owner's items lie on the ground, so most loads need no query here.
    private Map<UUID, GroundPlace> places(List<ItemEntity> items) {
        final List<UUID> dropped = items.stream()
                .filter(item -> item.location() == ItemLocation.VOID)
                .map(ItemEntity::id)
                .toList();
        final Map<UUID, GroundPlace> places = new HashMap<>();
        if (!dropped.isEmpty()) {
            jdbcClient.sql(SELECT_PLACES).param("items", dropped).query((RowCallbackHandler) rs -> places.put(
                    rs.getObject("item_id", UUID.class),
                    GroundPlace.builder()
                            .x(rs.getInt("x"))
                            .y(rs.getInt("y"))
                            .z(rs.getInt("z"))
                            .droppedAt(JdbcTimes.instant(rs, "dropped_at"))
                            .droppedBy(rs.getObject("dropped_by", UUID.class))
                            .build()));
        }
        return places;
    }

    private List<ItemEntity> items(String condition, Map<String, ?> params) {
        // The rows of a player live as long as it plays: they share one object for their owner.
        final Map<UUID, UUID> owners = new HashMap<>();
        return jdbcClient
                .sql(SELECT_ITEMS.formatted(condition))
                .params(params)
                .query((rs, rowNum) -> toEntity(rs, owners))
                .list();
    }

    private <C> Map<UUID, Set<C>> children(String sql, List<UUID> itemIds, RowMapper<C> child) {
        final Map<UUID, Set<C>> children = new HashMap<>();
        jdbcClient.sql(sql).param("items", itemIds).query((RowCallbackHandler)
                rs -> children.computeIfAbsent(rs.getObject("item_id", UUID.class), _ -> new HashSet<>())
                        .add(child.mapRow(rs, 0)));
        return children;
    }

    private static Map<String, Object> byOwnerAndLocations(UUID ownerId, Collection<ItemLocation> locations) {
        return Map.of(
                "owner",
                ownerId,
                "locations",
                locations.stream().map(ItemLocation::name).toList());
    }

    private static ItemEntity toEntity(ResultSet rs, Map<UUID, UUID> owners) throws SQLException {
        return ItemEntity.builder()
                .id(rs.getObject("id", UUID.class))
                .ownerId(owners.computeIfAbsent(rs.getObject("owner_id", UUID.class), Function.identity()))
                .mailId(rs.getObject("mail_id", UUID.class))
                .itemTemplateId(rs.getInt("item_template_id"))
                .count(rs.getLong("count"))
                .location(ItemLocation.valueOf(rs.getString("location")))
                .locationSlot(rs.getObject("location_slot", Integer.class))
                .enchantLevel(rs.getInt("enchant_level"))
                .customType1(rs.getInt("custom_type1"))
                .customType2(rs.getInt("custom_type2"))
                .manaLeft(rs.getObject("mana_left", Integer.class))
                .expiresAt(JdbcTimes.instant(rs, "expires_at"))
                .transmogId(rs.getObject("transmog_id", Integer.class))
                .version(rs.getLong("version"))
                .build();
    }
}
