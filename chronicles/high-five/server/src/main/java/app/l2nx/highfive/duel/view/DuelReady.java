/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.duel.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** The sides face each other. */
public record DuelReady(boolean party) implements ViewEvent {}
