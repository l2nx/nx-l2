/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.autoplay.repository;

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
        final AutoUseSettingsHolder held = player.getAutoUseSettings();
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
