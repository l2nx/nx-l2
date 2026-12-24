/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import lombok.Builder;

/** What a grower has in the bag; the rewards are what a manor gives for crops. */
@Builder(toBuilder = true)
public record HeldHarvest(long adena, long seeds, long crops, long rewards) {}
