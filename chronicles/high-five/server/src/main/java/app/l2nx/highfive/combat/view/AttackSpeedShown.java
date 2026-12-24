/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** How fast a creature strikes and casts now, for those who see it. */
public record AttackSpeedShown(int handle, int attackSpeed, int castSpeed) implements ViewEvent {}
