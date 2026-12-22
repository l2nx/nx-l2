/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.command;

import app.l2nx.engine.core.session.command.Command;
import app.l2nx.highfive.skill.SkillTreeKind;

/** The player looks at one skill of the list a trainer has shown. */
public record AskSkillToLearn(SkillTreeKind kind, int skillId, int level) implements Command {}
