/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.repository;

import app.l2nx.highfive.character.StoredCharacterSlot;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.CharacterSubclassRepository;
import app.l2nx.highfive.repository.character.model.CharacterSlotRow;
import app.l2nx.highfive.repository.item.ItemRepository;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class CharacterSlots {
    private final CharacterRepository characters;
    private final CharacterSubclassRepository subclasses;
    private final ItemRepository items;

    public List<StoredCharacterSlot> findByAccount(UUID accountId) {
        return characters.findSlotsByAccount(accountId).stream().map(this::read).toList();
    }

    private StoredCharacterSlot read(CharacterSlotRow row) {
        final UUID characterId = row.id();
        return StoredCharacterSlot.builder()
                .character(row)
                .paperdoll(items.findOwned(characterId, Set.of(ItemLocation.PAPERDOLL)))
                .activeSubclass(
                        row.baseClassId() == row.classId()
                                ? null
                                : subclasses.findAllByCharacterId(characterId).stream()
                                        .filter(subclass -> subclass.classId() == row.classId())
                                        .findFirst()
                                        .orElse(null))
                .build();
    }
}
