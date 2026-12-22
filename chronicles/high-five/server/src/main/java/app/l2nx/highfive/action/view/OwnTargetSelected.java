/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.action.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

/**
 * For the player who selected it.
 *
 * @param levelDifference the player's level above the target's, which colours its name; 0 when a click does not attack it
 */
@Builder(toBuilder = true)
public record OwnTargetSelected(int handle, int levelDifference, int hp, int maxHp) implements ViewEvent {}
