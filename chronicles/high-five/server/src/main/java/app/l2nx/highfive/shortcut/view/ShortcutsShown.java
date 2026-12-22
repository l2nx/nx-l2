/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.shortcut.Shortcuts;
import app.l2nx.highfive.shortcut.ShownShortcut;
import java.util.List;

/** Every shortcut of the active class; one that is not here is gone. */
public record ShortcutsShown(List<ShownShortcut> shortcuts) implements ViewEvent {
    public ShortcutsShown {
        shortcuts = List.copyOf(shortcuts);
    }

    public static ShortcutsShown of(Player player) {
        return new ShortcutsShown(Shortcuts.of(player).stream()
                .map(shortcut -> ShownShortcut.of(player, shortcut))
                .toList());
    }
}
