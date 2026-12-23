/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching;

import app.l2nx.highfive.request.PlayerRequest;

/** @param room whose owner asks: they may own another one by the time of the answer */
public record RoomInvitation(int room) implements PlayerRequest {}
