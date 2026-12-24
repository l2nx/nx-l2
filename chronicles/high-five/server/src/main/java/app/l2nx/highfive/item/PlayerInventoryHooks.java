/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.partition.WorldSystem;
import java.util.List;
import org.springframework.stereotype.Component;

/** What the inventory of a player calls without knowing the slices behind it. */
@Component
public class PlayerInventoryHooks implements WorldSystem {
    // Static bridge for the inventories, which are no beans, bound in the startup pass of the world loop.
    private static PlayerInventoryHooks current = new PlayerInventoryHooks(List.of(), new NobodyGives());

    private final List<PlayerInventoryHook> slices;
    private final ItemSkills skills;

    public PlayerInventoryHooks(List<PlayerInventoryHook> slices, ItemSkills skills) {
        this.slices = List.copyOf(slices);
        this.skills = skills;
    }

    public static PlayerInventoryHooks current() {
        return current;
    }

    @Override
    public void install(Loop loop) {
        current = this;
    }

    public void leaves(Player player, Item item) {
        slices.forEach(slice -> slice.leaves(player, item));
    }

    public boolean allowsToPutOn(Player player) {
        // No stream: asked for each worn item of a character that is loaded.
        for (PlayerInventoryHook slice : slices) {
            if (!slice.allowsToPutOn(player)) {
                return false;
            }
        }
        return true;
    }

    public void weightChanged(Player player) {
        slices.forEach(slice -> slice.weightChanged(player));
    }

    public void wornChanged(Player player) {
        slices.forEach(slice -> slice.wornChanged(player));
    }

    public ItemSkills skills() {
        return skills;
    }

    private static final class NobodyGives implements ItemSkills {
        @Override
        public void give(Player player, GivenSkills given) {
            throw notInstalled(player);
        }

        @Override
        public boolean isCasting(Player player, Item item) {
            throw notInstalled(player);
        }

        private static IllegalStateException notInstalled(Player player) {
            return new IllegalStateException("The skills of the items of " + player + " have nobody to give them: no "
                    + PlayerInventoryHooks.class.getSimpleName() + " is installed");
        }
    }
}
