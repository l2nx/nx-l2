/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.ObjectPlace;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.view.CreatureActivity;
import app.l2nx.highfive.entity.actor.view.CreatureSpeed;
import app.l2nx.highfive.entity.actor.view.CreatureVitals;
import app.l2nx.highfive.entity.actor.view.NpcLooks;
import app.l2nx.highfive.world.view.ActivityView;
import app.l2nx.highfive.world.view.NpcLooksView;
import app.l2nx.highfive.world.view.PlaceView;
import app.l2nx.highfive.world.view.SpeedView;
import app.l2nx.highfive.world.view.VitalsView;
import lombok.Builder;

/**
 * An NPC, a monster or a trap as it is now, for its first sight and for every change.
 *
 * @param attackable a click of the viewer attacks it: viewers with another answer get an event of their own
 */
@Builder(toBuilder = true)
public record NpcShown(
        int handle,
        boolean attackable,
        PlaceView place,
        SpeedView speed,
        VitalsView vitals,
        NpcLooksView looks,
        ActivityView activity)
        implements ViewEvent {
    public static NpcShown of(Npc npc, boolean attackable) {
        return builder()
                .handle(npc.getObjectId())
                .attackable(attackable)
                .place(new ObjectPlace(npc))
                .speed(new CreatureSpeed(npc))
                .vitals(new CreatureVitals(npc))
                .looks(new NpcLooks(npc))
                .activity(new CreatureActivity(npc))
                .build();
    }
}
