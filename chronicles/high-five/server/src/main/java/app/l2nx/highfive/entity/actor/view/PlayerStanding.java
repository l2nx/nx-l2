/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.view;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.vitality.Recommendations;
import app.l2nx.highfive.world.view.StandingView;

public record PlayerStanding(Player player) implements StandingView {
    @Override
    public int pvpFlag() {
        return player.getPvpFlag();
    }

    @Override
    public int karma() {
        return player.getKarma();
    }

    @Override
    public boolean noblesse() {
        return player.isNoble();
    }

    @Override
    public boolean hero() {
        return player.isHero() || (player.isGM() && GeneralConfig.GM_HERO_AURA);
    }

    @Override
    public int recommendations() {
        return Recommendations.receivedBy(player);
    }

    @Override
    public Integer cursedWeaponLevel() {
        return player.isCursedWeaponEquipped()
                ? CursedWeaponsManager.getInstance().getLevel(player.getCursedWeaponEquippedId())
                : null;
    }

    @Override
    public SiegeSide siegeSide() {
        return switch (player.getSiegeState()) {
            case 1 ->
                TerritoryWarManager.getInstance().getRegisteredTerritoryId(player) == 0
                        ? SiegeSide.ATTACKER
                        : SiegeSide.TERRITORY_ATTACKER;
            case 2 -> SiegeSide.DEFENDER;
            default -> null;
        };
    }
}
