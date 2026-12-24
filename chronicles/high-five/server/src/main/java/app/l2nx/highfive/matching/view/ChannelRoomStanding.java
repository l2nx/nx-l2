/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.view;

/** What a member of the room is to its command channel. */
public enum ChannelRoomStanding {
    CHANNEL_LEADER,
    PARTY_LEADER,
    /** Leads a party that is in no channel. */
    GUEST_WITH_PARTY,
    /** Is in no party. */
    GUEST;

    public boolean isGuest() {
        return (this == GUEST_WITH_PARTY) || (this == GUEST);
    }
}
