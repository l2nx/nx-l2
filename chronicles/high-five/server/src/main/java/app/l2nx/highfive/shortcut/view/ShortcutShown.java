/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.shortcut.Shortcut;
import app.l2nx.highfive.shortcut.ShownShortcut;

/** One shortcut, new or changed. */
public record ShortcutShown(ShownShortcut shortcut) implements ViewEvent {
    public static ShortcutShown of(Player player, Shortcut shortcut) {
        return new ShortcutShown(ShownShortcut.of(player, shortcut));
    }
}
