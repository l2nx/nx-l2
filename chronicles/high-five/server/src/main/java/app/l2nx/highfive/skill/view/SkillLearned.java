/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;

/** The skill the player asked for is learned; the window of the trainer may go on. */
public record SkillLearned() implements ViewEvent {
    public static final SkillLearned INSTANCE = new SkillLearned();
}
