/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.bot.observation;

import lombok.Builder;

/** @param level 0 for a character that carries less than half of what it can, 4 for one that cannot take a step */
@Builder(toBuilder = true)
public record WeightPenaltyShown(int level) implements Observation {}
