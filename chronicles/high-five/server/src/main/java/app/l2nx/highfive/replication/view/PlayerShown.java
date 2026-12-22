/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.ObjectPlace;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Decoy;
import app.l2nx.highfive.entity.actor.view.CreatureSpeed;
import app.l2nx.highfive.entity.actor.view.CreatureVitals;
import app.l2nx.highfive.entity.actor.view.FakePlayer;
import app.l2nx.highfive.entity.actor.view.PlayerActivity;
import app.l2nx.highfive.entity.actor.view.PlayerClan;
import app.l2nx.highfive.entity.actor.view.PlayerEquipment;
import app.l2nx.highfive.entity.actor.view.PlayerHealth;
import app.l2nx.highfive.entity.actor.view.PlayerIdentity;
import app.l2nx.highfive.entity.actor.view.PlayerLooks;
import app.l2nx.highfive.entity.actor.view.PlayerPlace;
import app.l2nx.highfive.entity.actor.view.PlayerStanding;
import app.l2nx.highfive.world.view.ClanView;
import app.l2nx.highfive.world.view.EquipmentView;
import app.l2nx.highfive.world.view.HealthView;
import app.l2nx.highfive.world.view.IdentityView;
import app.l2nx.highfive.world.view.LooksView;
import app.l2nx.highfive.world.view.PlaceView;
import app.l2nx.highfive.world.view.PlayerActivityView;
import app.l2nx.highfive.world.view.SpeedView;
import app.l2nx.highfive.world.view.StandingView;
import lombok.Builder;

/**
 * Another player, or its decoy, as it is now, for its first sight and for every change.
 *
 * @param original the handle of the player whose decoy it is, {@code null} for a player
 * @param health the shares only: the numbers of a stranger are a secret
 * @param invisible only game masters have it in view, and see that nobody else does
 */
@Builder(toBuilder = true)
public record PlayerShown(
        int handle,
        Integer original,
        PlaceView place,
        HealthView health,
        SpeedView speed,
        IdentityView identity,
        LooksView looks,
        EquipmentView equipment,
        StandingView standing,
        ClanView clan,
        PlayerActivityView activity,
        boolean invisible)
        implements ViewEvent {
    public static PlayerShown of(Player player) {
        return looksOf(player)
                .handle(player.getObjectId())
                .place(new PlayerPlace(player))
                .invisible(player.isInvisible())
                .build();
    }

    public static PlayerShown of(Decoy decoy) {
        final Player original = decoy.controller();
        return looksOf(original)
                .handle(decoy.getObjectId())
                .original(original.getObjectId())
                .place(new ObjectPlace(decoy))
                .build();
    }

    /** Of an NPC that is drawn as a player. */
    public static PlayerShown of(Npc npc) {
        final FakePlayer looks = new FakePlayer(npc);
        return builder()
                .handle(npc.getObjectId())
                .place(new ObjectPlace(npc))
                .health(new CreatureVitals(npc))
                .speed(new CreatureSpeed(npc))
                .identity(looks)
                .looks(looks)
                .equipment(looks)
                .standing(looks)
                .clan(looks)
                .activity(looks)
                .invisible(npc.isInvisible())
                .build();
    }

    private static PlayerShownBuilder looksOf(Player player) {
        return builder()
                .health(new PlayerHealth(player))
                .speed(new CreatureSpeed(player))
                .identity(new PlayerIdentity(player))
                .looks(new PlayerLooks(player))
                .equipment(new PlayerEquipment(player))
                .standing(new PlayerStanding(player))
                .clan(new PlayerClan(player))
                .activity(new PlayerActivity(player));
    }
}
