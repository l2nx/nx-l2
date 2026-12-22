/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.command;

import app.l2nx.engine.core.session.command.Command;

/** The client has loaded the place it was teleported to. Until then, two minutes at most, the player is in nobody's view. */
public record CompleteTeleport() implements Command {}
