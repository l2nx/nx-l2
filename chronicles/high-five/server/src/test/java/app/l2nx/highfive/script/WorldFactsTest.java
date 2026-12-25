/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.partition.WorldFact;
import app.l2nx.highfive.partition.WorldLoopExtension;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class WorldFactsTest {
    private final ScriptGuard guard = new ScriptGuard(new SimpleMeterRegistry());
    private final WorldFacts facts = new WorldFacts(guard);
    private final Scripts scripts = new Scripts(guard, ScriptEventsFixture.events(), facts);
    private final List<String> heard = new ArrayList<>();

    private record Dawn(int day) implements WorldFact {}

    private record Dusk() implements WorldFact {}

    @RequiredArgsConstructor
    private final class Waking implements Script {
        private final String name;

        @Override
        public String name() {
            return name;
        }

        @Override
        public void register(ScriptRegistration on) {
            on.happened(Dawn.class, dawn -> {
                heard.add(name + " wakes on day " + dawn.day());
                if (name.equals("A")) {
                    throw new IllegalStateException("still asleep");
                }
            });
        }
    }

    @Test
    void fact_shouldReachEveryScriptByItsName_alsoAfterOneThatFails() {
        final List<String> mistakes = new ArrayList<>();
        WorldLoopExtension.runInPass(() -> {
            List.of("C", "A", "B").forEach(name -> scripts.register(new Waking(name), "", mistakes));
            scripts.react();
            facts.tell(new Dusk());
            facts.tell(new Dawn(3));
        });

        assertThat(mistakes).isEmpty();
        assertThat(heard).containsExactly("A wakes on day 3", "B wakes on day 3", "C wakes on day 3");
    }

    @Test
    void happened_shouldRefuseASecondHandlerOfTheSameFact() {
        final List<String> mistakes = new ArrayList<>();
        WorldLoopExtension.runInPass(() -> scripts.register(
                on -> {
                    on.happened(Dawn.class, _ -> {});
                    on.happened(Dawn.class, _ -> {});
                },
                "",
                mistakes));

        assertThat(mistakes).singleElement().asString().contains("two handlers for the fact Dawn");
    }
}
