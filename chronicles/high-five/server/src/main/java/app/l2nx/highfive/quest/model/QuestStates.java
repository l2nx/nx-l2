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
package app.l2nx.highfive.quest.model;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.quest.repository.CharacterQuestVariable;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import lombok.Getter;
import lombok.Setter;

/** How far a character is in its quests, by quest name. */
// TODO: hold the progress itself once no script reads a QuestState (#384).
@Getter
public final class QuestStates {
    public static final ComponentKey<QuestStates> KEY = ComponentKey.of(QuestStates.class);

    private final Map<String, QuestState> byQuest = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

    /** The quests that learn of the character's death. */
    private final Set<String> askingOfDeath = new LinkedHashSet<>();

    /** The rows no state stands for: all of them until the log is opened, then those of quests no script holds. */
    @Setter
    private List<CharacterQuestVariable> rowsWithoutState;

    /** Whether the states were made from the rows; until then a save writes the rows as they were read. */
    @Setter
    private boolean open;

    public QuestStates(List<CharacterQuestVariable> storedRows) {
        rowsWithoutState = storedRows;
    }
}
