/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

/** Another player wants to make a gesture together. */
@Builder(toBuilder = true)
public record CoupleGestureAsked(int askerHandle, int gesture) implements ViewEvent {}
