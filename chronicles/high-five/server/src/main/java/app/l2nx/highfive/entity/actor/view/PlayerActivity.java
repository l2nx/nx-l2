/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.view;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.movement.SitAnimation;
import app.l2nx.highfive.party.PartyMatchingRooms;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.world.view.PlayerActivityView;

public record PlayerActivity(Player player) implements PlayerActivityView {
    @Override
    public boolean inCombat() {
        return player.isInCombat();
    }

    @Override
    public boolean seated() {
        return SitAnimation.looksSeated(player);
    }

    @Override
    public PrivateStoreType privateStore() {
        return PrivateStores.kindOf(player);
    }

    @Override
    public boolean seeksParty() {
        return PartyMatchingRooms.isInRoom(player);
    }

    @Override
    public Location bait() {
        return Angling.baitOf(player);
    }
}
