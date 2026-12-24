/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.specialbait;

import lombok.Builder;

/**
 * What makes the quest of one fisherman differ from the others: the course is the same, {@link SpecialBaitCourse}.
 *
 * @param collectPage while ingredients are missing
 * @param returnPage when all are there; it holds the {@code handOverLink}
 * @param notEnoughPage in answer to that link, when the player does not have them after all
 */
@Builder(toBuilder = true)
public record SpecialBait(
        int questId,
        int fisherman,
        int minLevel,
        int monster,
        int ingredient,
        int lure,
        String offerPage,
        String tooLowPage,
        String acceptPage,
        String collectPage,
        String returnPage,
        String handOverLink,
        String notEnoughPage,
        String rewardPage) {}
