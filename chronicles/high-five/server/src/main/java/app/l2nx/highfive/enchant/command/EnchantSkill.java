/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant.command;

import app.l2nx.engine.core.session.command.Command;
import app.l2nx.highfive.enchant.SkillEnchantKind;
import org.jspecify.annotations.Nullable;

/**
 * @param kind {@code null} for one High Five does not have
 * @param level the one the player wants to have then
 */
public record EnchantSkill(@Nullable SkillEnchantKind kind, int skillId, int level) implements Command {}
