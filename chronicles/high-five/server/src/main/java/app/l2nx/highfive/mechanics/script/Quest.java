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
package app.l2nx.highfive.mechanics.script;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import lombok.Getter;

/** What the log of the client and the list of an NPC know of a quest, and the items that leave the player with its end. */
public class Quest {
    private static final Items ITEMS = new Items();

    @Getter
    private final int id;

    @Getter
    private final String name;

    private final int titledAs;

    /** {@code null} for a quest without items. */
    @Getter
    private int[] registeredItemIds;

    public Quest(int questId, String name) {
        this(questId, name, questId);
    }

    /** @param titledAs the quest whose title the client shows instead, see {@link #getNpcStringId} */
    public Quest(int questId, String name, int titledAs) {
        id = questId;
        this.name = name;
        this.titledAs = titledAs;
    }

    /** The number of the title in the texts of the client. */
    public int getNpcStringId() {
        return titledAs > 10000 ? titledAs - 5000 : titledAs;
    }

    public QuestState newQuestState(Player player) {
        return new QuestState(this, player, State.CREATED);
    }

    /** @return {@code null} when the player has none and {@code initIfNone} is {@code false} */
    public QuestState getQuestState(Player player, boolean initIfNone) {
        final QuestState state = player.getQuestState(name);
        return (state == null) && initIfNone ? newQuestState(player) : state;
    }

    public void registerQuestItems(int... itemIds) {
        registeredItemIds = itemIds;
    }

    public void removeRegisteredQuestItems(Player player) {
        if (registeredItemIds != null) {
            ITEMS.takeAll(player, registeredItemIds);
        }
    }
}
