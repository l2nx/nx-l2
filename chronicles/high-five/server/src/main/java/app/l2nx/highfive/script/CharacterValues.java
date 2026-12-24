/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.script.model.ScriptValues;
import app.l2nx.highfive.script.repository.CharacterScriptValue;
import app.l2nx.highfive.script.repository.CharacterScriptValueTable;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Brings what {@link CharacterValue} has kept into the game with the character. */
@Component
@RequiredArgsConstructor
public class CharacterValues implements PlayerLifecycle {
    private final CharacterScriptValueTable table;

    @Override
    public void loaded(Player player, SavedRows saved) {
        ScriptValues.KEY.attach(
                player,
                new ScriptValues(saved.of(table).stream()
                        .collect(Collectors.toMap(CharacterScriptValue::name, CharacterScriptValue::value))));
    }
}
