/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut;

import java.util.List;
import lombok.Builder;

/**
 * A row of actions a player saved under one button.
 *
 * @param id 0 for one the client has just made: it gets its id when it is saved
 */
@Builder(toBuilder = true)
public record Macro(int id, int icon, String name, String description, String acronym, List<Step> steps) {
    public static final int MAX_STEPS = 12;

    public Macro {
        steps = List.copyOf(steps);
    }

    /**
     * What a step does is up to the client; the server only keeps it.
     *
     * @param first a skill, an action or a page of shortcuts, by type
     * @param text what the player typed, {@code null} for none
     */
    @Builder(toBuilder = true)
    public record Step(MacroType type, int first, int second, String text) {}
}
