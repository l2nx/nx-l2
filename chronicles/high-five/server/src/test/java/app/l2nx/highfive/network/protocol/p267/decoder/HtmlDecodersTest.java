/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.html.command.FollowLink;
import app.l2nx.highfive.html.command.FollowTutorialLink;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class HtmlDecodersTest {
    @Test
    void link_shouldPutBackTheWordTheClientLeavesOut() {
        assertThat(HtmlDecoders.link(string("common/skill.htm"), null))
                .isEqualTo(new FollowLink("link common/skill.htm"));
    }

    @Test
    void bypass_shouldKeepTheTextAsSent() {
        assertThat(HtmlDecoders.bypass(string("npc_7_Chat 1"), null)).isEqualTo(new FollowLink("npc_7_Chat 1"));
    }

    @Test
    void tutorial_shouldBeTheWholeCommandOrTheLinkOfThePage() {
        assertThat(HtmlDecoders.tutorialBypass(string("Script A 1"), null))
                .isEqualTo(new FollowTutorialLink("Script A 1"));
        assertThat(HtmlDecoders.tutorialLink(string("close"), null)).isEqualTo(new FollowTutorialLink("link close"));
    }

    private static ByteBuf string(String text) {
        final ByteBuf frame = Unpooled.buffer();
        frame.writeCharSequence(text, StandardCharsets.UTF_16LE);
        return frame.writeShortLE(0);
    }
}
