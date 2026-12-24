/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.olympiad.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** What the interface of the client is made for. */
public record OlympiadModeChanged(Mode mode) implements ViewEvent {
    public enum Mode {
        OUTSIDE,
        FIGHTS,
        WATCHES
    }
}
