/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

/** A number a quest keeps for a player beside the step, until the quest ends. */
public record QuestCounter(String name) {
    public static QuestCounter named(String name) {
        return new QuestCounter(name);
    }
}
