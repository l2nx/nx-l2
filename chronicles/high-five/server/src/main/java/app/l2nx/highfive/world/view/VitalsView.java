/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.view;

/** For the owner, its party, and of a monster for everybody: never for a stranger. */
public interface VitalsView extends HealthView {
    double hp();

    int maxHp();

    double mp();

    int maxMp();

    double cp();

    int maxCp();
}
