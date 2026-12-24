/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.highfive.communityboard.view.BoardShown;
import java.util.List;
import java.util.stream.IntStream;
import org.apache.commons.lang3.StringUtils;

/** How a page of the community board is cut for a client. */
public final class BoardParts {
    private static final String END = "\b";
    private static final List<String> PARTS = List.of("101", "102", "103");
    // A client cuts a longer one.
    private static final int PART_LENGTH = 16_250;
    private static final String TOO_LONG = "<html><body><br><center>Error: HTML was too long!</center></body></html>";
    private static final String PAGE_WITH_A_FIELD = "1001";
    private static final String FIELD = "1002";

    private BoardParts() {}

    /** Each a packet of its own. */
    public static List<String> of(BoardShown event) {
        if (event.text() != null) {
            return List.of(PAGE_WITH_A_FIELD + END + event.html(), FIELD + END + field(event.text()));
        }
        final String html = (event.html().length() < (PARTS.size() * PART_LENGTH)) ? event.html() : TOO_LONG;
        return IntStream.range(0, PARTS.size())
                .mapToObj(i -> PARTS.get(i) + END + part(html, i))
                .toList();
    }

    private static String part(String html, int number) {
        final int start = number * PART_LENGTH;
        // The word a client gets for a part the page does not reach.
        return (start > html.length()) ? "null" : StringUtils.substring(html, start, start + PART_LENGTH);
    }

    private static String field(BoardShown.EditedText text) {
        final List<String> values = List.of(
                "0",
                "0",
                "0",
                "0",
                "0",
                "0",
                text.writer(),
                Integer.toString(text.handle()),
                text.account(),
                "9",
                " ",
                " ",
                text.text().replace("<br>", System.lineSeparator()),
                "0",
                "0",
                "0",
                "0");
        return String.join(END, values) + END;
    }
}
