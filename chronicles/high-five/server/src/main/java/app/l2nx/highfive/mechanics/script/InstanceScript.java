/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.mechanics.script;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceReenterType;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.ReflectionEntry;

/**
 * Abstract base class for instance zone management and player entry handling.<br>
 * Provides core functionality for creating, entering and managing dungeon instances.
 * <ul>
 * <li>Player entry validation and instance creation.</li>
 * <li>Re-entry time management and restrictions.</li>
 * <li>Buff removal handling based on instance configuration.</li>
 * <li>Instance lifecycle management and cleanup.</li>
 * </ul>
 * @author FallenAngel, Mobius
 */
public abstract class InstanceScript extends Script {
    protected InstanceScript() {}

    /**
     * Handles player entry into an instance zone with validation and creation.<br>
     * Creates new instance if player doesn't have one, or enters existing instance.
     * @param player the player attempting to enter
     * @param templateId the instance template identifier
     */
    protected void enterInstance(Player player, int templateId) {
        ReflectionEntry.enter(player, templateId, this::checkConditions, this::onEnterInstance);
    }

    /**
     * Finishes the instance with default duration from configuration.
     * @param world the instance world to finish
     */
    protected void finishInstance(InstanceWorld world) {
        finishInstance(world, (int) GameSettings.REFLECTION.get().closesAfter().toMillis());
    }

    /**
     * Finishes the instance and sets cleanup duration.<br>
     * Handles re-entry time restrictions and instance destruction scheduling.
     * @param world the instance world to finish
     * @param duration the time in seconds before instance destruction
     */
    protected void finishInstance(InstanceWorld world, int duration) {
        final Instance instance = InstanceManager.getInstance().getInstance(world.getInstanceId());
        if (instance.getReenterType() == InstanceReenterType.ON_FINISH) {
            handleReenterTime(world);
        }

        if (duration == 0) {
            InstanceManager.getInstance().destroyInstance(instance.getId());
        } else if (duration > 0) {
            instance.setDuration(duration);
            instance.setEmptyDestroyTime(0);
        }
    }

    /**
     * Calculates and sets re-entry time restrictions for the instance.<br>
     * Supports both fixed time delays and scheduled daily/weekly reset times.
     * @param world the instance world to set re-entry restrictions for
     */
    protected void handleReenterTime(InstanceWorld world) {
        Reentries.lockAll(world);
    }

    /**
     * Removes buffs from all players in the instance world.
     * @param world the instance world containing players to process
     */
    protected void handleRemoveBuffs(InstanceWorld world) {
        ReflectionEntry.removeBuffs(world);
    }

    /**
     * Called when a player enters an instance zone.<br>
     * Must be implemented by subclasses to handle specific instance behavior.
     * @param player the player entering the instance
     * @param world the instance world being entered
     * @param firstEntrance true if this is the first time entering this instance
     */
    protected abstract void onEnterInstance(Player player, InstanceWorld world, boolean firstEntrance);

    /**
     * Validates if a player meets the requirements to enter the instance.
     * @param player the player to validate
     * @return true if the player can enter the instance
     */
    protected boolean checkConditions(Player player) {
        return true;
    }
}
