/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.command;

import app.l2nx.engine.core.session.command.Command;
import app.l2nx.highfive.skill.SkillTreeKind;
import org.jspecify.annotations.Nullable;

/** @param subunit the unit of the clan that learns a squad skill; {@code null} for every other kind */
public record LearnSkill(
        SkillTreeKind kind,
        int skillId,
        int level,
        @Nullable Integer subunit) implements Command {}
