/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import app.l2nx.highfive.html.ClientCommand.AnswerCaptcha;
import app.l2nx.highfive.html.ClientCommand.OpenBoard;
import app.l2nx.highfive.html.ClientCommand.OpenCaptcha;
import app.l2nx.highfive.html.ClientCommand.SelectManorMenu;
import app.l2nx.highfive.html.ClientCommand.ShowHeroDiary;
import app.l2nx.highfive.html.ClientCommand.ShowHeroFights;
import app.l2nx.highfive.html.ClientCommand.WatchOlympiadArena;
import java.util.stream.Stream;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class ClientCommandTest {
    static Stream<Arguments> commands() {
        return Stream.of(
                Arguments.of("_match?class=88&page=1", new ShowHeroFights(88, 1)),
                Arguments.of("_diary?class=88&page=2", new ShowHeroDiary(88, 2)),
                Arguments.of("_olympiad?command=move_op_field&field=3", new WatchOlympiadArena(3)),
                Arguments.of("manor_menu_select?ask=3&state=-1&time=1", new SelectManorMenu(3, -1, true)),
                Arguments.of("manor_menu_select?ask=7&state=5&time=0", new SelectManorMenu(7, 5, false)),
                // As the High Five client sends them for Homepage, Mail and Friends.
                Arguments.of("_bbslink", new OpenBoard("_bbslink")),
                Arguments.of("_maillist_0_1_0_", new OpenBoard("_maillist")),
                Arguments.of("_friendlist_0_", new OpenBoard("_friendlist")),
                Arguments.of("report_continue", new OpenCaptcha()),
                Arguments.of("report_ 1234", new AnswerCaptcha("1234")),
                Arguments.of("report_ continue", new AnswerCaptcha("continue")),
                Arguments.of("report_ ", new AnswerCaptcha(null)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("commands")
    void parse_shouldReadTheCommand(String text, ClientCommand expected) {
        assertThat(ClientCommand.parse(text)).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                "_match",
                "_match?",
                "_match?class=88",
                "_match?class=88&page=",
                "_diary?class=x&page=1",
                "_diary?class=99999999999&page=1",
                "_olympiad?command=3",
                "manor_menu_select?ask=3&state=-1",
                "_matches?class=88&page=1",
                "_friendlist_0_1",
                "_friendlist_268435456",
                "_bbsloc;5",
                "Chat 1"
            })
    void parse_shouldRefuse_whenAValueIsMissingOrTheCommandIsAnother(String text) {
        assertThat(ClientCommand.parse(text)).isNull();
    }

    @Property
    void parse_shouldNeverThrow(@ForAll("broken") String text) {
        assertThatCode(() -> ClientCommand.parse(text)).doesNotThrowAnyException();
    }

    /** Pieces of real commands in any order, mixed with any other text. */
    @Provide
    Arbitrary<String> broken() {
        final Arbitrary<String> piece = Arbitraries.oneOf(
                Arbitraries.of(
                        "_match",
                        "_diary",
                        "_olympiad",
                        "manor_menu_select",
                        "report_",
                        "continue",
                        "?",
                        "&",
                        "=",
                        "class=",
                        "page=",
                        "command=move_op_field",
                        "field=",
                        " ",
                        "\n"),
                Arbitraries.integers().map(String::valueOf),
                Arbitraries.strings().ofMaxLength(5));
        return Combinators.combine(piece, piece.list().ofMaxSize(8))
                .as((first, others) -> first + String.join("", others));
    }
}
