/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script.repository;

import app.l2nx.highfive.entity.PlayerTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.script.model.ScriptValues;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CharacterScriptValueTable implements PlayerTable<CharacterScriptValue.Key, CharacterScriptValue> {
    private final CharacterScriptValueRepository values;

    @Override
    public String name() {
        return "character_script_values";
    }

    @Override
    public List<CharacterScriptValue> read(Collection<UUID> characterIds) {
        return values.findAllByCharacterIds(characterIds);
    }

    @Override
    public UUID characterOf(CharacterScriptValue row) {
        return row.id().characterId();
    }

    @Override
    public CharacterScriptValue.Key key(CharacterScriptValue row) {
        return row.id();
    }

    @Override
    public List<CharacterScriptValue> rows(Player player) {
        return ScriptValues.KEY.require(player).byName().entrySet().stream()
                .map(value -> CharacterScriptValue.of(player.getCharacterId(), value.getKey(), value.getValue()))
                .toList();
    }

    @Override
    public Object state(Player player) {
        return ScriptValues.KEY.require(player);
    }
}
