/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

/** Sent before the object is at the place it carries. */
@Builder(toBuilder = true)
public record Teleported(int handle, int x, int y, int z, int heading) implements ViewEvent {}
