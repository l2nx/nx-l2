/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.holders.player;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.MacroType;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SendMacroList;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.model.CharacterMacro;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class MacroListTest {
    private static final UUID CHARACTER_ID = UUID.fromString("0190a1b2-0000-7000-8000-000000000001");

    private final Player owner = mock(Player.class);
    private final MacroList macros = new MacroList(owner);

    @Nested
    class OwnershipCheck {
        @ParameterizedTest(name = "{0}")
        @MethodSource("ownerCheckedCalls")
        void ownerCheckedCall_shouldThrow_whenCalledOffTheLoop(Consumer<MacroList> call) {
            assertThatThrownBy(() -> call.accept(macros))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("touched from thread");
        }

        static Stream<Named<Consumer<MacroList>>> ownerCheckedCalls() {
            return Stream.of(
                    Named.of("getRevision", MacroList::getRevision),
                    Named.of("getMacroCount", MacroList::getMacroCount),
                    Named.of("isNameTaken", macros -> macros.isNameTaken("Buff", 0)),
                    Named.of("registerMacro", macros -> macros.registerMacro(macro(0, "Buff"))),
                    Named.of("deleteMacro", macros -> macros.deleteMacro(1000)),
                    Named.of("sendUpdate", MacroList::sendUpdate),
                    Named.of("restore", macros -> macros.restore(List.of())));
        }
    }

    @Nested
    class Register {
        @Test
        void registerMacro_shouldAssignTheNextFreeId_whenTheMacroHasNone() {
            final Macro unsaved = macro(0, "Buff");

            WorldLoopExtension.runInPass(() -> {
                macros.registerMacro(macro(1000, "Heal"));
                macros.registerMacro(unsaved);
            });

            final List<Integer> actual = WorldLoopExtension.callInPass(() -> macros.rows(CHARACTER_ID).stream()
                    .map(row -> row.id().macroId())
                    .toList());
            assertThat(actual).containsExactly(1000, 1001);
            assertThat(unsaved.getId()).isZero();
        }

        @Test
        void sendUpdate_shouldSendOnePacketPerMacro() {
            WorldLoopExtension.runInPass(() -> {
                macros.registerMacro(macro(1000, "Heal"));
                macros.registerMacro(macro(1001, "Buff"));
            });
            clearInvocations(owner);

            WorldLoopExtension.runInPass(macros::sendUpdate);

            verify(owner, times(2)).sendPacket(any(SendMacroList.class));
        }
    }

    @Nested
    class Restore {
        @Test
        void restore_shouldReplaceTheMacrosWithTheStoredOnes() {
            final CharacterMacro stored = CharacterMacro.builder()
                    .id(new CharacterMacro.Key(CHARACTER_ID, 1005))
                    .icon(1)
                    .name("Heal")
                    .acronym("HL")
                    .commands("3,1177,1,;bad")
                    .build();

            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                macros.registerMacro(macro(1000, "Buff"));
                macros.restore(List.of(stored));
                return List.of(macros.getMacroCount(), macros.isNameTaken("Heal", 0), macros.isNameTaken("Buff", 0));
            });

            assertThat(actual).containsExactly(1, true, false);
        }
    }

    @Nested
    class Rows {
        @Test
        void rows_shouldSerializeTheCommands_andStoreEmptyTextsAsNull() {
            final Macro macro = new Macro(
                    1000,
                    2,
                    "Heal",
                    "",
                    "",
                    List.of(
                            new MacroCmd(0, MacroType.SKILL, 1177, 1, null),
                            new MacroCmd(1, MacroType.TEXT, 0, 0, "/target")));

            final List<CharacterMacro> actual = WorldLoopExtension.callInPass(() -> {
                macros.registerMacro(macro);
                return macros.rows(CHARACTER_ID);
            });

            assertThat(actual)
                    .containsExactly(CharacterMacro.builder()
                            .id(new CharacterMacro.Key(CHARACTER_ID, 1000))
                            .icon(2)
                            .name("Heal")
                            .commands("1,1177,1;3,0,0,/target;")
                            .build());
        }
    }

    @Nested
    class StoredText {
        @ParameterizedTest
        @ValueSource(strings = {"/w a ;b,c,d", ",", ";", "\\", "\\;", "\\,x;", "/target"})
        void restore_shouldGiveBackTheText_thePlayerTyped(String text) {
            final Macro macro = new Macro(
                    1000,
                    2,
                    "Heal",
                    "",
                    "",
                    List.of(
                            new MacroCmd(0, MacroType.TEXT, 0, 0, text),
                            new MacroCmd(1, MacroType.SKILL, 1177, 1, null)));

            final List<List<CharacterMacro>> actual = WorldLoopExtension.callInPass(() -> {
                macros.registerMacro(macro);
                final List<CharacterMacro> typed = macros.rows(CHARACTER_ID);
                macros.restore(typed);
                return List.of(typed, macros.rows(CHARACTER_ID));
            });

            assertThat(actual.getLast()).isEqualTo(actual.getFirst());
        }
    }

    @Nested
    class Lookups {
        @Test
        void isNameTaken_shouldIgnoreCaseAndTheMacroItself() {
            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                macros.registerMacro(macro(1000, "Heal"));
                return List.of(macros.isNameTaken("HEAL", 1001), macros.isNameTaken("heal", 1000));
            });

            assertThat(actual).containsExactly(true, false);
        }

        @Test
        void getMacroCount_shouldCountTheRemainingMacros_whenOneIsDeleted() {
            final int actual = WorldLoopExtension.callInPass(() -> {
                macros.registerMacro(macro(1000, "Heal"));
                macros.registerMacro(macro(1001, "Buff"));
                macros.deleteMacro(1000);
                return macros.getMacroCount();
            });

            assertThat(actual).isEqualTo(1);
        }
    }

    private static Macro macro(int id, String name) {
        return new Macro(id, 1, name, "description", "AC", List.of());
    }
}
