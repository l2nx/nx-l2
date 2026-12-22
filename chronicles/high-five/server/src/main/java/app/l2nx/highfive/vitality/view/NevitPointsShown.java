/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vitality.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** How far the player is on the way to the blessing of Nevit. */
public record NevitPointsShown(int points) implements ViewEvent {}
