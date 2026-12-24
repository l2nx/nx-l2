/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.shortcut;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.shortcut.repository.MacroTable;
import app.l2nx.highfive.shortcut.view.MacroDeleted;
import app.l2nx.highfive.shortcut.view.MacroShown;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The macros of a character. */
@Component
@RequiredArgsConstructor
public class Macros implements PlayerLifecycle {
    private static final ComponentKey<PlayerMacros> KEY = ComponentKey.of(PlayerMacros.class);
    private static final int FIRST_ID = 1000;

    private final MacroTable table;

    private static final class PlayerMacros {
        /** In the order the client lists them. Every change replaces the map, so the save knows an unchanged one by the instance. */
        private Map<Integer, Macro> byId = Map.of();

        private int revision = 1;
        private int nextId = FIRST_ID;
    }

    @Override
    public void loaded(Player player, SavedRows saved) {
        final Map<Integer, Macro> byId = new LinkedHashMap<>();
        saved.of(table).forEach(row -> byId.put(row.id().macroId(), MacroTable.macro(row)));
        final PlayerMacros macros = new PlayerMacros();
        macros.byId = Collections.unmodifiableMap(byId);
        KEY.attach(player, macros);
    }

    /** By id; the same instance as long as nothing changes. */
    public static Map<Integer, Macro> of(Player player) {
        return KEY.require(player).byId;
    }

    /** @param exceptId the macro that may have the name, as it is the one being changed */
    public static boolean isNameTaken(Player player, String name, int exceptId) {
        return of(player).values().stream()
                .anyMatch(macro -> (macro.id() != exceptId) && macro.name().equalsIgnoreCase(name));
    }

    /** Adds a macro or replaces the one with its id. */
    public static void put(Player player, Macro macro) {
        final int id = macro.id() == 0 ? takeId(KEY.require(player)) : macro.id();
        change(player, byId -> byId.put(id, macro.toBuilder().id(id).build()));
        show(player);
    }

    private static int takeId(PlayerMacros macros) {
        while (macros.byId.containsKey(macros.nextId)) {
            macros.nextId++;
        }
        return macros.nextId++;
    }

    /** With the shortcuts that lead to it. */
    public static void delete(Player player, int id) {
        change(player, byId -> byId.remove(id));
        player.getPort().emit(new MacroDeleted(id));
        Shortcuts.forget(player, ShortcutType.MACRO, id);
        show(player);
    }

    private static void change(Player player, Consumer<Map<Integer, Macro>> change) {
        final PlayerMacros macros = KEY.require(player);
        final Map<Integer, Macro> byId = new LinkedHashMap<>(macros.byId);
        change.accept(byId);
        macros.byId = Collections.unmodifiableMap(byId);
    }

    public static void show(Player player) {
        final PlayerMacros macros = KEY.require(player);
        macros.revision++;
        final Collection<Macro> shown = macros.byId.values();
        if (shown.isEmpty()) {
            player.getPort().emit(MacroShown.builder().revision(macros.revision).build());
            return;
        }
        shown.forEach(macro -> player.getPort()
                .emit(MacroShown.builder()
                        .revision(macros.revision)
                        .count(shown.size())
                        .macro(macro)
                        .build()));
    }
}
