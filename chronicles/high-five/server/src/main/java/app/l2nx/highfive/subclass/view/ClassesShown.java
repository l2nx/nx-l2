/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.subclass.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import java.util.List;

/** All classes of the player, the base class first. */
public record ClassesShown(PlayerClass inPlay, Race race, List<ShownClass> classes) implements ViewEvent {
    public ClassesShown {
        classes = List.copyOf(classes);
    }

    /** @param index 0 for the base class */
    public record ShownClass(int index, PlayerClass playerClass, int level) {}
}
