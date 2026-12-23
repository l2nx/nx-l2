/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.aggregate.Snapshot;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.model.CharacterShortcut;
import app.l2nx.highfive.shortcut.repository.CharacterMacro;
import app.l2nx.highfive.shortcut.repository.CharacterMacroRepository;
import app.l2nx.highfive.shortcut.repository.MacroTable;
import app.l2nx.highfive.shortcut.view.MacroDeleted;
import app.l2nx.highfive.shortcut.view.MacroShown;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class MacrosTest {
    private static final UUID CHARACTER_ID = UUID.fromString("0190a1b2-0000-7000-8000-000000000001");

    private final Player player = mock(Player.class);
    private final CharacterMacroRepository stored = mock(CharacterMacroRepository.class);
    private final MacroTable table = new MacroTable(stored);
    private final List<ViewEvent> shown = new ArrayList<>();

    @BeforeEach
    void setUp() {
        final ClientPort port = mock(ClientPort.class);
        Mockito.doAnswer(call -> shown.add(call.getArgument(0))).when(port).emit(any());
        when(player.getPort()).thenReturn(port);
        when(player.getCharacterId()).thenReturn(CHARACTER_ID);
    }

    /** Loads the rows and does the rest in the same pass. */
    private void with(List<CharacterMacro> rows, Runnable rest) {
        when(stored.findAllByCharacterIds(List.of(CHARACTER_ID))).thenReturn(rows);
        WorldLoopExtension.runInPass(() -> {
            new Macros(table).loaded(player, SavedRows.read(List.of(table), CHARACTER_ID));
            rest.run();
        });
    }

    private List<CharacterMacro> rowsNow() {
        return WorldLoopExtension.callInPass(() -> table.rows(player));
    }

    private static Macro macro(int id, String name) {
        return new Macro(id, 1, name, "description", "AC", List.of());
    }

    private static CharacterMacro row(int id, String name) {
        return CharacterMacro.builder()
                .id(new CharacterMacro.Key(CHARACTER_ID, id))
                .icon(1)
                .name(name)
                .description("description")
                .acronym("AC")
                .build();
    }

    @Nested
    class Take {
        /** The save builds the rows off the loop while the game goes on. */
        @Test
        void take_shouldGiveTheRowsOfTheMoment_whenTheMacrosChangeMeanwhile() {
            with(List.of(row(1000, "Heal"), row(1001, "Buff")), () -> {
                final Snapshot<CharacterMacro.Key, CharacterMacro> taken = table.take(player);

                Macros.put(player, macro(1000, "Sleep"));
                Macros.put(player, macro(0, "Root"));

                assertThat(taken.rows(_ -> null).values())
                        .containsExactlyInAnyOrder(row(1000, "Heal"), row(1001, "Buff"));
            });
        }
    }

    @Nested
    class Put {
        @Test
        void put_shouldTakeTheNextFreeId_whenTheMacroHasNone() {
            with(List.of(row(1000, "Heal")), () -> Macros.put(player, macro(0, "Buff")));

            assertThat(rowsNow()).containsExactly(row(1000, "Heal"), row(1001, "Buff"));
        }

        @Test
        void put_shouldReplaceTheMacroWithTheId() {
            with(List.of(row(1000, "Heal")), () -> Macros.put(player, macro(1000, "Buff")));

            assertThat(rowsNow()).containsExactly(row(1000, "Buff"));
        }

        @Test
        void put_shouldShowTheWholeList() {
            with(List.of(row(1000, "Heal")), () -> Macros.put(player, macro(0, "Buff")));

            assertThat(shown)
                    .containsExactly(
                            new MacroShown(2, 2, macro(1000, "Heal")), new MacroShown(2, 2, macro(1001, "Buff")));
        }
    }

    @Nested
    class Delete {
        @Test
        void delete_shouldTakeItsShortcutsAlong() {
            final CharacterShortcut ofAnAction = shortcut(ShortcutType.ACTION, 0, 4);

            with(List.of(row(1000, "Heal")), () -> {
                Shortcuts.load(
                        player,
                        Map.of(
                                0, List.of(shortcut(ShortcutType.MACRO, 0, 3), ofAnAction),
                                1, List.of(shortcut(ShortcutType.MACRO, 1, 3))));
                Macros.delete(player, 1000);

                assertThat(Shortcuts.rows(player)).containsExactly(ofAnAction);
            });

            assertThat(rowsNow()).isEmpty();
            assertThat(shown).contains(new MacroDeleted(1000));
            assertThat(shown).last().isEqualTo(new MacroShown(2, 0, null));
        }

        private static CharacterShortcut shortcut(ShortcutType type, int classIndex, int slot) {
            return CharacterShortcut.builder()
                    .id(CharacterShortcut.Key.builder()
                            .characterId(CHARACTER_ID)
                            .classIndex(classIndex)
                            .page(1)
                            .slot(slot)
                            .build())
                    .shortcutType(type)
                    .targetId(1000)
                    .build();
        }
    }

    @Nested
    class State {
        @Test
        void state_shouldChange_onlyWithTheMacros() {
            with(List.of(row(1000, "Heal")), () -> {
                final Object loaded = table.state(player);

                Macros.show(player);
                assertThat(table.state(player)).isSameAs(loaded);

                Macros.put(player, macro(0, "Buff"));
                assertThat(table.state(player)).isNotSameAs(loaded);
            });
        }
    }

    @Nested
    class Rows {
        @Test
        void rows_shouldEqualTheStoredOnes_whenNothingChanged() {
            final List<CharacterMacro> rows = List.of(
                    row(1005, "Heal").toBuilder()
                            .commands("1,1177,1;3,0,0,/target;")
                            .build(),
                    row(1001, "Buff"));

            with(rows, () -> {});

            assertThat(rowsNow()).isEqualTo(rows);
        }

        /** Otherwise one bad row of an older server keeps the character out of the game. */
        @Test
        void loaded_shouldSkipABrokenStep() {
            with(
                    List.of(row(1000, "Heal").toBuilder()
                            .commands("3,1177,1,;bad")
                            .build()),
                    () -> assertThat(Macros.of(player).get(1000).steps())
                            .containsExactly(new Macro.Step(MacroType.TEXT, 1177, 1, null)));
        }

        @Test
        void rows_shouldHoldNoEmptyText() {
            with(List.of(), () -> Macros.put(player, new Macro(0, 1, "Buff", "", "", List.of())));

            assertThat(rowsNow()).singleElement().satisfies(row -> {
                assertThat(row.description()).isNull();
                assertThat(row.acronym()).isNull();
                assertThat(row.commands()).isNull();
            });
        }

        @ParameterizedTest
        @ValueSource(strings = {"/w a ;b,c,d", ",", ";", "\\", "\\;", "\\,x;", "/target"})
        void rows_shouldGiveBackTheText_thePlayerTyped(String text) {
            final Macro typed = macro(1000, "Heal").toBuilder()
                    .steps(List.of(
                            new Macro.Step(MacroType.TEXT, 0, 0, text), new Macro.Step(MacroType.SKILL, 1177, 1, null)))
                    .build();
            with(List.of(), () -> Macros.put(player, typed));

            with(rowsNow(), () -> assertThat(Macros.of(player)).containsValue(typed));
        }
    }

    @Test
    void isNameTaken_shouldIgnoreCaseAndTheMacroItself() {
        with(List.of(row(1000, "Heal")), () -> {
            assertThat(Macros.isNameTaken(player, "HEAL", 1001)).isTrue();
            assertThat(Macros.isNameTaken(player, "heal", 1000)).isFalse();
        });
    }
}
