/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.augmentation.command;

import app.l2nx.engine.core.session.command.Command;

/** Wants to keep what it rolled. */
public record ApplyAugmentation(int itemHandle, int option1, int option2) implements Command {}
