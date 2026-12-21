/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html.command;

import app.l2nx.engine.core.session.command.Command;

/** The player clicked a link of a dialog page; the text only names it, what it does the open windows know. */
public record FollowLink(String link) implements Command {}
