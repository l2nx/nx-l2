/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import lombok.Builder;

/**
 * A potion gives HP back little by little.
 *
 * @param interval in ticks of an effect
 * @param power of one tick
 */
@Builder(toBuilder = true)
public record HpRecoveryShown(int seconds, int interval, double power) implements ViewEvent {}
