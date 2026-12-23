/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.henna.repository;

import app.l2nx.highfive.entity.PlayerTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.henna.model.DrawnHennas;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class HennaTable implements PlayerTable<CharacterHenna.Key, CharacterHenna> {
    private final CharacterHennaRepository hennas;

    @Override
    public String name() {
        return "character_hennas";
    }

    @Override
    public List<CharacterHenna> read(Collection<UUID> characterIds) {
        return hennas.findAllByCharacterIds(characterIds);
    }

    @Override
    public UUID characterOf(CharacterHenna row) {
        return row.id().characterId();
    }

    @Override
    public CharacterHenna.Key key(CharacterHenna row) {
        return row.id();
    }

    @Override
    public List<CharacterHenna> rows(Player player) {
        final List<CharacterHenna> rows = new ArrayList<>();
        DrawnHennas.KEY.require(player).getByClass().forEach((classIndex, slots) -> {
            for (int i = 0; i < slots.length; i++) {
                if (slots[i] != 0) {
                    rows.add(CharacterHenna.builder()
                            .id(CharacterHenna.Key.builder()
                                    .characterId(player.getCharacterId())
                                    .classIndex(classIndex)
                                    .slot(i + 1)
                                    .build())
                            .hennaId(slots[i])
                            .build());
                }
            }
        });
        return rows;
    }
}
