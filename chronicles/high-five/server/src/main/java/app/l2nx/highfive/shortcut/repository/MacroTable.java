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
package app.l2nx.highfive.shortcut.repository;

import static app.l2nx.highfive.repository.LegacyValues.textOrNull;

import app.l2nx.engine.core.persistence.aggregate.Snapshot;
import app.l2nx.highfive.entity.PlayerTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.shortcut.Macro;
import app.l2nx.highfive.shortcut.MacroType;
import app.l2nx.highfive.shortcut.Macros;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The steps of a macro are one text: {@code type,first,second,text;} for each. A player types the text, so a {@code ,}, a
 * {@code ;} or a backslash in it is marked with a backslash.
 */
@Component
@RequiredArgsConstructor
public class MacroTable implements PlayerTable<CharacterMacro.Key, CharacterMacro> {
    private final CharacterMacroRepository macros;

    private record TakenMacros(UUID characterId, Map<Integer, Macro> byId)
            implements Snapshot<CharacterMacro.Key, CharacterMacro> {
        @Override
        public Set<CharacterMacro.Key> keys() {
            return rows(_ -> null).keySet();
        }

        @Override
        public Map<CharacterMacro.Key, CharacterMacro> rows(Function<CharacterMacro.Key, CharacterMacro> saved) {
            return Snapshot.index(MacroTable.rows(characterId, byId), CharacterMacro::id);
        }
    }

    @Override
    public String name() {
        return "character_macros";
    }

    @Override
    public List<CharacterMacro> read(Collection<UUID> characterIds) {
        return macros.findAllByCharacterIds(characterIds);
    }

    @Override
    public UUID characterOf(CharacterMacro row) {
        return row.id().characterId();
    }

    @Override
    public CharacterMacro.Key key(CharacterMacro row) {
        return row.id();
    }

    @Override
    public Object state(Player player) {
        return Macros.of(player);
    }

    @Override
    public Snapshot<CharacterMacro.Key, CharacterMacro> take(Player player) {
        return new TakenMacros(player.getCharacterId(), Macros.of(player));
    }

    @Override
    public List<CharacterMacro> rows(Player player) {
        return rows(player.getCharacterId(), Macros.of(player));
    }

    private static List<CharacterMacro> rows(UUID characterId, Map<Integer, Macro> byId) {
        return byId.values().stream()
                .map(macro -> CharacterMacro.builder()
                        .id(new CharacterMacro.Key(characterId, macro.id()))
                        .icon(macro.icon())
                        .name(textOrNull(macro.name()))
                        .description(textOrNull(macro.description()))
                        .acronym(textOrNull(macro.acronym()))
                        .commands(textOrNull(written(macro.steps())))
                        .build())
                .toList();
    }

    public static Macro macro(CharacterMacro row) {
        return Macro.builder()
                .id(row.id().macroId())
                .icon(row.icon())
                .name(row.name())
                .description(row.description())
                .acronym(row.acronym())
                .steps(row.commands() == null ? List.of() : read(row.commands()))
                .build();
    }

    private static String written(List<Macro.Step> steps) {
        final StringBuilder text = new StringBuilder();
        for (Macro.Step step : steps) {
            text.append(step.type().ordinal())
                    .append(',')
                    .append(step.first())
                    .append(',')
                    .append(step.second());
            if ((step.text() != null) && !step.text().isEmpty()) {
                text.append(',').append(marked(step.text()));
            }
            text.append(';');
        }
        return text.toString();
    }

    private static List<Macro.Step> read(String text) {
        final List<Macro.Step> steps = new ArrayList<>();
        for (String step : split(text, ';')) {
            final List<String> parts = split(step, ',');
            // A row of an older server may hold a broken step.
            if (parts.size() >= 3) {
                steps.add(Macro.Step.builder()
                        .type(MacroType.values()[Integer.parseInt(parts.get(0))])
                        .first(Integer.parseInt(parts.get(1)))
                        .second(Integer.parseInt(parts.get(2)))
                        .text(parts.size() > 3 ? unmarked(parts.get(3)) : null)
                        .build());
            }
        }
        return steps;
    }

    private static String marked(String text) {
        return text.replace("\\", "\\\\").replace(",", "\\,").replace(";", "\\;");
    }

    private static String unmarked(String text) {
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
}
