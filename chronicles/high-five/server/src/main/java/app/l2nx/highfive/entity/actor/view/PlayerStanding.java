/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.view;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.siege.SiegeSides;
import app.l2nx.highfive.vitality.Recommendations;
import app.l2nx.highfive.world.view.StandingView;

public record PlayerStanding(Player player) implements StandingView {
    @Override
    public int pvpFlag() {
        return PvpFlag.of(player);
    }

    @Override
    public int karma() {
        return Karma.of(player);
    }

    @Override
    public boolean noblesse() {
        return Ranks.isNoble(player);
    }

    @Override
    public boolean hero() {
        return Ranks.isHero(player)
                || (player.isGM() && GameSettings.ADMIN.get().heroGlow());
    }

    @Override
    public int recommendations() {
        return Recommendations.receivedBy(player);
    }

    @Override
    public Integer cursedWeaponLevel() {
        return CursedHolders.isHolder(player)
                ? CursedWeaponsManager.getInstance().getLevel(CursedHolders.weaponOf(player))
                : null;
    }

    @Override
    public SiegeSide siegeSide() {
        return SiegeSides.shown(player);
    }
}
