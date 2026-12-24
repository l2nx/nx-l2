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
package app.l2nx.highfive.autoplay.repository;

import app.l2nx.highfive.autoplay.AutoPlayChoices;
import app.l2nx.highfive.autoplay.model.AutoUseKind;
import app.l2nx.highfive.entity.PlayerTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.AutoUseSettingsHolder;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AutoUseTable implements PlayerTable<CharacterAutoUse.Key, CharacterAutoUse> {
    private final CharacterAutoUseRepository uses;

    @Override
    public String name() {
        return "character_auto_uses";
    }

    @Override
    public List<CharacterAutoUse> read(Collection<UUID> characterIds) {
        return uses.findAllByCharacterIds(characterIds);
    }

    @Override
    public UUID characterOf(CharacterAutoUse row) {
        return row.id().characterId();
    }

    @Override
    public CharacterAutoUse.Key key(CharacterAutoUse row) {
        return row.id();
    }

    @Override
    public List<CharacterAutoUse> rows(Player player) {
        final AutoUseSettingsHolder held = AutoPlayChoices.useOf(player);
        if (held.isEmpty()) {
            return List.of();
        }
        final UUID characterId = player.getCharacterId();
        final List<CharacterAutoUse> rows = new ArrayList<>();
        add(rows, characterId, AutoUseKind.ACTION, held.getAutoActions());
        add(rows, characterId, AutoUseKind.BUFF, held.getAutoBuffs());
        add(rows, characterId, AutoUseKind.SKILL, held.getAutoSkills());
        add(rows, characterId, AutoUseKind.SUPPLY_ITEM, held.getAutoSupplyItems());
        if (held.getAutoPotionItem() > 0) {
            add(rows, characterId, AutoUseKind.POTION_ITEM, IntList.of(held.getAutoPotionItem()));
        }
        return rows;
    }

    private static void add(List<CharacterAutoUse> rows, UUID characterId, AutoUseKind kind, IntList targetIds) {
        for (int position = 0; position < targetIds.size(); position++) {
            rows.add(new CharacterAutoUse(
                    new CharacterAutoUse.Key(characterId, kind, targetIds.getInt(position)), position));
        }
    }
}
