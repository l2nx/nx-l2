/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party;

import app.l2nx.highfive.request.PlayerRequest;

/** From the leader of a party to the leader of another one, into the channel of the first or a new one. */
public record CommandChannelInvitation() implements PlayerRequest {}
