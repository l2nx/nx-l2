/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.ObjectPlace;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.view.CreatureActivity;
import app.l2nx.highfive.entity.actor.view.CreatureCombatStats;
import app.l2nx.highfive.entity.actor.view.CreatureSpeed;
import app.l2nx.highfive.entity.actor.view.CreatureVitals;
import app.l2nx.highfive.entity.actor.view.SummonLooks;
import app.l2nx.highfive.entity.actor.view.SummonState;
import app.l2nx.highfive.world.view.ActivityView;
import app.l2nx.highfive.world.view.CombatStatsView;
import app.l2nx.highfive.world.view.NpcLooksView;
import app.l2nx.highfive.world.view.PlaceView;
import app.l2nx.highfive.world.view.SpeedView;
import app.l2nx.highfive.world.view.SummonStateView;
import app.l2nx.highfive.world.view.VitalsView;
import lombok.Builder;

/**
 * A pet or a servitor with its window, for its owner.
 *
 * @param pet against a servitor
 * @param appears as in {@link SummonShown}
 */
@Builder
public record OwnSummonShown(
        int handle,
        boolean pet,
        boolean appears,
        PlaceView place,
        SpeedView speed,
        VitalsView vitals,
        NpcLooksView looks,
        ActivityView activity,
        CombatStatsView combatStats,
        SummonStateView state)
        implements ViewEvent {
    public static OwnSummonShown of(Summon summon, boolean appears) {
        return builder()
                .handle(summon.getObjectId())
                .pet(summon.isPet())
                .appears(appears)
                .place(new ObjectPlace(summon))
                .speed(new CreatureSpeed(summon))
                .vitals(new CreatureVitals(summon))
                .looks(new SummonLooks(summon))
                .activity(new CreatureActivity(summon))
                .combatStats(new CreatureCombatStats(summon))
                .state(new SummonState(summon))
                .build();
    }
}
