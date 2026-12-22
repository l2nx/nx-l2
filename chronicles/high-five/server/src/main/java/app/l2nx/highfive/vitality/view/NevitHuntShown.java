/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vitality.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

/** The hunting time of the day. */
@Builder(toBuilder = true)
public record NevitHuntShown(int secondsUsed, boolean paused) implements ViewEvent {}
