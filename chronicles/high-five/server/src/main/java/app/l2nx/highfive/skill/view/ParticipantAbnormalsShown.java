/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/** All the icons of a participant of an Olympiad game, for those who watch it. */
public record ParticipantAbnormalsShown(int handle, List<EffectIcon> icons) implements ViewEvent {
    public ParticipantAbnormalsShown {
        icons = List.copyOf(icons);
    }
}
