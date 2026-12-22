/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

/** The client draws the player's attention to a quest that came to a new step. */
@Builder(toBuilder = true)
public record QuestMarked(int questId, int step) implements ViewEvent {}
