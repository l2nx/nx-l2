/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.dragonjewel;

import lombok.Builder;

/**
 * What differs between the quests for the jewel of a dragon.
 *
 * @param entryStone without it the quest is not given
 */
@Builder(toBuilder = true)
public record DragonJewel(
        int questId,
        int npc,
        int minLevel,
        int dragon,
        int entryStone,
        int emptyCrystal,
        int filledCrystal,
        int jewel) {}
