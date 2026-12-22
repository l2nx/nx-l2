/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.view;

/** The numbers alone, for a client that gets no shares. */
public record TestVitals(double hp, int maxHp, double mp, int maxMp, double cp, int maxCp) implements VitalsView {
    @Override
    public boolean looksDead() {
        return false;
    }

    @Override
    public double hpShare() {
        throw new AssertionError("this client gets the numbers");
    }

    @Override
    public double cpShare() {
        throw new AssertionError("this client gets the numbers");
    }
}
