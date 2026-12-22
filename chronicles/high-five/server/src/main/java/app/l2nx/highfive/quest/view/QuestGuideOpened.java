/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** The client's own list of quests for the level of the player. */
public record QuestGuideOpened() implements ViewEvent {
    public static final QuestGuideOpened INSTANCE = new QuestGuideOpened();
}
