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
package app.l2nx.highfive.inventory;

import app.l2nx.highfive.inventory.view.StorageLimitsShown;
import app.l2nx.highfive.skill.SkillTaught;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** The skills that make the bag, the warehouse, the stores and the recipe books larger. */
@Component
class StorageSkills {
    private static final int FIRST = 1368;
    private static final int LAST = 1372;

    @EventListener
    void on(SkillTaught taught) {
        final int skillId = taught.skill().getId();
        if (skillId >= FIRST && skillId <= LAST) {
            taught.player().tell(StorageLimitsShown.of(taught.player()));
        }
    }
}
