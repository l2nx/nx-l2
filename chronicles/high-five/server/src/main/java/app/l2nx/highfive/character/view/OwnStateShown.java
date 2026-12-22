/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.ObjectPlace;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.view.CreatureCombatStats;
import app.l2nx.highfive.entity.actor.view.CreatureSpeed;
import app.l2nx.highfive.entity.actor.view.CreatureVitals;
import app.l2nx.highfive.entity.actor.view.PlayerClan;
import app.l2nx.highfive.entity.actor.view.PlayerEquipment;
import app.l2nx.highfive.entity.actor.view.PlayerIdentity;
import app.l2nx.highfive.entity.actor.view.PlayerLooks;
import app.l2nx.highfive.entity.actor.view.PlayerProgress;
import app.l2nx.highfive.entity.actor.view.PlayerStanding;
import app.l2nx.highfive.world.view.ClanView;
import app.l2nx.highfive.world.view.CombatStatsView;
import app.l2nx.highfive.world.view.EquipmentView;
import app.l2nx.highfive.world.view.IdentityView;
import app.l2nx.highfive.world.view.LooksView;
import app.l2nx.highfive.world.view.PlaceView;
import app.l2nx.highfive.world.view.ProgressView;
import app.l2nx.highfive.world.view.SpeedView;
import app.l2nx.highfive.world.view.StandingView;
import app.l2nx.highfive.world.view.VitalsView;
import lombok.Builder;

/**
 * Everything a player sees of its own character, whichever part of it changed. For that player alone.
 *
 * @param invisible to the others; its own client draws it as hidden
 */
@Builder(toBuilder = true)
public record OwnStateShown(
        int handle,
        PlaceView place,
        VitalsView vitals,
        SpeedView speed,
        IdentityView identity,
        LooksView looks,
        EquipmentView equipment,
        StandingView standing,
        ClanView clan,
        CombatStatsView combatStats,
        ProgressView progress,
        boolean invisible)
        implements ViewEvent {
    public static OwnStateShown of(Player player) {
        return builder()
                .handle(player.getObjectId())
                .place(new ObjectPlace(player))
                .vitals(new CreatureVitals(player))
                .speed(new CreatureSpeed(player))
                .identity(new PlayerIdentity(player))
                .looks(new PlayerLooks(player))
                .equipment(new PlayerEquipment(player))
                .standing(new PlayerStanding(player))
                .clan(new PlayerClan(player))
                .combatStats(new CreatureCombatStats(player))
                .progress(new PlayerProgress(player))
                .invisible(player.isInvisible())
                .build();
    }
}
