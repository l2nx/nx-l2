/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.mechanics.script.LongTimeEvent;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class EventRegistrationTest {
    private static final int NPC = 32_599;

    private final LongTimeEvent period = mock(LongTimeEvent.class);

    @Test
    void handlers_shouldRunOnlyWhileTheEventDoes() {
        try (ScriptPlay play = new ScriptPlay(new Selling())) {
            final Player player = play.player();

            play.click(player, NPC, "buy");
            play.kill(player, NPC);
            assertThat(play.pagesOf(player)).isEmpty();
            when(period.isEventPeriod()).thenReturn(true);
            play.click(player, NPC, "buy");
            play.kill(player, NPC);

            assertThat(play.pagesOf(player)).containsExactly("sold.htm", "sold.htm");
        }
    }

    private final class Selling implements Script {
        @Override
        public void register(ScriptRegistration on) {
            new EventRegistration(on, period)
                    .npc(NPC)
                    .link("buy", click -> click.open("sold.htm"))
                    .kill(kill -> kill.player().showHtml(new HtmlDialog("sold.htm")));
        }
    }
}
