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
