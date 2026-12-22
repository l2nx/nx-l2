/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vitality.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** @param secondsLeft 0 when the blessing has ended */
public record NevitBlessingShown(int secondsLeft) implements ViewEvent {}
