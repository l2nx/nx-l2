/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.command;

import app.l2nx.engine.core.session.command.Command;
import app.l2nx.highfive.skill.CastPoint;

/**
 * The player presses a skill, or points where on the ground to cast it.
 *
 * @param point {@code null} for a skill that is not cast on the ground
 * @param ctrlPressed also at who is not attacked otherwise
 * @param shiftPressed without walking to the target
 */
public record UseSkill(int skillId, CastPoint point, boolean ctrlPressed, boolean shiftPressed) implements Command {}
