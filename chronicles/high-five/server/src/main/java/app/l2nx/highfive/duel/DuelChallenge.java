/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.duel;

import app.l2nx.highfive.request.PlayerRequest;

/** @param partyDuel all members of both parties fight; the leaders ask and answer */
public record DuelChallenge(boolean partyDuel) implements PlayerRequest {}
