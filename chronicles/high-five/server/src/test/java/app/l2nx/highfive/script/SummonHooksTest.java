/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.partition.WorldLoopExtension;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SummonHooksTest {
    private static final int BEAST = 14_870;
    private static final int CAT = 14_111;

    private final Creature enemy = mock(Creature.class);
    private final List<Map.Entry<String, Object>> heard = new ArrayList<>();

    private void listen(ScriptRegistration on) {
        on.summon(BEAST)
                .appears(summon -> heard.add(Map.entry("appears", summon)))
                .clicked(summon -> heard.add(Map.entry("clicked", summon)))
                .struckAt(summon -> heard.add(Map.entry("struck at", summon)))
                .died(death -> heard.add(Map.entry("died", death)));
    }

    @Test
    void summon_shouldTellEachHookOfItsOwnEvent() {
        try (ScriptPlay play = new ScriptPlay(this::listen)) {
            final SummonPlay summons = new SummonPlay(play);
            final Summon beast = summons.summon(play.player(), BEAST);

            summons.appear(beast);
            summons.click(beast);
            summons.swing(enemy, beast);
            summons.die(beast, enemy);

            assertThat(heard)
                    .containsExactly(
                            Map.entry("appears", beast),
                            Map.entry("clicked", beast),
                            Map.entry("struck at", beast),
                            Map.entry("died", new SummonDeath(beast, enemy)));
        }
    }

    @Test
    void summon_shouldTellNothing_ofAnotherKind() {
        try (ScriptPlay play = new ScriptPlay(this::listen)) {
            final SummonPlay summons = new SummonPlay(play);
            final Summon cat = summons.summon(play.player(), CAT);

            summons.appear(cat);
            summons.click(cat);
            summons.swing(enemy, cat);
            summons.die(cat, enemy);

            assertThat(heard).isEmpty();
        }
    }

    @Test
    void struckAt_shouldLetTheSwingGoOn() {
        try (ScriptPlay play = new ScriptPlay(this::listen)) {
            final SummonPlay summons = new SummonPlay(play);

            final boolean refused = summons.swing(enemy, summons.summon(play.player(), BEAST));

            assertThat(refused).isFalse();
        }
    }

    @Test
    void died_shouldNameNoKiller_whenNobodyKilledIt() {
        try (ScriptPlay play = new ScriptPlay(this::listen)) {
            final SummonPlay summons = new SummonPlay(play);
            final Summon beast = summons.summon(play.player(), BEAST);

            summons.die(beast, null);

            assertThat(heard).containsExactly(Map.entry("died", new SummonDeath(beast, null)));
        }
    }

    @Test
    void handler_shouldStopNobodyElse_whenItFails() {
        final Script failing = on -> {
            on.summon(BEAST).appears(_ -> {
                throw new IllegalStateException("broken handler");
            });
            listen(on);
        };
        try (ScriptPlay play = new ScriptPlay(failing)) {
            final SummonPlay summons = new SummonPlay(play);
            final Summon beast = summons.summon(play.player(), BEAST);

            assertThatThrownBy(() -> summons.appear(beast)).hasMessageContaining("a handler failed");

            assertThat(heard).containsExactly(Map.entry("appears", beast));
        }
    }

    @Test
    void summon_shouldBeAMistake_whenTheKindHasNoTemplate() {
        final Scripts scripts = ScriptPlay.scriptsWith(new ScriptGuard(new SimpleMeterRegistry()));
        final List<String> mistakes = new ArrayList<>();
        final NpcData nobody = mock(NpcData.class);

        try (MockedStatic<NpcData> npcs = mockStatic(NpcData.class)) {
            npcs.when(NpcData::getInstance).thenReturn(nobody);
            WorldLoopExtension.runInPass(
                    () -> scripts.register(on -> on.summon(BEAST).appears(_ -> {}), "", mistakes));
        }

        assertThat(mistakes).singleElement().asString().endsWith("no NPC " + BEAST);
    }
}
