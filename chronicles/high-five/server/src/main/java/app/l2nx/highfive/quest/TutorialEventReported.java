/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldFact;
import app.l2nx.highfive.quest.view.TutorialEventsAwaited;
import lombok.Builder;

/**
 * The client has noticed one of the events it was asked for by {@link TutorialEventsAwaited}.
 *
 * @param event the client names it, so it may be one nobody has asked for
 */
@Builder(toBuilder = true)
public record TutorialEventReported(Player player, int event) implements WorldFact {}
