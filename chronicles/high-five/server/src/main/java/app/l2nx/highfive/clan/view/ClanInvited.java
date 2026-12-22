/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** @param subunitName {@code null} for the main unit of the clan */
public record ClanInvited(int inviterHandle, String inviterName, String clanName, int subunit, String subunitName)
        implements ViewEvent {}
