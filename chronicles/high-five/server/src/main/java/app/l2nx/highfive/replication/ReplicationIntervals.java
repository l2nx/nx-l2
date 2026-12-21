/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication;

import java.time.Duration;
import lombok.Builder;

/** The shortest time between two sends of one creature: its appearance is the largest packet and goes less often. */
@Builder(toBuilder = true)
public record ReplicationIntervals(Duration state, Duration appearance) {}
