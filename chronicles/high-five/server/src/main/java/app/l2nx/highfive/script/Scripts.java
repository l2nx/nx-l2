/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The scripts written against {@link Script}, by name. A name not found here belongs to an old script or to nobody. */
@Component
@SingleWriter
@RequiredArgsConstructor
public class Scripts {
    private static final Comparator<ScriptRegistration> BY_QUEST_THEN_NAME = Comparator.comparingInt(
                    (ScriptRegistration registration) ->
                            registration.questId() == 0 ? Integer.MAX_VALUE : registration.questId())
            .thenComparing(registration -> registration.script().name());

    private final ScriptGuard guard;
    private final ScriptEvents events;
    private final WorldFacts facts;
    private final Map<String, ScriptRegistration> registrations = new LinkedHashMap<>();

    public boolean owns(String name) {
        WorldPartition.assertOwner();
        return registrations.containsKey(name);
    }

    /** @return {@code false} when the script has nothing to say at this NPC */
    public boolean talk(String name, Player player, Npc npc) {
        WorldPartition.assertOwner();
        return registrations.get(name).talk(player, npc);
    }

    /** A link the script did not register for this NPC does nothing. */
    public void click(String name, String event, Player player, Npc npc) {
        WorldPartition.assertOwner();
        click(name, event, player, npc, null);
    }

    void click(String name, String event, Player player, Npc npc, String input) {
        WorldPartition.assertOwner();
        registrations.get(name).click(player, npc, event, input);
    }

    void click(String name, String event, Player player) {
        WorldPartition.assertOwner();
        registrations.get(name).click(player, event);
    }

    public Set<String> eventsOf(String name) {
        WorldPartition.assertOwner();
        return registrations.get(name).events();
    }

    /** @return the numbers of the NPCs at which the script has something to say */
    public Set<Integer> npcsOf(String name) {
        WorldPartition.assertOwner();
        return registrations.get(name).npcs();
    }

    /**
     * Lets every script react, in the order in which several of them hear of one event.
     *
     * @return the conflicts between scripts, one line for each
     */
    List<String> react() {
        WorldPartition.assertOwner();
        final List<String> conflicts = new ArrayList<>();
        registrations.values().stream()
                .sorted(BY_QUEST_THEN_NAME)
                .forEach(registration -> registration.react(conflicts));
        return conflicts;
    }

    /** Every script starts, also after one that failed: one error names all of them. */
    void start() {
        WorldPartition.assertOwner();
        final Map<String, RuntimeException> failures = new LinkedHashMap<>();
        registrations.forEach((name, registration) -> {
            try {
                registration.starts().forEach(Runnable::run);
            } catch (RuntimeException e) {
                failures.put(name, e);
            }
        });

        if (!failures.isEmpty()) {
            final IllegalStateException failure =
                    new IllegalStateException("Scripts failed to start: " + String.join(", ", failures.keySet()));
            failures.forEach((name, e) -> failure.addSuppressed(new IllegalStateException(name, e)));
            throw failure;
        }
    }

    /**
     * @param folder of the pages, relative to {@code data/scripts}
     * @param mistakes gets one line for each
     */
    void register(Script script, String folder, List<String> mistakes) {
        WorldPartition.assertOwner();
        final ScriptRegistration registration =
                new ScriptRegistration(script, new ScriptPages(folder), guard, events, facts, mistakes);
        final ScriptRegistration earlier = registrations.putIfAbsent(script.name(), registration);
        if (earlier != null) {
            registration.mistake("the name " + script.name() + " belongs to "
                    + earlier.script().getClass().getName());
            return;
        }

        script.register(registration);
        registration.checkFinished();
    }
}
