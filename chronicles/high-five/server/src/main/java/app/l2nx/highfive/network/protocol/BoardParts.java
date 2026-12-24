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
