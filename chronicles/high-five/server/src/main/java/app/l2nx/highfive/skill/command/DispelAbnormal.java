/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.command;

import app.l2nx.engine.core.session.command.Command;

/**
 * A click on the icon of an effect, to be rid of it.
 *
 * @param handle of the player itself or of its summon
 * @param skillId as the icon has it
 */
public record DispelAbnormal(int handle, int skillId) implements Command {}
