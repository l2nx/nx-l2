/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import java.util.List;
import lombok.Builder;

public record StartingClassesShown(List<StartingClass> classes) implements ViewEvent {
    public StartingClassesShown {
        classes = List.copyOf(classes);
    }

    @Builder(toBuilder = true)
    public record StartingClass(
            Race race,
            int classId,
            int strength,
            int dexterity,
            int constitution,
            int intelligence,
            int wit,
            int mentality) {}
}
