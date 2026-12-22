/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** @param privileges the rights of the rank, as a mask */
public record MemberRankShown(String memberName, int rank, int privileges) implements ViewEvent {}
