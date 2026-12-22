/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.view;

/**
 * An effect as a client draws it: the icon of the skill and the time that runs.
 *
 * @param level above 100 for an enchanted skill: the route in hundreds and the enchant level
 * @param secondsLeft {@code null} for one that does not run out, such as a toggle
 */
public record EffectIcon(int skillId, int level, Integer secondsLeft) {}
