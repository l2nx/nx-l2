/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat.command;

import app.l2nx.engine.core.session.command.Command;

/** To attack at once, also somebody whom a click would only select or talk to. */
public record AttackTarget(int handle) implements Command {}
