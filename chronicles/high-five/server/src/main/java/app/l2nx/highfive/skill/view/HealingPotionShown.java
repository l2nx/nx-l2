/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/**
 * A healing potion has a place of its own beside the bars.
 *
 * @param icon {@code null} when it works no longer
 */
public record HealingPotionShown(EffectIcon icon) implements ViewEvent {}
