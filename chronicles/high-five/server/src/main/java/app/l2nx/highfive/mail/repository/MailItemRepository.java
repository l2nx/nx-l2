/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mail.repository;

import app.l2nx.engine.core.clock.GameClock;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.value.ValueRefusal;
import app.l2nx.engine.core.persistence.value.item.CommittedItemRow;
import app.l2nx.engine.core.persistence.value.item.Holder;
import app.l2nx.engine.core.persistence.value.item.HolderType;
import app.l2nx.engine.core.persistence.value.item.ItemMovement;
import app.l2nx.engine.core.persistence.value.item.ItemRowState;
import app.l2nx.engine.core.persistence.value.item.ItemTransfer;
import app.l2nx.engine.core.persistence.value.item.ReservedItem;
import app.l2nx.engine.mail.CreatedItems;
import app.l2nx.engine.mail.MailItemStore;
import app.l2nx.engine.mail.MailRefusal;
import app.l2nx.engine.mail.NewItem;
import app.l2nx.engine.mail.Recipient;
import app.l2nx.engine.mail.view.AttachmentSnapshot;
import app.l2nx.highfive.data.xml.AdminData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.item.ItemRows;
import app.l2nx.highfive.mail.ItemSnapshots;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.item.model.ItemColumns;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.JdbcUpdateAffectedIncorrectNumberOfRowsException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Statements join the value transaction through the shared {@link JdbcClient}. */
@Repository
@RequiredArgsConstructor
public class MailItemRepository implements MailItemStore {
    private static final String SELECT_RECIPIENT_BY_NAME =
            "SELECT id, name, access_level FROM characters WHERE name = ?";
    private static final String SELECT_RECIPIENT_BY_ID = "SELECT id, name, access_level FROM characters WHERE id = ?";
    private static final String EXISTS_BLOCK = """
        SELECT EXISTS (
            SELECT 1 FROM character_relations
            WHERE character_id = ? AND target_character_id = ? AND relation = 'BLOCK')\
        """;
    private static final String MOVE_TO_MAIL = """
        UPDATE items
        SET location = 'MAIL', location_slot = NULL, owner_id = NULL, mail_id = :mailId, count = :count,
            version = version + 1
        WHERE id = :id AND owner_id = :ownerId AND location = 'INVENTORY'\
        """;
    private static final String SPLIT_INTO_MAIL = """
        INSERT INTO items (
            id, owner_id, item_template_id, count, enchant_level, location, location_slot, mail_id,
            custom_type1, custom_type2, mana_left, expires_at)
        SELECT :newId, NULL, item_template_id, :count, enchant_level, 'MAIL', NULL, :mailId,
               custom_type1, custom_type2, mana_left, expires_at
        FROM items
        WHERE id = :id\
        """;
    private static final String SELECT_MAIL_ITEMS_FOR_UPDATE =
            "SELECT id, item_template_id, count FROM items WHERE mail_id = ? ORDER BY id FOR UPDATE";
    private static final String MOVE_FROM_MAIL = """
        UPDATE items
        SET location = :location, location_slot = :locationSlot, owner_id = :ownerId, mail_id = NULL,
            version = version + 1
        WHERE id = :id AND mail_id = :mailId\
        """;
    private static final String DELETE_ITEM = "DELETE FROM items WHERE id = ?";
    private static final String MOVE_TO_OTHER_MAIL =
            "UPDATE items SET mail_id = ?, version = version + 1 WHERE mail_id = ? RETURNING id, item_template_id,"
                    + " count";
    private static final String COUNT_MAIL_ITEMS = "SELECT count(*) FROM items WHERE mail_id = ?";
    private static final String DELETE_MAIL_ITEMS =
            "DELETE FROM items WHERE mail_id = ? RETURNING id, item_template_id, count";
    private static final String DELETE_MAIL_ITEMS_OF_TEMPLATES = """
        DELETE FROM items
        WHERE mail_id IS NOT NULL AND item_template_id IN (:templateIds)
        RETURNING id, mail_id, item_template_id, count\
        """;

    private final JdbcClient jdbcClient;
    private final GameClock clock;
    private final ItemRepository itemRepository;
    private final ItemRows itemRows;

    @Override
    public Optional<Recipient> findRecipient(String name) {
        return jdbcClient
                .sql(SELECT_RECIPIENT_BY_NAME)
                .param(name)
                .query((rs, rowNum) -> toRecipient(rs))
                .optional();
    }

    @Override
    public Optional<Recipient> findRecipient(UUID id) {
        return jdbcClient
                .sql(SELECT_RECIPIENT_BY_ID)
                .param(id)
                .query((rs, rowNum) -> toRecipient(rs))
                .optional();
    }

