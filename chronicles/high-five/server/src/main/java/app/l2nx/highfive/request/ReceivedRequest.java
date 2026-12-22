/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.request;

import app.l2nx.highfive.entity.actor.Player;

/** @param from the player who waits for the answer */
public record ReceivedRequest<R extends PlayerRequest>(Player from, R request) {}
