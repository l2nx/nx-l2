/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** The pages of a character and of its account, as the datapack has them. */
class AdminAccountButtonsTest {
    private static final Path PAGES = Path.of("data/html/admin");
    private static final Path COMMANDS = Path.of("config/AdminCommands.xml");
    private static final Pattern BAN = Pattern.compile("admin_(?:un)?ban_acc ([^\"]*)\"");
    private static final Pattern BUTTON = Pattern.compile("bypass (?:-h )?admin_(\\w+)");
    private static final Pattern COMMAND = Pattern.compile("<admin command=\"(\\w+)\"");
    private static final Pattern PAGE = Pattern.compile("admin_html ([^\"]+)\"");

    @ParameterizedTest
    @CsvSource({"charinfo.htm, %name%", "accountinfo.htm, %player%"})
    void banOfAnAccount_shouldNameTheCharacter(String page, String character) throws IOException {
        assertThat(find(BAN, PAGES.resolve(page))).isNotEmpty().containsOnly(character);
    }

    @ParameterizedTest
    @ValueSource(strings = {"charinfo.htm", "accountinfo.htm"})
    void everyButton_shouldHaveItsCommand(String page) throws IOException {
        assertThat(find(BUTTON, PAGES.resolve(page))).isNotEmpty().isSubsetOf(find(COMMAND, COMMANDS));
    }

    @ParameterizedTest
    @ValueSource(strings = {"charinfo.htm", "accountinfo.htm"})
    void everyLinkToAPage_shouldFindIt(String page) throws IOException {
        assertThat(find(PAGE, PAGES.resolve(page)))
                .allSatisfy(target -> assertThat(PAGES.resolve(target)).exists());
    }

    private static List<String> find(Pattern wanted, Path file) throws IOException {
        return wanted.matcher(Files.readString(file))
                .results()
                .map(match -> match.group(1))
                .toList();
    }
}
