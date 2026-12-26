/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.DialogAction.FollowScriptLink;
import app.l2nx.highfive.partition.WorldLoopExtension;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.ArrayList;
import java.util.List;

/** Follows the links of a script the way the server does, while a {@link ScriptPlay} of it is open. */
public final class PlayerPlay {
    private final Script script;
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final Scripts scripts = ScriptPlay.scriptsWith(new ScriptGuard(meters));
    private final FollowScriptLinkHandler links = new FollowScriptLinkHandler(scripts);

    /** The script registers a second time, for its links only: it hears of every event once, from the {@link ScriptPlay}. */
    public PlayerPlay(Script script) {
        this.script = script;
        final List<String> mistakes = new ArrayList<>();
        WorldLoopExtension.runInPass(() -> scripts.register(script, "", mistakes));
        assertThat(mistakes).isEmpty();
    }

    public void click(Player player, Npc npc, String event, String input) {
        final FollowScriptLink link =
                FollowScriptLink.builder().script(script.name()).event(event).build();
        WorldLoopExtension.runInPass(() -> links.follow(player, npc, link, input));
        assertThat(meters.find("l2nx.script.failures").counter())
                .as("a handler failed, see the log")
                .isNull();
    }

    public void click(Player player, String event) {
        click(player, null, event, null);
    }
}
