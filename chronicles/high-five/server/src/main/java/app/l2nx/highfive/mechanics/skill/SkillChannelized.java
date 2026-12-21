/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.mechanics.skill;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.ScratchBuffers.Snapshot;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;

/**
 * @author UnAfraid
 */
@SingleWriter
public class SkillChannelized {
    private final Int2ObjectLinkedOpenHashMap<Int2ObjectLinkedOpenHashMap<Creature>> channelizers =
            new Int2ObjectLinkedOpenHashMap<>();

    public void addChannelizer(int skillId, Creature channelizer) {
        WorldPartition.assertOwner();
        channelizers
                .computeIfAbsent(skillId, _ -> new Int2ObjectLinkedOpenHashMap<>())
                .put(channelizer.getObjectId(), channelizer);
    }

    public void removeChannelizer(int skillId, Creature channelizer) {
        WorldPartition.assertOwner();
        final Int2ObjectLinkedOpenHashMap<Creature> ofSkill = channelizers.get(skillId);
        if (ofSkill != null) {
            ofSkill.remove(channelizer.getObjectId());
        }
    }

    public int getChannerlizersSize(int skillId) {
        WorldPartition.assertOwner();
        final Int2ObjectLinkedOpenHashMap<Creature> ofSkill = channelizers.get(skillId);
        return ofSkill == null ? 0 : ofSkill.size();
    }

    // Aborting a cast removes its channelizer from this map, so the aborts walk a copy.
    public void abortChannelization() {
        WorldPartition.assertOwner();
        try (Snapshot<Creature> all = ScratchBuffers.empty()) {
            for (Int2ObjectLinkedOpenHashMap<Creature> ofSkill : channelizers.values()) {
                all.addAll(ofSkill.values());
            }

            for (Creature channelizer : all) {
                channelizer.abortCast();
            }
        }

        channelizers.clear();
    }

    public boolean isChannelized() {
        WorldPartition.assertOwner();
        for (Int2ObjectLinkedOpenHashMap<Creature> ofSkill : channelizers.values()) {
            if (!ofSkill.isEmpty()) {
                return true;
            }
        }

        return false;
    }
}
