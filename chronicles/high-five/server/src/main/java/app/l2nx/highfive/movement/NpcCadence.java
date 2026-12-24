/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import java.time.Duration;

/** The time between two steps of the NPCs, for whoever keeps pace with them. */
public interface NpcCadence {
    Duration npcCadence();
}
