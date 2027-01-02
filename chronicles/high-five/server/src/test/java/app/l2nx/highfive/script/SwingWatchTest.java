/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.CreatureTemplate;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureAttacked;
import app.l2nx.highfive.mechanics.events.returns.TerminateReturn;
import app.l2nx.highfive.partition.WorldLoopExtension;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SwingWatchTest {
    private final SwingWatch watch = new SwingWatch(new ScriptGuard(new SimpleMeterRegistry()));
    private final Script script = _ -> {};
    private final Script other = _ -> {};
    private final Player player = player();
    private final List<String> heard = new ArrayList<>();

    private static Player player() {
        final Player player = mock(Player.class);
        ReflectionTestUtils.setField(player, "template", mock(CreatureTemplate.class));
        when(player.addListener(any())).thenCallRealMethod();
        when(player.hasListener(any())).thenCallRealMethod();
        when(player.getListeners(any())).thenCallRealMethod();
        doCallRealMethod().when(player).collectListeners(any(), any());
        doCallRealMethod().when(player).removeListener(any());
        doCallRealMethod().when(player).removeListenerIf(any(), any());
        return player;
    }

    private void begin(Script by, String line) {
        WorldLoopExtension.runInPass(() -> watch.begin(by, player, () -> heard.add(line)));
    }

    private void end(Script by) {
        WorldLoopExtension.runInPass(() -> watch.end(by, player));
    }

    /** @return what the fight is told, {@code null} for nothing: then the swing goes on */
    private static TerminateReturn swingAt(Player target) {
        final OnCreatureAttacked swing = OnCreatureAttacked.builder()
                .attacker(mock(Creature.class))
                .target(target)
                .build();
        return WorldLoopExtension.callInPass(
                () -> EventDispatcher.getInstance().notifyEvent(swing, target, TerminateReturn.class));
    }

    private static boolean isListenedTo(Player target) {
        return WorldLoopExtension.callInPass(
                () -> EventDispatcher.getInstance().hasListener(EventType.ON_CREATURE_ATTACKED, target));
    }

    @Nested
    class Begin {
        @Test
        void begin_shouldTellOfEachSwing_andRefuseNone() {
            begin(script, "swing");

            assertThat(swingAt(player)).isNull();
            assertThat(swingAt(player)).isNull();

            assertThat(heard).containsExactly("swing", "swing");
        }

        @Test
        void begin_shouldReplaceTheWatchOfTheSameScript_andLeaveThatOfAnother() {
            begin(script, "first");
            begin(other, "other");
            begin(script, "second");

            swingAt(player);

            assertThat(heard).containsExactlyInAnyOrder("other", "second");
        }

        @Test
        void begin_shouldCostAnotherPlayerNothing() {
            final Player somebody = player();
            begin(script, "swing");

            swingAt(somebody);

            assertThat(isListenedTo(somebody)).isFalse();
            assertThat(heard).isEmpty();
        }

        @Test
        void begin_shouldLeaveTheSwingAlone_whenTheScriptFails() {
            WorldLoopExtension.runInPass(() -> watch.begin(script, player, () -> {
                throw new IllegalStateException("broken");
            }));
            begin(other, "other");

            assertThat(swingAt(player)).isNull();

            assertThat(heard).containsExactly("other");
        }
    }

    @Nested
    class End {
        @Test
        void end_shouldLeaveNoListener_afterTheLastWatch() {
            begin(script, "script");
            begin(other, "other");

            end(script);
            swingAt(player);
            end(other);
            swingAt(player);

            assertThat(heard).containsExactly("other");
            assertThat(isListenedTo(player)).isFalse();
        }

        @Test
        void end_shouldDoNothing_whenNothingWasBegun() {
            end(script);

            assertThat(isListenedTo(player)).isFalse();
        }
    }
}
