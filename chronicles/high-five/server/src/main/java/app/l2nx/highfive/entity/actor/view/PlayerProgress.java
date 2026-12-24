/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.view;

import app.l2nx.highfive.clan.ClanMemberships;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.fame.Fame;
import app.l2nx.highfive.pvp.Kills;
import app.l2nx.highfive.recipe.RecipeBooks;
import app.l2nx.highfive.vitality.Recommendations;
import app.l2nx.highfive.vitality.Vitality;
import app.l2nx.highfive.world.view.ProgressView;

public record PlayerProgress(Player player) implements ProgressView {
    @Override
    public long exp() {
        return player.getExp();
    }

    @Override
    public double levelShare() {
        final ExperienceData experience = ExperienceData.getInstance();
        final long start = experience.getExpForLevel(player.getLevel());
        return (double) (player.getExp() - start) / (experience.getExpForLevel(player.getLevel() + 1) - start);
    }

    @Override
    public long sp() {
        return player.getSp();
    }

    @Override
    public int load() {
        return player.getCurrentLoad();
    }

    @Override
    public int maxLoad() {
        return player.getMaxLoad();
    }

    @Override
    public int inventoryLimit() {
        return player.getInventoryLimit();
    }

    @Override
    public int fame() {
        return Fame.of(player);
    }

    @Override
    public int pkKills() {
        return Kills.murders(player);
    }

    @Override
    public int pvpKills() {
        return Kills.won(player);
    }

    @Override
    public int recommendationsLeft() {
        return Recommendations.leftToGive(player);
    }

    @Override
    public int vitality() {
        return Vitality.pointsOf(player);
    }

    @Override
    public boolean crafts() {
        return RecipeBooks.dwarvenCraftLevelOf(player) > 0;
    }

    @Override
    public int clanPrivileges() {
        return ClanMemberships.privilegesOf(player).mask();
    }
}
