/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** The ranking of a seasonal event: empty, since no event has one. */
public record EventRankingShown(int eventId, int day) implements ViewEvent {}
