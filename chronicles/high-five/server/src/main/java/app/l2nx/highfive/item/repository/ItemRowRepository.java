/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item.repository;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.value.ValueRefusal;
import app.l2nx.engine.core.persistence.value.item.CommittedItemRow;
import app.l2nx.engine.core.persistence.value.item.Holder;
import app.l2nx.engine.core.persistence.value.item.HolderType;
import app.l2nx.engine.core.persistence.value.item.ItemMovement;
import app.l2nx.engine.core.persistence.value.item.ItemRowState;
import app.l2nx.engine.core.persistence.value.item.ItemTransfer;
import app.l2nx.engine.core.persistence.value.item.ReservedItem;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.item.ItemRows;
import app.l2nx.highfive.repository.item.ItemAugmentationRepository;
import app.l2nx.highfive.repository.item.ItemElementalRepository;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.ItemColumns;
import app.l2nx.highfive.repository.item.model.ItemElemental;
import app.l2nx.highfive.repository.pet.PetRepository;
import app.l2nx.highfive.repository.pet.model.PetEntity;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.JdbcUpdateAffectedIncorrectNumberOfRowsException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ItemRowRepository implements ItemRows {
    private static final String SET_COUNT =
            "UPDATE items SET count = :count, version = version + 1 WHERE id = :id AND owner_id = :ownerId";
    // No adena stack grows past the most a character may hold; the row is left as it is when it would.
    private static final String ADD_COUNT = """
        UPDATE items SET count = count + :delta, version = version + 1
        WHERE id = :id AND (item_template_id <> :adena OR count + :delta <= :maxAdena)
        RETURNING count\
        """;
    private static final String MOVE = """
        UPDATE items
        SET location = :location, location_slot = :locationSlot, owner_id = :ownerId, version = version + 1
        WHERE id = :id AND owner_id = :fromOwnerId AND location = 'INVENTORY'\
        """;
    private static final String SPLIT = """
        INSERT INTO items (
            id, owner_id, item_template_id, count, enchant_level, location, location_slot,
            custom_type1, custom_type2, mana_left, expires_at)
        SELECT :newId, :ownerId, item_template_id, :count, enchant_level, :location, :locationSlot,
               custom_type1, custom_type2, mana_left, expires_at
        FROM items
        WHERE id = :id\
        """;
    private static final String DELETE_ITEM = "DELETE FROM items WHERE id = ?";
    private static final String DELETE_OWNED_ITEM = "DELETE FROM items WHERE id = ? AND owner_id = ?";
    private static final String LOCK_CHARACTER = "SELECT id FROM characters WHERE id = ? FOR NO KEY UPDATE";
    private static final String SELECT_STACK = """
        SELECT id, count FROM items
        WHERE owner_id = :ownerId AND location IN (:locations) AND item_template_id = :itemTemplateId
        ORDER BY id
        LIMIT 1
        FOR UPDATE\
        """;
    private static final String COUNT_ROWS =
            "SELECT count(*) FROM items WHERE owner_id = :ownerId AND location = :location";
    private static final String SELECT_ROWS = """
        SELECT i.id, i.owner_id, i.location, i.location_slot, i.item_template_id, i.count, i.enchant_level,
               i.custom_type1, i.custom_type2, i.mana_left, i.expires_at, i.version, a.augmentation_id
        FROM items i
        LEFT JOIN item_augmentations a ON a.item_id = i.id
        WHERE i.id IN (:ids)\
        """;
    private static final String SELECT_ELEMENTALS = """
        SELECT item_id, element, element_value FROM item_elementals
        WHERE item_id IN (:ids)
        ORDER BY item_id, element\
        """;
    private static final String SELECT_VARIABLES =
            "SELECT item_id, name, content FROM item_variables WHERE item_id IN (:ids)";

    private final JdbcClient jdbcClient;
    private final ItemRepository itemRepository;
    private final ItemAugmentationRepository augmentations;
    private final ItemElementalRepository elementals;
    private final PetRepository pets;

    // The same unsaved row can come twice per transaction (the fee, a stack item); the second insert is a no-op.
    @Override
    public void insertUnstored(ItemRowState row) {
        if (row.unstoredRow() == null) {
            return;
        }
        final UnstoredItem item = (UnstoredItem) row.unstoredRow();
        if (!itemRepository.insert(item.columns())) {
            return;
        }
        if (item.augmentationId() != null) {
            augmentations.save(item.itemId(), item.augmentationId());
        }
        elementals.replaceAll(item.itemId(), item.elementals());
    }

    @Override
    public ItemTransfer moveTo(Holder target, List<ReservedItem> items, List<ItemRowState> online, Enum<?> adenaLimit)
            throws ValueRefusal {
        final Arrivals arrivals = arrivals(target, online);
        final List<ItemMovement> movements = new ArrayList<>();
        for (ReservedItem item : items) {
            final ItemRowState row = item.row();
            insertUnstored(row);
            movements.add(ItemRows.movement(
                    HolderType.INVENTORY, row.ownerId(), row.itemTemplateId(), row.itemId(), -item.count()));
            final Optional<UUID> stack = arrivals.merge(row.itemTemplateId(), item.count(), adenaLimit);
            final UUID arrivedIn;
            if (stack.isPresent()) {
                leave(row, item);
                arrivedIn = stack.get();
            } else if (item.wholeRow()) {
                require(
                        MOVE,
                        jdbcClient
                                .sql(MOVE)
                                .param("location", arrivals.location().name())
                                .param("locationSlot", arrivals.slot())
                                .param("ownerId", target.id())
                                .param("id", row.itemId())
                                .param("fromOwnerId", row.ownerId())
                                .update());
                arrivedIn = row.itemId();
                arrivals.movedIn(row.itemTemplateId(), arrivedIn, item.count());
            } else {
                setCount(row.itemId(), row.ownerId(), row.count() - item.count());
                arrivedIn = EntityIds.next();
                require(
                        SPLIT,
                        jdbcClient
                                .sql(SPLIT)
                                .param("newId", arrivedIn)
                                .param("ownerId", target.id())
                                .param("count", item.count())
                                .param("location", arrivals.location().name())
                                .param("locationSlot", arrivals.slot())
                                .param("id", row.itemId())
                                .update());
                arrivals.movedIn(row.itemTemplateId(), arrivedIn, item.count());
            }
            movements.add(ItemRows.movement(target.type(), target.id(), row.itemTemplateId(), arrivedIn, item.count()));
        }
        return new ItemTransfer(movements, arrivals.rows());
    }

    @Override
    public ItemTransfer create(Holder target, ItemRowState created, List<ItemRowState> online, Enum<?> adenaLimit)
            throws ValueRefusal {
        final Arrivals arrivals = arrivals(target, online);
        final UUID arrivedIn = arrivals.merge(created.itemTemplateId(), created.count(), adenaLimit)
                .orElse(null);
        final UUID itemId;
        if (arrivedIn != null) {
            itemId = arrivedIn;
        } else {
            insertUnstored(created);
            itemId = created.itemId();
            arrivals.movedIn(created.itemTemplateId(), itemId, created.count());
        }
        return new ItemTransfer(
                List.of(ItemRows.movement(
                        target.type(), target.id(), created.itemTemplateId(), itemId, created.count())),
                arrivals.rows());
    }

    @Override
    public Arrivals arrivals(Holder target, List<ItemRowState> online) {
        final Map<Integer, Stack> stacks = new HashMap<>();
        if (online != null) {
            // A stack the same transaction paid away to nothing lost its row; an item moves in as a row of its own.
            online.stream().filter(stack -> stack.count() > 0).forEach(stack -> {
                insertUnstored(stack);
                stacks.put(stack.itemTemplateId(), new Stack(stack.itemId(), stack.count()));
            });
        } else {
            lockCharacter(target.id());
        }
        return new HolderArrivals(target, online != null, stacks);
    }

    @Override
    public ItemTransfer adena(Holder holder, long delta, ItemRowState online, Enum<?> adenaLimit) throws ValueRefusal {
        final ItemLocation location = location(holder);
        final UUID itemId;
        final long count;
        if (online != null) {
            insertUnstored(online);
            itemId = online.itemId();
            count = checkAdenaLimit(Inventory.ADENA_ID, online.count() + delta, adenaLimit);
            checkNotNegative(holder, count);
            if (count == 0) {
                require(
                        DELETE_OWNED_ITEM,
                        jdbcClient
                                .sql(DELETE_OWNED_ITEM)
                                .param(itemId)
                                .param(holder.id())
                                .update());
            } else {
                setCount(itemId, holder.id(), count);
            }
        } else {
            lockCharacter(holder.id());
            final Stack stack = findStack(holder, Inventory.ADENA_ID).orElse(null);
            if (stack != null) {
                itemId = stack.itemId();
                count = stack.count() + delta;
                checkNotNegative(holder, count);
                if (count == 0) {
                    delete(itemId);
                } else {
                    addCount(itemId, delta).orElseThrow(() -> new ValueRefusal(adenaLimit));
                }
            } else if (delta > 0) {
                itemId = EntityIds.next();
                count = checkAdenaLimit(Inventory.ADENA_ID, delta, adenaLimit);
                itemRepository.insert(ItemColumns.builder()
                        .id(itemId)
                        .ownerId(holder.id())
                        .itemTemplateId(Inventory.ADENA_ID)
                        .count(delta)
                        .location(location)
                        .locationSlot(slot(location))
                        .build());
            } else {
                throw new IllegalStateException(holder + " has no adena to pay " + -delta);
            }
        }
        final List<CommittedItemRow> rows = count == 0
                ? List.of(CommittedItem.builder()
                        .itemId(itemId)
                        .ownerId(holder.id())
                        .location(location)
                        .itemTemplateId(Inventory.ADENA_ID)
                        .elementals(List.of())
                        .arrived(delta)
                        .build())
                : rows(Map.of(itemId, delta));
        return new ItemTransfer(
                List.of(ItemRows.movement(holder.type(), holder.id(), Inventory.ADENA_ID, itemId, delta)), rows);
    }

    @Override
    public int countRows(Holder holder) {
        return jdbcClient
                .sql(COUNT_ROWS)
                .param("ownerId", holder.id())
                .param("location", location(holder).name())
                .query(Integer.class)
                .single();
    }

    // Serializes offline writes to one character: two of them cannot both find no stack and both insert one.
    private void lockCharacter(UUID characterId) {
        if (jdbcClient
                .sql(LOCK_CHARACTER)
                .param(characterId)
                .query(UUID.class)
                .optional()
                .isEmpty()) {
            throw new IllegalStateException("No character " + characterId + " to hold the items");
        }
    }

    private Optional<Stack> findStack(Holder holder, int itemTemplateId) {
        final List<String> locations = location(holder) == ItemLocation.INVENTORY
                // An equipped stack (arrows, bolts) is the one the inventory merges into.
                ? List.of(ItemLocation.INVENTORY.name(), ItemLocation.PAPERDOLL.name())
                : List.of(location(holder).name());
        return jdbcClient
                .sql(SELECT_STACK)
                .param("ownerId", holder.id())
                .param("locations", locations)
                .param("itemTemplateId", itemTemplateId)
                .query((rs, rowNum) -> new Stack(rs.getObject("id", UUID.class), rs.getLong("count")))
                .optional();
    }

    @Override
    public void setCount(UUID itemId, UUID ownerId, long count) {
        require(
                SET_COUNT,
                jdbcClient
                        .sql(SET_COUNT)
                        .param("count", count)
                        .param("id", itemId)
                        .param("ownerId", ownerId)
                        .update());
    }

    // Empty when an adena stack would pass the most a character may hold.
    private OptionalLong addCount(UUID itemId, long delta) {
        return jdbcClient
                .sql(ADD_COUNT)
                .param("delta", delta)
                .param("id", itemId)
                .param("adena", Inventory.ADENA_ID)
                .param("maxAdena", PlayerConfig.MAX_ADENA)
                .query(Long.class)
                .optional()
                .map(OptionalLong::of)
                .orElse(OptionalLong.empty());
    }

    private void delete(UUID itemId) {
        jdbcClient.sql(DELETE_ITEM).param(itemId).update();
    }

    @Override
    public List<CommittedItemRow> rows(List<UUID> itemIds) {
        if (itemIds.isEmpty()) {
            return List.of();
        }
        final Map<UUID, List<ItemElemental>> elementalsByItem = new HashMap<>();
        jdbcClient.sql(SELECT_ELEMENTALS).param("ids", itemIds).query(rs -> {
            elementalsByItem
                    .computeIfAbsent(rs.getObject("item_id", UUID.class), id -> new ArrayList<>())
                    .add(ItemElemental.builder()
                            .element(rs.getByte("element"))
                            .value(rs.getInt("element_value"))
                            .build());
        });
        final Map<UUID, Map<String, String>> variables = new HashMap<>();
        jdbcClient.sql(SELECT_VARIABLES).param("ids", itemIds).query(rs -> {
            variables
                    .computeIfAbsent(rs.getObject("item_id", UUID.class), id -> new HashMap<>())
                    .put(rs.getString("name"), rs.getString("content"));
        });
        final Map<UUID, PetEntity> petsByItem = pets.findByItems(itemIds);
        final Map<UUID, CommittedItem> rows = new HashMap<>();
        jdbcClient.sql(SELECT_ROWS).param("ids", itemIds).query(rs -> {
            final UUID id = rs.getObject("id", UUID.class);
            rows.put(
                    id,
                    toRow(rs, elementalsByItem.getOrDefault(id, List.of())).toBuilder()
                            .variables(variables.get(id))
                            .pet(petsByItem.get(id))
                            .build());
        });
        return itemIds.stream()
                .distinct()
                .map(rows::get)
                .filter(Objects::nonNull)
                .map(CommittedItemRow.class::cast)
                .toList();
    }

    private List<CommittedItemRow> rows(Map<UUID, Long> arrived) {
        return rows(List.copyOf(arrived.keySet())).stream()
                .map(CommittedItem.class::cast)
                .map(row -> row.toBuilder().arrived(arrived.get(row.itemId())).build())
                .map(CommittedItemRow.class::cast)
                .toList();
    }

    private void leave(ItemRowState row, ReservedItem item) {
        if (item.wholeRow()) {
            require(
                    DELETE_OWNED_ITEM,
                    jdbcClient
                            .sql(DELETE_OWNED_ITEM)
                            .param(row.itemId())
                            .param(row.ownerId())
                            .update());
        } else {
            setCount(row.itemId(), row.ownerId(), row.count() - item.count());
        }
    }

    private record Stack(UUID itemId, long count) {}

    private final class HolderArrivals implements Arrivals {
        private final Holder target;
        private final boolean online;
        private final Map<Integer, Stack> stacks;
        private final Map<UUID, Long> arrived = new LinkedHashMap<>();

        HolderArrivals(Holder target, boolean online, Map<Integer, Stack> stacks) {
            this.target = target;
            this.online = online;
            this.stacks = stacks;
        }

        @Override
        public Optional<UUID> merge(int itemTemplateId, long count, Enum<?> adenaLimit) throws ValueRefusal {
            if (!stackable(itemTemplateId)) {
                return Optional.empty();
            }
            Stack stack = stacks.get(itemTemplateId);
            if ((stack == null) && !online) {
                stack = findStack(target, itemTemplateId).orElse(null);
            }
            if (stack == null) {
                return Optional.empty();
            }
            final long merged;
            if (online) {
                merged = checkAdenaLimit(itemTemplateId, stack.count() + count, adenaLimit);
                setCount(stack.itemId(), target.id(), merged);
            } else {
                merged = addCount(stack.itemId(), count).orElseThrow(() -> new ValueRefusal(adenaLimit));
            }
            stacks.put(itemTemplateId, new Stack(stack.itemId(), merged));
            arrived.merge(stack.itemId(), count, Long::sum);
            return Optional.of(stack.itemId());
        }

        @Override
        public void movedIn(int itemTemplateId, UUID itemId, long count) {
            if (stackable(itemTemplateId)) {
                stacks.put(itemTemplateId, new Stack(itemId, count));
            }
            arrived.merge(itemId, count, Long::sum);
        }

        @Override
        public ItemLocation location() {
            return ItemRowRepository.location(target);
        }

        @Override
        public Integer slot() {
            return ItemRowRepository.slot(location());
        }

        @Override
        public List<CommittedItemRow> rows() {
            return ItemRowRepository.this.rows(arrived);
        }
    }

    private static CommittedItem toRow(ResultSet rs, List<ItemElemental> elementals) throws SQLException {
        return CommittedItem.builder()
                .itemId(rs.getObject("id", UUID.class))
                .ownerId(rs.getObject("owner_id", UUID.class))
                .location(ItemLocation.valueOf(rs.getString("location")))
                .locationSlot(rs.getObject("location_slot", Integer.class))
                .itemTemplateId(rs.getInt("item_template_id"))
                .count(rs.getLong("count"))
                .enchantLevel(rs.getInt("enchant_level"))
                .customType1(rs.getInt("custom_type1"))
                .customType2(rs.getInt("custom_type2"))
                .manaLeft(rs.getObject("mana_left", Integer.class))
                .expiresAt(JdbcTimes.instant(rs, "expires_at"))
                .augmentationId(rs.getObject("augmentation_id", Integer.class))
                .elementals(elementals)
                .version(rs.getLong("version"))
                .build();
    }

    private static boolean stackable(int itemTemplateId) {
        final ItemTemplate template = ItemData.getInstance().getTemplate(itemTemplateId);
        return (template != null) && template.isStackable();
    }

    private static ItemLocation location(Holder holder) {
        return switch (holder.type()) {
            case INVENTORY -> ItemLocation.INVENTORY;
            case WAREHOUSE -> ItemLocation.WAREHOUSE;
            case FREIGHT -> ItemLocation.FREIGHT;
            case MAIL -> throw new IllegalArgumentException("A mail holds no character items: " + holder);
        };
    }

    private static Integer slot(ItemLocation location) {
        return location == ItemLocation.INVENTORY ? 0 : null;
    }

    private static long checkAdenaLimit(int itemTemplateId, long count, Enum<?> adenaLimit) throws ValueRefusal {
        if ((itemTemplateId == Inventory.ADENA_ID) && (count > PlayerConfig.MAX_ADENA)) {
            throw new ValueRefusal(adenaLimit);
        }
        return count;
    }

    private static void checkNotNegative(Holder holder, long count) {
        if (count < 0) {
            throw new IllegalStateException(holder + " cannot pay: its adena would be " + count);
        }
    }

    // An owner or location condition that fails throws, which rolls the value transaction back.
    private static void require(String sql, int updated) {
        if (updated != 1) {
            throw new JdbcUpdateAffectedIncorrectNumberOfRowsException(sql, 1, updated);
        }
    }
}
