/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;
import lombok.Builder;

/** The monsters of a race and how it goes. */
public record MonsterRaceShown(Phase phase, List<Runner> runners) implements ViewEvent {
    public enum Phase {
        /** The monsters stand at the start. */
        PREPARED,
        STARTED,
        OVER
    }

    /** Where every monster starts and ends; only its lane differs. */
    public static final int START_X = 14_107;

    public static final int END_X = 12_080;
    public static final int Z = -3_566;

    /**
     * @param lane the y it keeps to
     * @param speeds one for each part of the way, empty but for a race that starts
     */
    @Builder(toBuilder = true)
    public record Runner(int handle, int npcTemplateId, int lane, double height, double radius, List<Integer> speeds) {}
}
