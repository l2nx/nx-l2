/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.ObjectPlace;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.view.CreatureActivity;
import app.l2nx.highfive.entity.actor.view.CreatureSpeed;
import app.l2nx.highfive.entity.actor.view.CreatureVitals;
import app.l2nx.highfive.entity.actor.view.SummonLooks;
import app.l2nx.highfive.world.view.ActivityView;
import app.l2nx.highfive.world.view.HealthView;
import app.l2nx.highfive.world.view.NpcLooksView;
import app.l2nx.highfive.world.view.PlaceView;
import app.l2nx.highfive.world.view.SpeedView;
import lombok.Builder;

/**
 * A pet or a servitor as everybody but its owner sees it.
 *
 * @param attackable a click of the viewer attacks it: viewers with another answer get an event of their own
 * @param appears the client has not had it in view, against a change of one it shows
 */
@Builder
public record SummonShown(
        int handle,
        boolean attackable,
        boolean appears,
        PlaceView place,
        SpeedView speed,
        HealthView health,
        NpcLooksView looks,
        ActivityView activity)
        implements ViewEvent {
    public static SummonShown of(Summon summon, boolean attackable, boolean appears) {
        return builder()
                .handle(summon.getObjectId())
                .attackable(attackable)
                .appears(appears)
                .place(new ObjectPlace(summon))
                .speed(new CreatureSpeed(summon))
                .health(new CreatureVitals(summon))
                .looks(new SummonLooks(summon))
                .activity(new CreatureActivity(summon))
                .build();
    }
}
