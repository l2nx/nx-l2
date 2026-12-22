/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.friend;

import java.util.UUID;

/** Saves the friends of a character with the rest of it. */
public interface FriendRowsOwner {
    /**
     * The row was deleted beside the saves of the character: the next one must neither delete it nor take a new
     * friendship of the two for stored.
     */
    void friendRowDeleted(UUID friendId);
}
