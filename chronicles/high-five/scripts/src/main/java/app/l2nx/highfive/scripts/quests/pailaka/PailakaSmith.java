/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.quests.pailaka;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Enhances the weapon of a quest, and replaces it at the stage it had when the player has lost it. */
@Component
@RequiredArgsConstructor
public class PailakaSmith {
    public static final int NOT_ENHANCED = 0;
    public static final int ENHANCED_ONCE = 1;
    public static final int ENHANCED_TWICE = 2;

    private static final QuestCounter STAGE = QuestCounter.named("weaponStage");

    private final Items items;

    /** How a visit to the smith has ended. */
    public enum Visit {
        NO_WEAPON,
        FIRST_SCROLL_MISSING,
        ENHANCED,
        SECOND_SCROLL_MISSING,
        COMPLETED,
        NOTHING_LEFT_TO_DO
    }

    /** @return how often the weapon has been enhanced */
    public int stageOf(Player player, QuestProgress progress, PailakaWeapon weapon) {
        // A quest begun before the stage was counted has only the weapon to tell it.
        if (items.has(player, weapon.complete())) {
            return ENHANCED_TWICE;
        }
        return items.has(player, weapon.enhanced()) ? ENHANCED_ONCE : progress.get(STAGE);
    }

    /** For the NPC who hands the weapon out: one that is enhanced already comes back from the smith. */
    public void replacePlain(Player player, QuestProgress progress, PailakaWeapon weapon) {
        if (stageOf(player, progress, weapon) == NOT_ENHANCED) {
            replace(player, weapon.plain());
        }
    }

    public Visit visit(Player player, QuestProgress progress, PailakaWeapon weapon) {
        return switch (stageOf(player, progress, weapon)) {
            case NOT_ENHANCED -> enhance(player, progress, weapon);
            case ENHANCED_ONCE -> complete(player, progress, weapon);
            default -> {
                replace(player, weapon.complete());
                yield Visit.NOTHING_LEFT_TO_DO;
            }
        };
    }

    private Visit enhance(Player player, QuestProgress progress, PailakaWeapon weapon) {
        if (!items.has(player, weapon.plain())) {
            return Visit.NO_WEAPON;
        }
        if (!items.has(player, weapon.firstScroll())) {
            return Visit.FIRST_SCROLL_MISSING;
        }

        progress.set(STAGE, ENHANCED_ONCE);
        items.takeAll(player, weapon.plain(), weapon.firstScroll());
        items.give(player, weapon.enhanced(), 1);
        return Visit.ENHANCED;
    }

    private Visit complete(Player player, QuestProgress progress, PailakaWeapon weapon) {
        if (!items.has(player, weapon.secondScroll())) {
            replace(player, weapon.enhanced());
            return Visit.SECOND_SCROLL_MISSING;
        }

        progress.set(STAGE, ENHANCED_TWICE);
        items.takeAll(player, weapon.enhanced(), weapon.secondScroll());
        items.give(player, weapon.complete(), 1);
        return Visit.COMPLETED;
    }

    private void replace(Player player, int weapon) {
        if (!items.owns(player, weapon)) {
            items.give(player, weapon, 1);
        }
    }
}
