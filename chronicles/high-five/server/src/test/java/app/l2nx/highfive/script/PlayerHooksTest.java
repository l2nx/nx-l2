/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PlayerHooksTest {
    private static final int MARK = 1_001;

    private final Item sword = mock(Item.class);
    private final List<Map.Entry<String, Object>> heard = new ArrayList<>();
    private final Script script = this::listen;

    private void listen(ScriptRegistration on) {
        on.players()
                .entered(player -> heard.add(Map.entry("entered", player)))
                .levelChanged((player, level) -> heard.add(Map.entry("level", List.of(player, level))))
                .classTransferred(player -> heard.add(Map.entry("class", player)))
                .markPressed(MARK, click -> {
                    heard.add(Map.entry("mark", click.player()));
                    click.open("reminder.html");
                })
                .itemReceived((player, item) -> heard.add(Map.entry("item", List.of(player, item))));
    }

    @Test
    void players_shouldTellEachHookOfItsOwnEvent() {
        try (ScriptPlay play = new ScriptPlay(script)) {
            final PlayerPlay players = new PlayerPlay(play, script);
            final Player player = play.player();

            players.enter(player);
            players.changeLevel(player, 7);
            players.transferClass(player);
            players.pressMark(player, MARK);
            players.receive(player, sword);

            assertThat(heard)
                    .containsExactly(
                            Map.entry("entered", player),
                            Map.entry("level", List.of(player, 7)),
                            Map.entry("class", player),
                            Map.entry("mark", player),
                            Map.entry("item", List.of(player, sword)));
            assertThat(play.pagesOf(player)).containsExactly("reminder.html");
        }
    }

    @Test
    void markPressed_shouldTellNothing_ofAnotherMark() {
        try (ScriptPlay play = new ScriptPlay(script)) {
            new PlayerPlay(play, script).pressMark(play.player(), MARK + 1);

            assertThat(heard).isEmpty();
        }
    }

    @Test
    void handler_shouldStopNobodyElse_whenItFails() {
        final Script failing = on -> {
            on.players().entered(_ -> {
                throw new IllegalStateException("broken handler");
            });
            listen(on);
        };
        try (ScriptPlay play = new ScriptPlay(failing)) {
            final PlayerPlay players = new PlayerPlay(play, failing);
            final Player player = play.player();

            assertThatThrownBy(() -> players.enter(player)).hasMessageContaining("a handler failed");

            assertThat(heard).containsExactly(Map.entry("entered", player));
        }
    }
}
