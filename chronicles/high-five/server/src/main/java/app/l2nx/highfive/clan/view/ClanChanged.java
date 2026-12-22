/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** The level, the reputation, the residences, the alliance or the wars of the clan are not what they were. */
public record ClanChanged(ClanDetails clan) implements ViewEvent {}
