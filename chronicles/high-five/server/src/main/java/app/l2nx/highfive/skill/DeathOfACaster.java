/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import app.l2nx.highfive.world.combat.CreatureDied;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** The dead cast nothing: ended before the items drop and the effects are taken. */
@Component
class DeathOfACaster {
    @EventListener
    void on(CreatureDied death) {
        Casts.breakOff(death.creature());
    }
}
