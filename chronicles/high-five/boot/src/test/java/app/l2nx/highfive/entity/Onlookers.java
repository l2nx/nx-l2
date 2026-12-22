/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.highfive.entity.actor.Player;

/** Lets a player hear an object that is not in the world. Nothing shows the object to the client. */
public final class Onlookers {
    private Onlookers() {}

    public static void add(WorldObject object, Player player) {
        object.addViewer(player, null);
    }
}
