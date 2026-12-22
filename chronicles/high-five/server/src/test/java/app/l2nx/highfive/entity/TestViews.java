/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.highfive.entity.actor.Player;
import org.springframework.test.util.ReflectionTestUtils;

/** What only the world may do: put an object into the view of a player and take it out. */
public final class TestViews {
    private TestViews() {}

    /** For a mock, whose fields are empty. */
    public static void giveView(Player viewer) {
        ReflectionTestUtils.setField(viewer, "clientView", new ClientView(viewer));
    }

    public static void show(Player viewer, WorldObject object) {
        viewer.clientView().show(object);
    }

    public static void forget(Player viewer, WorldObject object) {
        viewer.clientView().forget(object);
    }
}
