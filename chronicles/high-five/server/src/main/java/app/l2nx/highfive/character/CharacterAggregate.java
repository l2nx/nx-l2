/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import app.l2nx.engine.core.persistence.aggregate.Aggregate;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.highfive.character.repository.ItemsPart;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.friend.FriendRowsOwner;
import app.l2nx.highfive.item.ItemRowsOwner;
import app.l2nx.highfive.repository.character.model.CharacterItemReuse;
import app.l2nx.highfive.repository.character.model.CharacterShortcut;
import app.l2nx.highfive.repository.item.model.ItemEntity;
import app.l2nx.highfive.repository.social.model.CharacterRelation;
import app.l2nx.highfive.repository.social.model.RelationType;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.Builder;

/**
 * @param player the player whose memory the parts read, so a late logout of an older player of the same character
 *     leaves the aggregate of a newer one alone
 */
@Builder(toBuilder = true)
public record CharacterAggregate(UUID id, Player player, List<AggregatePart<?, ?>> parts)
        implements Aggregate, ItemRowsOwner, FriendRowsOwner {
    public static final String TYPE = "character";
    public static final String RELATIONS = "character_relations";
    public static final String SHORTCUTS = "character_shortcuts";
    public static final String ITEM_REUSES = "character_item_reuse_saves";

    public CharacterAggregate {
        parts = List.copyOf(parts);
    }

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public void itemsCommittedElsewhere(Map<UUID, ItemEntity> written, Set<UUID> removed) {
        items().committedElsewhere(written, removed);
        if (!removed.isEmpty()) {
            // ON DELETE CASCADE: the rows that point to an item go with its row.
            shortcuts()
                    .deletedElsewhere(shortcut -> (shortcut.itemId() != null) && removed.contains(shortcut.itemId()));
            itemReuses().deletedElsewhere(reuse -> removed.contains(reuse.id().itemId()));
        }
    }

    @Override
    public void friendRowDeleted(UUID friendId) {
        relations()
                .committedElsewhere(
                        Map.of(),
                        List.of(CharacterRelation.Key.builder()
                                .characterId(id)
                                .targetCharacterId(friendId)
                                .relation(RelationType.FRIEND)
                                .build()));
    }

    /** The items part, which a value transaction tells the rows it committed. */
    @SuppressWarnings("unchecked")
    public AggregatePart<UUID, ItemEntity> items() {
        return (AggregatePart<UUID, ItemEntity>) part(ItemsPart.TABLE);
    }

    @SuppressWarnings("unchecked")
    private AggregatePart<CharacterRelation.Key, CharacterRelation> relations() {
        return (AggregatePart<CharacterRelation.Key, CharacterRelation>) part(RELATIONS);
    }

    @SuppressWarnings("unchecked")
    private AggregatePart<CharacterShortcut.Key, CharacterShortcut> shortcuts() {
        return (AggregatePart<CharacterShortcut.Key, CharacterShortcut>) part(SHORTCUTS);
    }

    @SuppressWarnings("unchecked")
    private AggregatePart<CharacterItemReuse.Key, CharacterItemReuse> itemReuses() {
        return (AggregatePart<CharacterItemReuse.Key, CharacterItemReuse>) part(ITEM_REUSES);
    }

    // The parts list is untyped; a table has one part, of its row type.
    private AggregatePart<?, ?> part(String table) {
        return parts.stream()
                .filter(part -> part.table().equals(table))
                .findFirst()
                .orElseThrow();
    }
}
