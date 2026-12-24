/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/** @param page the number of the page, from 1 */
public record ChannelRoomsListed(int page, List<Row> rooms) implements ViewEvent {
    public ChannelRoomsListed {
        rooms = List.copyOf(rooms);
    }

    public record Row(RoomShown room, String leaderName, int memberCount) {}
}
