/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.view;

public interface PlaceView {
    int x();

    int y();

    int z();

    int heading();

    /** The handle of the boat or airship it is on, {@code null} on foot. */
    Integer vehicle();
}
