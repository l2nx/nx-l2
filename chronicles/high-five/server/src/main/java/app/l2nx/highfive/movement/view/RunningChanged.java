/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** A walking object runs from now on, or the other way round. */
public record RunningChanged(int handle, boolean running) implements ViewEvent {}
