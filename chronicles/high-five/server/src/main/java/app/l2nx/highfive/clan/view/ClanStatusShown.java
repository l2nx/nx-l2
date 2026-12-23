/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** The clan of the player who enters, beside its window. */
public record ClanStatusShown(int leaderHandle, ClanDetails clan) implements ViewEvent {}
