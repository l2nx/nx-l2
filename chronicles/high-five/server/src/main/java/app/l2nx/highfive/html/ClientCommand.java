/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html;

import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.StringUtils;

/**
 * A command a window of the client puts together itself, so it runs without a page that offered it; a page may hold one
 * too. Its values are read by position: the names the client gives them are not verified.
 */
public sealed interface ClientCommand {
    /** {@code _match?class=88&page=1} */
    record ShowHeroFights(int classId, int page) implements ClientCommand {}

    /** {@code _diary?class=88&page=1} */
    record ShowHeroDiary(int classId, int page) implements ClientCommand {}

    /**
     * {@code _olympiad?command=move_op_field&field=1}
     *
     * @param arena counted from 1
     */
    record WatchOlympiadArena(int arena) implements ClientCommand {}

    /**
     * {@code manor_menu_select?ask=3&state=-1&time=0}
     *
     * @param castleId -1 for the castle of the manor manager
     */
    record SelectManorMenu(int request, int castleId, boolean nextPeriod) implements ClientCommand {}

    /** {@code report_continue}: the player has read the first captcha window. */
    record OpenCaptcha() implements ClientCommand {}

    /**
     * {@code report_ 1234}
     *
     * @param code as typed; {@code null} when the field was left empty
     */
    record AnswerCaptcha(String code) implements ClientCommand {}

    /** @return {@code null} when the text is none of these commands or lacks one of its values; never throws */
    static ClientCommand parse(String text) {
        if (text.startsWith("report_")) {
            // The form puts a space before what was typed, so an answer "continue" is not the button.
            final String answer = text.substring("report_".length());
            return "continue".equals(answer) ? new OpenCaptcha() : new AnswerCaptcha(StringUtils.stripToNull(answer));
        }

        final String[] parameters = StringUtils.split(StringUtils.substringAfter(text, "?"), '&');
        try {
            return switch (StringUtils.substringBefore(text, "?")) {
                case "_match" -> new ShowHeroFights(number(parameters, 0), number(parameters, 1));
                case "_diary" -> new ShowHeroDiary(number(parameters, 0), number(parameters, 1));
                case "_olympiad" -> new WatchOlympiadArena(number(parameters, 1));
                case "manor_menu_select" ->
                    new SelectManorMenu(number(parameters, 0), number(parameters, 1), number(parameters, 2) == 1);
                default -> null;
            };
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static int number(String[] parameters, int index) {
        return Integer.parseInt(StringUtils.substringAfter(ArrayUtils.get(parameters, index), "="));
    }
}
