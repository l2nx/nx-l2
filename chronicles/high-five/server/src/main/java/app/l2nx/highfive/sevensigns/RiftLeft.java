/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.sevensigns;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldFact;

/** Told once the player is out of the rift: back in the waiting room, gone elsewhere, or no member of its party any more. */
public record RiftLeft(Player player) implements WorldFact {}
