/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** @param privileges the rights of the rank asked for, as a mask */
public record RankPrivilegesShown(int clanHandle, int privileges) implements ViewEvent {}
