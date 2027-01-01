/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import app.l2nx.highfive.partition.WorldFact;

/** Its enemies are out, its towers and its guards stand. */
public record CastleSiegeBegan(int castleId) implements WorldFact {}
