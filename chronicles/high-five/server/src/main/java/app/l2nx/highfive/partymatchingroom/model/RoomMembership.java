/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partymatchingroom.model;

import app.l2nx.highfive.entity.ComponentKey;

/** The player is in a party matching room. It may outlive a room that is gone. */
public record RoomMembership(int room) {
    public static final ComponentKey<RoomMembership> KEY = ComponentKey.of(RoomMembership.class);
}
