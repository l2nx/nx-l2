/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import app.l2nx.highfive.request.PlayerRequest;

/** @param pledgeType the main clan or the unit the new member joins */
public record ClanInvitation(int pledgeType) implements PlayerRequest {}
