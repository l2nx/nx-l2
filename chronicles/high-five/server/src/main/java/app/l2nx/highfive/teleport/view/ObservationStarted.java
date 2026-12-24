/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.teleport.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** The player looks at another place, without a body there. */
public record ObservationStarted(int x, int y, int z) implements ViewEvent {}
