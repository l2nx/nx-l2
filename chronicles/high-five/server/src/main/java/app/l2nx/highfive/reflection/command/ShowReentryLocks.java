/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reflection.command;

import app.l2nx.engine.core.session.command.Command;

/** @param openWindow handed back with the answer: the client opens its window by it */
public record ShowReentryLocks(boolean openWindow) implements Command {}
