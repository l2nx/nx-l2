/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.html.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class PageLinksTest {
    @Test
    void of_shouldDropTheLinksBeyondTheLimit() {
        final String page = IntStream.rangeClosed(1, 501)
                .mapToObj(number -> "<a action=\"bypass Chat " + number + "\">")
                .collect(Collectors.joining());

        final PageLinks actual = PageLinks.of(page, "long.htm");

        assertThat(actual.find("Chat 500")).isNotNull();
        assertThat(actual.find("Chat 501")).isNull();
    }
}
