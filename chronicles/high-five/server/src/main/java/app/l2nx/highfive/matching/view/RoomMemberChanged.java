/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

public record RoomMemberChanged(Change change, RoomMembersShown.Member member) implements ViewEvent {
    public enum Change {
        JOINED,
        CHANGED,
        LEFT
    }
}
