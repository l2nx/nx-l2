/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.view;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.enums.player.Sex;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.world.view.IdentityView;

public record PlayerIdentity(Player player) implements IdentityView {
    @Override
    public Race race() {
        return player.getRace();
    }

    @Override
    public Sex sex() {
        return player.getAppearance().isFemale() ? Sex.FEMALE : Sex.MALE;
    }

    @Override
    public PlayerClass playerClass() {
        return player.getPlayerClass();
    }

    @Override
    public PlayerClass baseClass() {
        return PlayerClass.getPlayerClass(PlayerClasses.of(player).getBase());
    }

    @Override
    public int level() {
        return player.getLevel();
    }

    @Override
    public boolean gameMaster() {
        return player.isGM();
    }
}
