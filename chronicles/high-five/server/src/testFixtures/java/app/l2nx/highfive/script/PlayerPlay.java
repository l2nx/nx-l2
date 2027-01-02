/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.html.DialogAction.FollowScriptLink;
import app.l2nx.highfive.mechanics.events.Containers;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.IBaseEvent;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerLevelChanged;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerLogin;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerPressTutorialMark;
import app.l2nx.highfive.mechanics.events.holders.actor.player.OnPlayerProfessionChange;
import app.l2nx.highfive.mechanics.events.holders.actor.player.inventory.OnPlayerItemAdd;
import app.l2nx.highfive.mechanics.events.listeners.AbstractEventListener;
import app.l2nx.highfive.partition.WorldLoopExtension;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Follows the links of a script the way the server does, and tells it what happens to any player, while a {@link ScriptPlay} of it is
 * open.
 */
public final class PlayerPlay {
    private final ScriptPlay play;
    private final Script script;
    private final List<AbstractEventListener> listeners;
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final Scripts scripts = ScriptPlay.scriptsWith(new ScriptGuard(meters));
    private final FollowScriptLinkHandler links = new FollowScriptLinkHandler(scripts);

    /** For the links only. */
    public PlayerPlay(Script script) {
        this(null, script);
    }

    /**
     * The second registration of the script is for its links only and never reacts, so no event is heard twice.
     *
     * @param play of this very script object
     */
    public PlayerPlay(ScriptPlay play, Script script) {
        this.play = play;
        this.script = script;
        listeners = WorldLoopExtension.callInPass(() -> takeListenersOf(script));
        final List<String> mistakes = new ArrayList<>();
        WorldLoopExtension.runInPass(() -> scripts.register(script, "", mistakes));
        assertThat(mistakes).isEmpty();
    }

    // All tests of the JVM share these listeners: left there, they would hear of the players of the next test.
    private static List<AbstractEventListener> takeListenersOf(Script script) {
        final List<AbstractEventListener> taken = Arrays.stream(EventType.values())
                .flatMap(type -> Containers.Players().getListeners(type).stream())
                .filter(listener -> listener.getOwner() == script)
                .toList();
        taken.forEach(AbstractEventListener::unregisterMe);
        return taken;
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

    public void enter(Player player) {
        fire(OnPlayerLogin.builder().player(player).build());
    }

    /** To the level the test has stubbed. */
    public void changeLevel(Player player) {
        changeLevel(player, player.getLevel());
    }

    /** What {@code getLevel} answers is for the test to stub: with two changes in one pass it is the later level both times. */
    public void changeLevel(Player player, int newLevel) {
        fire(OnPlayerLevelChanged.builder().player(player).newLevel(newLevel).build());
    }

    /** The class is for the test to stub. */
    public void transferClass(Player player) {
        fire(OnPlayerProfessionChange.builder().player(player).build());
    }

    public void pressMark(Player player, int number) {
        fire(new OnPlayerPressTutorialMark(player, number));
    }

    public void receive(Player player, Item item) {
        fire(new OnPlayerItemAdd(player, item));
    }

    private void fire(IBaseEvent event) {
        WorldLoopExtension.runInPass(() -> listeners.stream()
                .filter(listener -> listener.getType() == event.getType())
                .forEach(listener -> listener.executeEvent(event, null)));
        // A handler that has failed turns the test red here.
        play.pass(Duration.ZERO);
    }
}
