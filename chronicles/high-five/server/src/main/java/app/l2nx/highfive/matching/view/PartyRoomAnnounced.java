/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** The owner of a party room looks for members among everybody online. */
public record PartyRoomAnnounced(int ownerHandle, String ownerName, RoomShown room, int memberCount)
        implements ViewEvent {}
