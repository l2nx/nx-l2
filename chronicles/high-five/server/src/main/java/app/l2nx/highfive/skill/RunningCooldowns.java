/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** What a creature may not use now. A cooldown of a skill that is over stays until the next one of that skill. */
final class RunningCooldowns {
    final Int2ObjectOpenHashMap<SkillCooldown> skills = new Int2ObjectOpenHashMap<>();
    /** By the id of the item: its handle passes to another one minutes after it is used up. */
    final Map<UUID, ItemCooldown> items = new HashMap<>();
    /** Reuse hash of a skill, and the last millisecond of game time it is held back at. */
    final Int2LongOpenHashMap heldBack = new Int2LongOpenHashMap();

    boolean allOff;
}
