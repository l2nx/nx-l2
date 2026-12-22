/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.view;

import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.enums.player.Sex;

/** Who a character is. */
public interface IdentityView {
    Race race();

    Sex sex();

    PlayerClass playerClass();

    PlayerClass baseClass();

    int level();

    boolean gameMaster();
}
