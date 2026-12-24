/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** The table of points closes. */
public record MatchLeft() implements ViewEvent {
    public static final MatchLeft INSTANCE = new MatchLeft();
}
