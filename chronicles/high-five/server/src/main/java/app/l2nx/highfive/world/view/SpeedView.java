/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.view;

/** The four speeds are without the multiplier. */
public interface SpeedView {
    double run();

    double walk();

    double swimRun();

    double swimWalk();

    double movementMultiplier();

    double attackMultiplier();

    int attackSpeed();

    int castSpeed();

    boolean running();

    boolean inWater();

    /** On a flying mount or in a flying form, in water too. */
    boolean flying();
}
