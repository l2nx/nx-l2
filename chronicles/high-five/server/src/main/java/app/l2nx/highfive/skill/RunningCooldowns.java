/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;

/** What a creature may not use now. A cooldown that is over stays until the next one of its skill or item. */
final class RunningCooldowns {
    final Int2ObjectOpenHashMap<SkillCooldown> skills = new Int2ObjectOpenHashMap<>();
    final Int2ObjectOpenHashMap<ItemCooldown> items = new Int2ObjectOpenHashMap<>();
    /** Reuse hash of a skill, and the last millisecond of game time it is held back at. */
    final Int2LongOpenHashMap heldBack = new Int2LongOpenHashMap();

    boolean allOff;
}
