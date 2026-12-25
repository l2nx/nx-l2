/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.hellbound;

import app.l2nx.highfive.partition.WorldFact;

/** @param before 0 while the island was locked */
public record HellboundLevelChanged(int before, int now) implements WorldFact {}
