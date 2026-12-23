/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/** All the icons of the player's own window, without that of a healing potion. */
public record AbnormalsShown(List<EffectIcon> icons) implements ViewEvent {
    public AbnormalsShown {
        icons = List.copyOf(icons);
    }
}
