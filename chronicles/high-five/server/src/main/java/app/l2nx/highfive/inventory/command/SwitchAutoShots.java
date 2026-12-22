/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory.command;

import app.l2nx.engine.core.session.command.Command;

/** Turns the automatic use of a kind of shots on or off. */
public record SwitchAutoShots(int itemTemplateId, boolean active) implements Command {}
