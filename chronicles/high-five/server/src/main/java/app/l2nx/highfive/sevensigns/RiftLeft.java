/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.sevensigns;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldFact;

/** Told once the player has been brought back to the waiting room. */
public record RiftLeft(Player player) implements WorldFact {}
