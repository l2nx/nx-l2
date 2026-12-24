/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.teleport.command;

import app.l2nx.engine.core.session.command.Command;

/** Of the place where the player stands. */
public record SaveBookmark(String name, int icon, String tag) implements Command {}
