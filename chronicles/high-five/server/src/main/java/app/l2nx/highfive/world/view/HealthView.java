/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.view;

/** What everybody may know. */
public interface HealthView {
    /** Lies on the ground: dead, or feigning it. */
    boolean looksDead();

    /** From 0 to 1; 0 for one that looks dead, or it would tell a feigned death. */
    double hpShare();

    /** From 0 to 1. */
    double cpShare();
}
