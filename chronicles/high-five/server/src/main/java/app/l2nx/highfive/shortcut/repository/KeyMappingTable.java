/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut.repository;

import app.l2nx.highfive.entity.PlayerTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.shortcut.model.StoredKeyMappings;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class KeyMappingTable implements PlayerTable<CharacterKeyMapping.Key, CharacterKeyMapping> {
    private final CharacterKeyMappingRepository keyMappings;

    @Override
    public String name() {
        return "character_key_mappings";
    }

    @Override
    public List<CharacterKeyMapping> read(Collection<UUID> characterIds) {
        return keyMappings.findAllByCharacterIds(characterIds);
    }

    @Override
    public UUID characterOf(CharacterKeyMapping row) {
        return row.id().characterId();
    }

    @Override
    public CharacterKeyMapping.Key key(CharacterKeyMapping row) {
        return row.id();
    }

    @Override
    public List<CharacterKeyMapping> rows(Player player) {
        return StoredKeyMappings.KEY.require(player).getByClientFormat().entrySet().stream()
                .map(mapping -> new CharacterKeyMapping(
                        new CharacterKeyMapping.Key(player.getCharacterId(), mapping.getKey()), mapping.getValue()))
                .toList();
    }
}
