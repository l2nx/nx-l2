/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import app.l2nx.highfive.mechanics.skill.Skill;

/** What a creature casts now. Attached at its first cast: most monsters never do. */
final class RunningCasts {
    Cast main;
    /** The one with a cast time; an instant skill beside it takes no place. */
    Cast beside;

    Skill lastMain;
}
