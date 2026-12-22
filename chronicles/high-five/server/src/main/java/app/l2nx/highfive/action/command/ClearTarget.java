/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.action.command;

import app.l2nx.engine.core.session.command.Command;

/** @param abortCastFirst when a cast runs that can be aborted, only the cast ends and the target stays */
public record ClearTarget(boolean abortCastFirst) implements Command {}
