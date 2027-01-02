/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldFact;
import lombok.Builder;

/**
 * The player has clicked a link the open page of the tutorial window offers.
 *
 * @param link as the page writes it: {@code link tutorial_close_7} or {@code 26}
 */
@Builder(toBuilder = true)
public record TutorialLinkFollowed(Player player, String link) implements WorldFact {}
