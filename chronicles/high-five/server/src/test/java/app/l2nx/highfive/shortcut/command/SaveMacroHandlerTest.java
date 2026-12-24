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
package app.l2nx.highfive.shortcut.command;

import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.shortcut.Macro;
import app.l2nx.highfive.shortcut.MacroType;
import app.l2nx.highfive.shortcut.Macros;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
class SaveMacroHandlerTest {
    private static final Macro HEAL = Macro.builder()
            .id(1_000)
            .name("Heal")
            .description("Heals")
            .acronym("HL")
            .steps(List.of())
            .build();

    private final Player player = mock(Player.class);
    private final MockedStatic<Macros> macros = mockStatic(Macros.class);

    @AfterEach
    void releaseStatics() {
        macros.close();
    }

    @ParameterizedTest(name = "{1}")
    @MethodSource
    void handle_shouldRefuse(Macro macro, MessageKey expected) {
        save(macro);

        verify(player).tell(expected);
        macros.verify(() -> Macros.put(player, macro), never());
    }

    static Stream<Arguments> handle_shouldRefuse() {
        final Macro.Step longText =
                Macro.Step.builder().type(MacroType.TEXT).text("n".repeat(256)).build();
        return Stream.of(
                arguments(HEAL.toBuilder().name("").build(), MessageKey.ENTER_THE_NAME_OF_THE_MACRO),
                arguments(
                        HEAL.toBuilder().name("n".repeat(33)).build(),
                        MessageKey.INVALID_MACRO_REFER_TO_THE_HELP_FILE_FOR_INSTRUCTIONS),
                arguments(
                        HEAL.toBuilder().acronym("n".repeat(33)).build(),
                        MessageKey.INVALID_MACRO_REFER_TO_THE_HELP_FILE_FOR_INSTRUCTIONS),
                arguments(
                        HEAL.toBuilder().steps(List.of(longText)).build(),
                        MessageKey.INVALID_MACRO_REFER_TO_THE_HELP_FILE_FOR_INSTRUCTIONS),
                arguments(
                        HEAL.toBuilder().description("n".repeat(33)).build(),
                        MessageKey.MACRO_DESCRIPTIONS_MAY_CONTAIN_UP_TO_32_CHARACTERS));
    }

    @Test
    void handle_shouldRefuseANewMacro_butSaveAChangedOne_whenThereAreAsManyAsAllowed() {
        final Map<Integer, Macro> full = new LinkedHashMap<>();
        IntStream.range(1_000, 1_048).forEach(id -> full.put(id, HEAL));
        macros.when(() -> Macros.of(player)).thenReturn(full);
        final Macro added = HEAL.toBuilder().id(0).build();

        save(added);
        save(HEAL);

        verify(player).tell(MessageKey.YOU_MAY_CREATE_UP_TO_48_MACROS);
        macros.verify(() -> Macros.put(player, added), never());
        macros.verify(() -> Macros.put(player, HEAL));
    }

    private void save(Macro macro) {
        new SaveMacroHandler().handle(player, new SaveMacro(macro));
    }
}