    @Override
    public boolean isBlocked(UUID receiverId, UUID senderId) {
        return jdbcClient
                .sql(EXISTS_BLOCK)
                .param(receiverId)
                .param(senderId)
                .query(Boolean.class)
                .single();
    }

    @Override
    public List<ItemMovement> toMail(UUID mailId, List<ReservedItem> items) {
        final List<ItemMovement> movements = new ArrayList<>();
        for (ReservedItem item : items) {
            final ItemRowState row = item.row();
            itemRows.insertUnstored(row);
            UUID mailItemId = row.itemId();
            if (item.wholeRow()) {
                require(
                        MOVE_TO_MAIL,
                        jdbcClient
                                .sql(MOVE_TO_MAIL)
                                .param("mailId", mailId)
                                .param("count", item.count())
                                .param("id", row.itemId())
                                .param("ownerId", row.ownerId())
                                .update());
            } else {
                itemRows.setCount(row.itemId(), row.ownerId(), row.count() - item.count());
                mailItemId = EntityIds.next();
                require(
                        SPLIT_INTO_MAIL,
                        jdbcClient
                                .sql(SPLIT_INTO_MAIL)
                                .param("newId", mailItemId)
                                .param("count", item.count())
                                .param("mailId", mailId)
                                .param("id", row.itemId())
                                .update());
            }
            movements.add(ItemRows.movement(
                    HolderType.INVENTORY, row.ownerId(), row.itemTemplateId(), row.itemId(), -item.count()));
            movements.add(ItemRows.movement(HolderType.MAIL, mailId, row.itemTemplateId(), mailItemId, item.count()));
        }
        return movements;
    }

    @Override
    public void checkCreatable(List<NewItem> items) {
        for (NewItem item : items) {
            if (!template(item.itemTemplateId()).isStackable() && (item.count() > 1)) {
                throw new IllegalArgumentException("A mail item of template " + item.itemTemplateId()
                        + " is not stackable and cannot hold " + item.count());
            }
        }
    }

    @Override
    public CreatedItems createInMail(UUID mailId, List<NewItem> items) {
        final Instant now = clock.wallClock().instant().truncatedTo(ChronoUnit.MILLIS);
        final List<ItemMovement> movements = new ArrayList<>();
        final List<AttachmentSnapshot> snapshots = new ArrayList<>();
        checkCreatable(items);
        for (NewItem item : items) {
            final ItemTemplate template = template(item.itemTemplateId());
            final Integer manaLeft = template.getDuration() < 0 ? null : template.getDuration();
            final Instant expiresAt = template.getTime() < 0 ? null : now.plus(Duration.ofMinutes(template.getTime()));
            final UUID id = EntityIds.next();
            itemRepository.insert(ItemColumns.builder()
                    .id(id)
                    .mailId(mailId)
                    .itemTemplateId(item.itemTemplateId())
                    .count(item.count())
                    .enchantLevel(item.enchantLevel())
                    .location(ItemLocation.MAIL)
                    .manaLeft(manaLeft)
                    .expiresAt(expiresAt)
                    .build());
            movements.add(ItemRows.movement(HolderType.MAIL, mailId, item.itemTemplateId(), id, item.count()));
            snapshots.add(AttachmentSnapshot.builder()
                    .slot(snapshots.size())
                    .itemTemplateId(item.itemTemplateId())
                    .count(item.count())
                    .enchantLevel(item.enchantLevel())
                    .manaLeft(manaLeft)
                    .itemExpiresAt(expiresAt)
                    .enchantOptions(ItemSnapshots.enchantOptions(item.itemTemplateId(), item.enchantLevel()))
                    .build());
        }
        return new CreatedItems(movements, snapshots);
    }

