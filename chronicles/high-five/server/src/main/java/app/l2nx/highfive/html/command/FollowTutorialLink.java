/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html.command;

import app.l2nx.engine.core.session.command.Command;

/**
 * The player clicked in the tutorial window.
 *
 * @param link as the page writes it, or {@code link close} for the button of the window itself, which is on no page
 */
public record FollowTutorialLink(String link) implements Command {}
