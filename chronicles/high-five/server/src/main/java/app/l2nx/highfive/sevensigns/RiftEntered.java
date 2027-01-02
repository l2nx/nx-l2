/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.sevensigns;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldFact;

/** Told of each member of the party, just before they are brought into the first room of the dimensional rift. */
public record RiftEntered(Player player) implements WorldFact {}