    @Override
    public ItemTransfer toCharacter(UUID mailId, Holder target, List<ItemRowState> online) throws ValueRefusal {
        if ((target.type() != HolderType.INVENTORY) && (target.type() != HolderType.WAREHOUSE)) {
            throw new IllegalArgumentException("Mail delivers into no " + target);
        }
        final ItemRows.Arrivals arrivals = itemRows.arrivals(target, online);
        final List<ItemMovement> movements = new ArrayList<>();
        for (MailItem item : mailItems(mailId)) {
            movements.add(ItemRows.movement(HolderType.MAIL, mailId, item.itemTemplateId(), item.id(), -item.count()));
            final Optional<UUID> stack = arrivals.merge(item.itemTemplateId(), item.count(), MailRefusal.ADENA_LIMIT);
            final UUID arrivedIn;
            if (stack.isPresent()) {
                jdbcClient.sql(DELETE_ITEM).param(item.id()).update();
                arrivedIn = stack.get();
            } else {
                require(
                        MOVE_FROM_MAIL,
                        jdbcClient
                                .sql(MOVE_FROM_MAIL)
                                .param("location", arrivals.location().name())
                                .param("locationSlot", arrivals.slot())
                                .param("ownerId", target.id())
                                .param("id", item.id())
                                .param("mailId", mailId)
                                .update());
                arrivals.movedIn(item.itemTemplateId(), item.id(), item.count());
                arrivedIn = item.id();
            }
            movements.add(
                    ItemRows.movement(target.type(), target.id(), item.itemTemplateId(), arrivedIn, item.count()));
        }
        return new ItemTransfer(movements, arrivals.rows());
    }

    @Override
    public List<ItemMovement> toMailOf(UUID fromMailId, UUID toMailId) {
        final List<ItemMovement> movements = new ArrayList<>();
        for (MailItem item : jdbcClient
                .sql(MOVE_TO_OTHER_MAIL)
                .param(toMailId)
                .param(fromMailId)
                .query((rs, rowNum) -> toMailItem(rs))
                .list()) {
            movements.add(
                    ItemRows.movement(HolderType.MAIL, fromMailId, item.itemTemplateId(), item.id(), -item.count()));
            movements.add(ItemRows.movement(HolderType.MAIL, toMailId, item.itemTemplateId(), item.id(), item.count()));
        }
        return movements;
    }

    @Override
    public ItemTransfer adena(Holder holder, long delta, ItemRowState online) throws ValueRefusal {
        return itemRows.adena(holder, delta, online, MailRefusal.ADENA_LIMIT);
    }

    @Override
    public List<CommittedItemRow> rows(List<UUID> itemIds) {
        return itemRows.rows(itemIds);
    }

    @Override
    public int liveItemsInMail(UUID mailId) {
        return jdbcClient
                .sql(COUNT_MAIL_ITEMS)
                .param(mailId)
                .query(Integer.class)
                .single();
    }

    @Override
    public List<ItemMovement> destroyInMail(UUID mailId) {
        return jdbcClient.sql(DELETE_MAIL_ITEMS).param(mailId).query((rs, rowNum) -> toMailItem(rs)).list().stream()
                .map(item ->
                        ItemRows.movement(HolderType.MAIL, mailId, item.itemTemplateId(), item.id(), -item.count()))
                .toList();
    }

    public List<ItemMovement> destroyOfTemplates(Collection<Integer> itemTemplateIds) {
        return jdbcClient
                .sql(DELETE_MAIL_ITEMS_OF_TEMPLATES)
                .param("templateIds", itemTemplateIds)
                .query((rs, rowNum) -> ItemRows.movement(
                        HolderType.MAIL,
                        rs.getObject("mail_id", UUID.class),
                        rs.getInt("item_template_id"),
                        rs.getObject("id", UUID.class),
                        -rs.getLong("count")))
                .list();
    }

    private List<MailItem> mailItems(UUID mailId) {
        return jdbcClient
                .sql(SELECT_MAIL_ITEMS_FOR_UPDATE)
                .param(mailId)
                .query((rs, rowNum) -> toMailItem(rs))
                .list();
    }

    private static Recipient toRecipient(ResultSet rs) throws SQLException {
        return Recipient.builder()
                .id(rs.getObject("id", UUID.class))
                .name(rs.getString("name"))
                .gm(AdminData.getInstance().isGm(rs.getInt("access_level")))
                .build();
    }

    private static MailItem toMailItem(ResultSet rs) throws SQLException {
        return MailItem.builder()
                .id(rs.getObject("id", UUID.class))
                .itemTemplateId(rs.getInt("item_template_id"))
                .count(rs.getLong("count"))
                .build();
    }

    private static ItemTemplate template(int itemTemplateId) {
        final ItemTemplate template = ItemData.getInstance().getTemplate(itemTemplateId);
        if (template == null) {
            throw new IllegalArgumentException("No item template " + itemTemplateId);
        }
        return template;
    }

    // An owner or location condition that fails throws, which rolls the value transaction back.
    private static void require(String sql, int updated) {
        if (updated != 1) {
            throw new JdbcUpdateAffectedIncorrectNumberOfRowsException(sql, 1, updated);
        }
    }

    @Builder(toBuilder = true)
    private record MailItem(UUID id, int itemTemplateId, long count) {}
}
