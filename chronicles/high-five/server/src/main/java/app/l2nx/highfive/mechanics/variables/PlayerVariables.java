/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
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
package app.l2nx.highfive.mechanics.variables;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.model.CharacterVariable;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The variables of a loaded character, kept in memory; the character's write-behind saves them.
 * @author UnAfraid, Mobius
 */
@SingleWriter
public class PlayerVariables extends Variables {

    public static final String RESTORE_LOCATION = "RESTORE_LOCATION";
    public static final String UI_KEY_MAPPING = "UI_KEY_MAPPING";
    public static final String AUTO_USE_SETTINGS = "AUTO_USE_SETTINGS";
    public static final String AUTO_USE_ACTIONS = "AUTO_USE_ACTIONS";
    public static final String AUTO_USE_BUFFS = "AUTO_USE_BUFFS";
    public static final String AUTO_USE_SKILLS = "AUTO_USE_SKILLS";
    public static final String AUTO_USE_ITEMS = "AUTO_USE_ITEMS";
    public static final String AUTO_USE_POTION = "AUTO_USE_POTION";

    private final UUID characterId;

    public PlayerVariables(UUID characterId, Map<String, String> stored) {
        WorldPartition.assertOwner();
        this.characterId = characterId;
        stored.forEach(this::load);
    }

    public List<CharacterVariable> rows() {
        WorldPartition.assertOwner();
        return allValues().entrySet().stream()
                .map(variable -> CharacterVariable.builder()
                        .id(new CharacterVariable.Key(characterId, variable.getKey()))
                        .content(contentOf(variable.getValue()))
                        .build())
                // An empty value has no row: the column refuses an empty string.
                .filter(variable -> variable.content() != null)
                .toList();
    }
}
