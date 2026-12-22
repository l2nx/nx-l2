/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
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
