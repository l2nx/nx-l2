/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/** One page of the rooms. */
public record RoomsListed(int total, List<Row> rooms) implements ViewEvent {
    public RoomsListed {
        rooms = List.copyOf(rooms);
    }

    public record Row(RoomShown room, String ownerName, List<Member> members) {
        public Row {
            members = List.copyOf(members);
        }
    }

    public record Member(int classId, String name) {}
}
