/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.subclass;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;

/** Who gives subclasses, by kind: each has its own classes, quests and pages. */
public interface SubclassTrainer {
    int getObjectId();

    boolean checkVillageMaster(PlayerClass playerClass);

    boolean checkQuests(Player player);

    String getSubClassMenu(Race race);

    String getSubClassFail();
}
