/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/**
 * @param change what was added or taken
 * @param time of the period that gave them, 0 outside of one
 */
public record PcCafePointsShown(int points, int change, int time) implements ViewEvent {}
