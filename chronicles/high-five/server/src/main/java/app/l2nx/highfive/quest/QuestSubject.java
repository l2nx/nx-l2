/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

/** The one character or item a quest means for a player, until the quest ends: which lord's confidant, which of two flutes. */
public record QuestSubject(String name) {
    public static QuestSubject named(String name) {
        return new QuestSubject(name);
    }
}
