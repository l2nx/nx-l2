/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/**
 * What the MP and the HP are after the caster has paid for its skill.
 *
 * @param mp {@code null} when it cost none
 * @param hp {@code null} when it cost none
 */
public record CastPaid(int handle, Integer mp, Integer hp) implements ViewEvent {}
