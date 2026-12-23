/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests;

import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.script.CalledNpc;
import app.l2nx.highfive.script.ScriptState;
import java.lang.reflect.Field;

/** For a quest that is a mock with real handlers: no constructor has run, so its fields are empty. */
public final class QuestFields {
    private QuestFields() {}

    public static void fill(Quest quest, Class<? extends Quest> type) {
        try {
            for (Field field : type.getDeclaredFields()) {
                field.setAccessible(true);
                if (field.getType() == CalledNpc.class) {
                    field.set(quest, new CalledNpc());
                } else if (field.getType() == ScriptState.class) {
                    field.set(quest, ScriptState.of(CalledNpc.class, CalledNpc::new));
                }
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }
}
