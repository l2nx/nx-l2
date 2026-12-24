/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.dragonslayer;

import lombok.Builder;

/**
 * What differs between the quests of the slayer of a dragon.
 *
 * @param entryStone without it the quest is not given
 * @param necklace the kill of the dragon turns it into the proof
 */
@Builder(toBuilder = true)
public record DragonSlayer(
        int questId,
        int npc,
        int dragon,
        int entryStone,
        int necklace,
        int proof,
        int circlet,
        long adena,
        long experience,
        int skillPoints) {}
