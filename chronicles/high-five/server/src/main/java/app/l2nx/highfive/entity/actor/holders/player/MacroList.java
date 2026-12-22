/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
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
package app.l2nx.highfive.entity.actor.holders.player;

import static app.l2nx.highfive.repository.LegacyValues.textOrNull;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.MacroType;
import app.l2nx.highfive.entity.actor.enums.player.ShortcutType;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SendMacroList;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.model.CharacterMacro;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@SingleWriter
public class MacroList {

    private final Player owner;

    private int revision;

    private int macroId;

    // Registration order is the order the client lists the macros in.
    private final Int2ObjectLinkedOpenHashMap<Macro> macros = new Int2ObjectLinkedOpenHashMap<>();

    public MacroList(Player owner) {
        this.owner = owner;
        revision = 1;
        macroId = 1000;
    }

    public int getRevision() {
        WorldPartition.assertOwner();
        return revision;
    }

    public int getMacroCount() {
        WorldPartition.assertOwner();
        return macros.size();
    }

    /**
     * @return whether a macro other than {@code exceptId} already has this name, ignoring case
     */
    public boolean isNameTaken(String name, int exceptId) {
        WorldPartition.assertOwner();
        for (Macro macro : macros.values()) {
            if ((macro.getId() != exceptId) && macro.getName().equalsIgnoreCase(name)) {
                return true;
            }
        }

        return false;
    }

    public void registerMacro(Macro macro) {
        WorldPartition.assertOwner();
        Macro registered = macro;
        if (registered.getId() == 0) {
            while (macros.containsKey(macroId)) {
                macroId++;
            }

            registered = macro.withId(macroId++);
        }

        macros.put(registered.getId(), registered);
        sendUpdate();
    }

    public void deleteMacro(int id) {
        WorldPartition.assertOwner();
        macros.remove(id);

        for (Shortcut sc : owner.getAllShortcuts()) {
            if ((sc.getId() == id) && (sc.getType() == ShortcutType.MACRO)) {
                owner.deleteShortcut(sc.getSlot(), sc.getPage());
            }
        }

        sendUpdate();
    }

    public void sendUpdate() {
        WorldPartition.assertOwner();
        revision++;
        if (macros.isEmpty()) {
            owner.sendPacket(new SendMacroList(revision, 0, null));
            return;
        }

        try (ScratchBuffers.Snapshot<Macro> sent = ScratchBuffers.snapshot(macros.values())) {
            for (Macro m : sent) {
                owner.sendPacket(new SendMacroList(revision, sent.size(), m));
            }
        }
    }

    /** The rows of the macros as stored: an empty text is {@code null}. */
    public List<CharacterMacro> rows(UUID characterId) {
        WorldPartition.assertOwner();
        final List<CharacterMacro> rows = new ArrayList<>(macros.size());
        for (Macro macro : macros.values()) {
            rows.add(CharacterMacro.builder()
                    .id(new CharacterMacro.Key(characterId, macro.getId()))
                    .icon(macro.getIcon())
                    .name(textOrNull(macro.getName()))
                    .description(textOrNull(macro.getDescr()))
                    .acronym(textOrNull(macro.getAcronym()))
                    .commands(textOrNull(commands(macro)))
                    .build());
        }
        return rows;
    }

    private static String commands(Macro macro) {
        final StringBuilder sb = new StringBuilder(300);
        for (MacroCmd cmd : macro.getCommands()) {
            sb.append(cmd.getType().ordinal() + "," + cmd.getD1() + "," + cmd.getD2());
            if ((cmd.getCmd() != null) && !cmd.getCmd().isEmpty()) {
                sb.append(",").append(escaped(cmd.getCmd()));
            }
            sb.append(';');
        }

        return sb.toString();
    }

    /** A player types the text of a command: without the mark its own {@code ,} and {@code ;} would end the command. */
    private static String escaped(String text) {
        return text.replace("\\", "\\\\").replace(",", "\\,").replace(";", "\\;");
    }

    private static String unescaped(String text) {
        return text.indexOf('\\') < 0 ? text : text.replaceAll("\\\\(.)", "$1");
    }

    /** The parts between unmarked separators; the marks stay. */
    private static List<String> split(String text, char separator) {
        final List<String> parts = new ArrayList<>();
        int start = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\\') {
                i++;
            } else if (text.charAt(i) == separator) {
                parts.add(text.substring(start, i));
                start = i + 1;
            }
        }
        if (start < text.length()) {
            parts.add(text.substring(start));
        }
        return parts;
    }

    public void restore(List<CharacterMacro> stored) {
        WorldPartition.assertOwner();
        macros.clear();
        for (CharacterMacro macro : stored) {
            final List<MacroCmd> commands = new ArrayList<>();
            if (macro.commands() != null) {
                for (String command : split(macro.commands(), ';')) {
                    final List<String> parts = split(command, ',');
                    if (parts.size() < 3) {
                        continue;
                    }

                    final MacroType type = MacroType.values()[Integer.parseInt(parts.get(0))];
                    final int d1 = Integer.parseInt(parts.get(1));
                    final int d2 = Integer.parseInt(parts.get(2));
                    final String cmd = parts.size() > 3 ? unescaped(parts.get(3)) : null;
                    commands.add(new MacroCmd(commands.size(), type, d1, d2, cmd));
                }
            }

            macros.put(
                    macro.id().macroId(),
                    new Macro(
                            macro.id().macroId(),
                            macro.icon(),
                            macro.name(),
                            macro.description(),
                            macro.acronym(),
                            commands));
        }
    }
}
