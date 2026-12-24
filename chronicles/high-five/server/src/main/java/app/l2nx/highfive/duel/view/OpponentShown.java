/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.duel.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.view.CreatureVitals;
import app.l2nx.highfive.world.view.VitalsView;
import lombok.Builder;

/** How somebody of the other side stands. */
@Builder(toBuilder = true)
public record OpponentShown(int handle, String name, int classId, int level, VitalsView vitals) implements ViewEvent {
    public static OpponentShown of(Player opponent) {
        return builder()
                .handle(opponent.getObjectId())
                .name(opponent.getName())
                .classId(opponent.getPlayerClass().getId())
                .level(opponent.getLevel())
                .vitals(new CreatureVitals(opponent))
                .build();
    }
}
