/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut.command;

import app.l2nx.engine.core.session.command.Command;
import app.l2nx.highfive.entity.actor.enums.player.ShortcutType;
import lombok.Builder;

/** @param position counted over all pages */
@Builder(toBuilder = true)
public record PlaceShortcut(int position, ShortcutType type, int id, int level, boolean ofSummon) implements Command {}
