/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import app.l2nx.highfive.request.PlayerRequest;

/** From the leader of an alliance to the leader of a clan. */
public record AllianceInvitation() implements PlayerRequest {}
