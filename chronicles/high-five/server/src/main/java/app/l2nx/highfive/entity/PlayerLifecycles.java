/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldSystem;
import java.util.List;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class PlayerLifecycles implements WorldSystem {
    // Static bridge for callers that are no beans, bound in the startup pass of the world loop.
    private static PlayerLifecycles current = new PlayerLifecycles(List.of());

    // Pairs the steps: a character created or dropped before it entered the world does not leave it.
    private static final ComponentKey<Step> STEP = ComponentKey.of(Step.class);

    private final List<PlayerLifecycle> slices;

    public PlayerLifecycles(List<PlayerLifecycle> slices) {
        this.slices = List.copyOf(slices);
    }

    public static PlayerLifecycles current() {
        return current;
    }

    @Override
    public void install(Loop loop) {
        current = this;
    }

    /** Fails with the first slice that fails. */
    public void loaded(Player player, SavedRows saved) {
        slices.forEach(slice -> slice.loaded(player, saved));
        STEP.attach(player, Step.LOADED);
    }

    /** Does nothing for a player that has entered already: an entry that failed after the spawn may be repeated. */
    public void entered(Player player) {
        if (STEP.get(player) == Step.ENTERED) {
            return;
        }
        STEP.attach(player, Step.ENTERED);
        forEachGuarded("entered", player, slice -> slice.entered(player));
    }

    /** Does nothing for a player that has not entered or has left already. */
    public void leaving(Player player) {
        if (STEP.get(player) != Step.ENTERED) {
            return;
        }
        STEP.attach(player, Step.LOADED);
        forEachGuarded("leaving", player, slice -> slice.leaving(player));
    }

    /** Does nothing while the character is being read: the load repairs a class that does not fit, {@link #loaded} follows. */
    public void classChanged(Player player) {
        if (STEP.get(player) == null) {
            return;
        }
        forEachGuarded("classChanged", player, slice -> slice.classChanged(player));
    }

    public void classRemoved(Player player, int classIndex) {
        forEachGuarded("classRemoved", player, slice -> slice.classRemoved(player, classIndex));
    }

    private void forEachGuarded(String step, Player player, Consumer<PlayerLifecycle> call) {
        for (PlayerLifecycle slice : slices) {
            guarded(slice + ", " + step, player, () -> call.accept(slice));
        }
    }

    /** For the steps of an exit that are in no slice yet: a failed one must not skip those after it. */
    public static void guarded(String step, Player player, Runnable work) {
        final long start = System.nanoTime();
        try {
            work.run();
            STEPS.merge(step, System.nanoTime() - start, Long::sum);
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.error("The step \"{}\" of {} failed", step, player, e);
        }
    }

    public static final java.util.Map<String, Long> STEPS = new java.util.HashMap<>();

    private enum Step {
        LOADED,
        ENTERED
    }
}
