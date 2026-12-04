/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.repository.item;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.repository.References;
import app.l2nx.highfive.repository.item.model.ItemColumns;
import app.l2nx.highfive.repository.item.model.ItemRow;
import app.l2nx.highfive.repository.item.model.LotteryTicket;
import app.l2nx.highfive.repository.item.model.StoredItem;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Items owned by a character or a clan. Rows attached to a mail belong to the mail module: no write by handle and no
 * bulk delete here touches one; it inserts its rows through {@link #insert(ItemColumns)}.
 */
@Repository
@RequiredArgsConstructor
public class ItemRepository {
    // NULLS FIRST: the pet inventory has no slot, and MySQL sorted its 0 before the equipped slots.
    private static final String SELECT_BY_OWNER_AND_LOCATIONS = """
        SELECT id, item_template_id, count, location, location_slot, enchant_level,
               custom_type1, custom_type2, mana_left, expires_at
        FROM items
        WHERE owner_id = ? AND location IN (?, ?)
        ORDER BY location_slot NULLS FIRST\
        """;
    private static final String SELECT_BY_OWNER_AND_LOCATION = """
        SELECT id, item_template_id, count, location, location_slot, enchant_level,
               custom_type1, custom_type2, mana_left, expires_at
        FROM items
        WHERE owner_id = ? AND location = ?\
        """;
    private static final String EXISTS_PET_ITEMS =
            "SELECT EXISTS (SELECT 1 FROM items WHERE owner_id = ? AND location IN ('PET', 'PET_EQUIP'))";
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
            custom_type1, custom_type2, mana_left, expires_at)
        VALUES (:id, :ownerId, :mailId, :itemTemplateId, :count, :location, :locationSlot, :enchantLevel,
                :customType1, :customType2, :manaLeft, :expiresAt)
        ON CONFLICT (id) DO NOTHING\
        """;
    // A late save cannot pull back a row a value transaction moved into a mail.
    private static final String UPDATE_ITEM = """
        UPDATE items
        SET owner_id = ?, count = ?, location = ?, location_slot = ?, enchant_level = ?,
            custom_type1 = ?, custom_type2 = ?, mana_left = ?, expires_at = ?
        WHERE id = ? AND mail_id IS NULL\
        """;
    // Moves equipped items only: other locations have no slot to keep, and items in transit belong to no one.
    private static final String UNEQUIP_ALL =
            "UPDATE items SET location = 'INVENTORY' WHERE owner_id = ? AND location = 'PAPERDOLL'";
    private static final String DELETE_ITEM = "DELETE FROM items WHERE id = ? AND mail_id IS NULL";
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
    private final IdentityRegistry registry;

    public List<StoredItem> findStored(UUID ownerId, ItemLocation baseLocation, ItemLocation equipLocation) {
        return jdbcClient
                .sql(SELECT_BY_OWNER_AND_LOCATIONS)
                .param(ownerId)
                .param(baseLocation.name())
                .param(equipLocation.name())
                .query((rs, rowNum) -> toStored(rs))
                .list();
    }

    public List<StoredItem> findStored(UUID ownerId, ItemLocation location) {
        return jdbcClient
                .sql(SELECT_BY_OWNER_AND_LOCATION)
                .param(ownerId)
                .param(location.name())
                .query((rs, rowNum) -> toStored(rs))
                .list();
    }

    public List<ItemRow> findByOwner(int ownerId, ItemLocation baseLocation, ItemLocation equipLocation) {
        return registry.findId(ownerId)
                .map(id -> withHandles(findStored(id, baseLocation, equipLocation)))
                .orElse(List.of());
    }

    public List<ItemRow> findByOwner(int ownerId, ItemLocation location) {
        return registry.findId(ownerId)
                .map(id -> withHandles(findStored(id, location)))
                .orElse(List.of());
    }

    public boolean hasPetItems(UUID ownerId) {
        return jdbcClient
                .sql(EXISTS_PET_ITEMS)
                .param(ownerId)
                .query(Boolean.class)
                .single();
    }

    public boolean hasPetItems(int characterId) {
        return registry.findId(characterId).map(this::hasPetItems).orElse(false);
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

    /**
     * @param ownerId the character or clan handle
     * @throws DuplicateKeyException when the row is stored already
     */
    public void insert(int ownerId, ItemRow item) {
        final ItemColumns columns =
                ItemColumns.of(registry.idOf(item.objectId()), References.required(registry, ownerId), item);
        if (!insert(columns)) {
            throw new DuplicateKeyException("Item " + columns.id() + " is stored already");
        }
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
                        .update()
                == 1;
    }

    /**
     * @param ownerId the character or clan handle
     */
    public void update(int ownerId, ItemRow item) {
        registry.findId(item.objectId()).ifPresent(id -> {
            final ItemColumns columns = ItemColumns.of(id, References.required(registry, ownerId), item);
            jdbcClient
                    .sql(UPDATE_ITEM)
                    .param(columns.ownerId())
                    .param(columns.count())
                    .param(columns.location().name())
                    .param(columns.locationSlot())
                    .param(columns.enchantLevel())
                    .param(columns.customType1())
                    .param(columns.customType2())
                    .param(columns.manaLeft())
                    .param(JdbcTimes.utc(columns.expiresAt()))
                    .param(id)
                    .update();
        });
    }

    public void unequipAll(int characterId) {
        registry.findId(characterId)
                .ifPresent(id -> jdbcClient.sql(UNEQUIP_ALL).param(id).update());
    }

    /**
     * Its augmentation, elementals, variables, pet and pet effects go with it; a row attached to a mail stays.
     */
    public void delete(int objectId) {
        registry.findId(objectId)
                .ifPresent(id -> jdbcClient.sql(DELETE_ITEM).param(id).update());
    }

    /**
     * @return the handles of the deleted items that are in use, for the caller to release once the deletion commits
     */
    public List<Integer> deleteByOwner(int ownerId) {
        return deletedHandles(ownerId, DELETE_BY_OWNER);
    }

    public int deleteByOwner(int ownerId, int itemId) {
        return registry.findId(ownerId)
                .map(id -> jdbcClient
                        .sql(DELETE_BY_OWNER_AND_TEMPLATE)
                        .param(id)
                        .param(itemId)
                        .update())
                .orElse(0);
    }

    public Set<UUID> findOwnersOfTemplate(int itemId, Collection<UUID> owners) {
        return findOwnersOfTemplates(List.of(itemId), owners);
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

    public void deleteByItemIdExcept(int itemId, Collection<Integer> keptObjectIds) {
        deleteByItemIdExcept(itemId, keptObjectIds, List.of());
    }

    /** Leaves the rows in a mail: they move value and are purged through the mail ledger. */
    public void deleteByItemIdExcept(int itemId, Collection<Integer> keptObjectIds, Collection<UUID> keptOwners) {
        final Map<String, Object> params = new HashMap<>();
        params.put("templateId", itemId);
        String where = "item_template_id = :templateId AND mail_id IS NULL";
        if (!keptOwners.isEmpty()) {
            where += " AND (owner_id IS NULL OR owner_id NOT IN (:owners))";
            params.put("owners", keptOwners);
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

    private List<ItemRow> withHandles(List<StoredItem> items) {
        return items.stream()
                .map(item -> item.toRow(registry.handleOf(item.id())))
                .toList();
    }

    private static StoredItem toStored(ResultSet rs) throws SQLException {
        final Integer manaLeft = rs.getObject("mana_left", Integer.class);
        return StoredItem.builder()
                .id(rs.getObject("id", UUID.class))
                .itemTemplateId(rs.getInt("item_template_id"))
                .count(rs.getLong("count"))
                .location(ItemLocation.valueOf(rs.getString("location")))
                .locationSlot(rs.getInt("location_slot"))
                .enchantLevel(rs.getInt("enchant_level"))
                .customType1(rs.getInt("custom_type1"))
                .customType2(rs.getInt("custom_type2"))
                .mana(manaLeft == null ? -1 : manaLeft)
                .expiresAt(JdbcTimes.instant(rs, "expires_at"))
                .build();
    }
}
