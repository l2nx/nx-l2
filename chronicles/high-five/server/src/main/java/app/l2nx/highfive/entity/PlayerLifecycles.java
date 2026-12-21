/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldSystem;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class PlayerLifecycles implements WorldSystem {
    // Static bridge for callers that are no beans, bound in the startup pass of the world loop.
    private static PlayerLifecycles current = new PlayerLifecycles(List.of());

    // Pairs the steps: a character created or dropped before it entered the world does not leave it.
    private static final ComponentKey<Entered> ENTERED = ComponentKey.of(Entered.class);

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
    public void loaded(Player player) {
        slices.forEach(slice -> slice.loaded(player));
    }

    public void entered(Player player) {
        ENTERED.attach(player, Entered.INSTANCE);
        forEachGuarded("entered", player, slice -> slice.entered(player));
    }

    /** Does nothing for a player that has not entered or has left already. */
    public void leaving(Player player) {
        if (ENTERED.get(player) == null) {
            return;
        }
        ENTERED.detach(player);
        forEachGuarded("leaving", player, slice -> slice.leaving(player));
    }

    /** @return the components to attach once the class is switched, empty when a slice failed and the class must stay */
    public Optional<List<ComponentKey.Attachment<?>>> switching(Player player, int classIndex) {
        final List<ComponentKey.Attachment<?>> built = new ArrayList<>();
        for (PlayerLifecycle slice : slices) {
            try {
                built.addAll(slice.switching(player, classIndex));
            } catch (RuntimeException | StackOverflowError | LinkageError e) {
                log.error("{} keeps its class: {} failed to switch to class index {}", player, slice, classIndex, e);
                return Optional.empty();
            }
        }
        return Optional.of(built);
    }

    public void classChanged(Player player) {
        forEachGuarded("classChanged", player, slice -> slice.classChanged(player));
    }

    private void forEachGuarded(String step, Player player, Consumer<PlayerLifecycle> call) {
        for (PlayerLifecycle slice : slices) {
            try {
                call.accept(slice);
            } catch (RuntimeException | StackOverflowError | LinkageError e) {
                log.error("{} failed in the step {} of {}", slice, step, player, e);
            }
        }
    }

    private enum Entered {
        INSTANCE
    }
}
