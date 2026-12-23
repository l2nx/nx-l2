/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

import lombok.Builder;

/**
 * What a character has who only augments weapons, takes the augmentations off and enchants one skill.
 *
 * @param augmented how many of the weapons are
 * @param skillLevel as the client sees it: a hundred for the route and the step on it, or the plain level
 */
@Builder(toBuilder = true)
public record SmithBench(
        int augmented,
        long lifeStones,
        long gemstones,
        int skillLevel,
        long books,
        long untrainBooks,
        long sp,
        long adena) {}
