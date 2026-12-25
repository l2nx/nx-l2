/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.scripts.ai.others.NpcBuffers;

import app.l2nx.highfive.data.xml.IXmlReader;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.mechanics.skill.targets.AffectObject;
import app.l2nx.highfive.mechanics.skill.targets.AffectScope;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import lombok.Builder;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.Node;

/**
 * Which NPC gives which buff, and how often.
 *
 * @author UnAfraid
 */
@Slf4j
final class NpcBuffersData implements IXmlReader {
    private final Map<Integer, NpcBuff> buffs = new HashMap<>();

    @Builder(toBuilder = true)
    record NpcBuff(SkillHolder skill, Duration period, AffectScope scope, AffectObject object) {}

    NpcBuffersData() {
        load();
    }

    @Override
    public void load() {
        parseDatapackFile("data/scripts/ai/others/NpcBuffers/NpcBuffersData.xml");
        log.info("Loaded {} buffers data.", buffs.size());
    }

    @Override
    public void parseDocument(Document document, File file) {
        forEach(document.getDocumentElement(), "npc", npc -> {
            final int npcId = parseInteger(npc.getAttributes(), "id");
            forEach(npc, "skill", skill -> putOnce(buffs, npcId, buffOf(skill)));
        });
    }

    private NpcBuff buffOf(Node skill) {
        final StatSet attributes = new StatSet(parseAttributes(skill));
        return NpcBuff.builder()
                .skill(new SkillHolder(attributes.getInt("id"), attributes.getInt("level")))
                .period(Duration.ofSeconds(attributes.getInt("delay")))
                .scope(attributes.getEnum("affectScope", AffectScope.class))
                .object(attributes.getEnum("affectObject", AffectObject.class))
                .build();
    }

    int[] npcIds() {
        return buffs.keySet().stream().mapToInt(Integer::intValue).toArray();
    }

    NpcBuff buffOf(int npcId) {
        return buffs.get(npcId);
    }
}
