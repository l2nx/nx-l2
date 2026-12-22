/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

/** @param reuseHash the skills that share it are not ready together */
public record SkillCooldown(int reuseHash, int skillId, int skillLevel, Cooldown time) {}
