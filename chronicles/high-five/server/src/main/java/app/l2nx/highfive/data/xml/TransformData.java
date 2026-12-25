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
package app.l2nx.highfive.data.xml;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.transform.AdditionalItemHolder;
import app.l2nx.highfive.entity.actor.transform.AdditionalSkillHolder;
import app.l2nx.highfive.entity.actor.transform.Transform;
import app.l2nx.highfive.entity.actor.transform.TransformLevelData;
import app.l2nx.highfive.entity.actor.transform.TransformTemplate;
import app.l2nx.highfive.entity.actor.transform.Transformations;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * @author UnAfraid
 */
@Slf4j
public class TransformData implements IXmlReader {
    private IdFiles ids;
    private Map<Integer, Transform> transformData = Map.of();
    private Map<Integer, Transform> loadingTransformData;

    protected TransformData() {
        load();
    }

    @Override
    public void load() {
        ids = new IdFiles();
        loadingTransformData = new HashMap<>();
        parseDatapackDirectory("data/stats/transformations", false);
        transformData = Map.copyOf(loadingTransformData);
        loadingTransformData = null;
        ids = null;
        log.info("Loaded {} transform templates.", transformData.size());
    }

    @Override
    public void parseDocument(Document document, File file) {
        for (Node n = document.getFirstChild(); n != null; n = n.getNextSibling()) {
            if ("list".equalsIgnoreCase(n.getNodeName())) {
                for (Node d = n.getFirstChild(); d != null; d = d.getNextSibling()) {
                    if ("transform".equalsIgnoreCase(d.getNodeName())) {
                        NamedNodeMap attrs = d.getAttributes();
                        final StatSet set = new StatSet();
                        for (int i = 0; i < attrs.getLength(); i++) {
                            final Node att = attrs.item(i);
                            set.set(att.getNodeName(), att.getNodeValue());
                        }

                        final Transform transform = new Transform(set);
                        for (Node cd = d.getFirstChild(); cd != null; cd = cd.getNextSibling()) {
                            final boolean isMale = "Male".equalsIgnoreCase(cd.getNodeName());
                            if ("Male".equalsIgnoreCase(cd.getNodeName())
                                    || "Female".equalsIgnoreCase(cd.getNodeName())) {
                                TransformTemplate templateData = null;
                                for (Node z = cd.getFirstChild(); z != null; z = z.getNextSibling()) {
                                    switch (z.getNodeName()) {
                                        case "common": {
                                            for (Node s = z.getFirstChild(); s != null; s = s.getNextSibling()) {
                                                switch (s.getNodeName()) {
                                                    case "base":
                                                    case "stats":
                                                    case "defense":
                                                    case "magicDefense":
                                                    case "collision":
                                                    case "moving": {
                                                        attrs = s.getAttributes();
                                                        for (int i = 0; i < attrs.getLength(); i++) {
                                                            final Node att = attrs.item(i);
                                                            set.set(att.getNodeName(), att.getNodeValue());
                                                        }
                                                        break;
                                                    }
                                                }
                                            }

                                            templateData = new TransformTemplate(set);
                                            transform.setTemplate(isMale, templateData);
                                            break;
                                        }
                                        case "skills": {
                                            if (templateData == null) {
                                                templateData = new TransformTemplate(set);
                                                transform.setTemplate(isMale, templateData);
                                            }

                                            for (Node s = z.getFirstChild(); s != null; s = s.getNextSibling()) {
                                                if ("skill".equals(s.getNodeName())) {
                                                    attrs = s.getAttributes();
                                                    final int skillId = parseInteger(attrs, "id");
                                                    final int skillLevel = parseInteger(attrs, "level");
                                                    templateData.addSkill(new SkillHolder(skillId, skillLevel));
                                                }
                                            }
                                            break;
                                        }
                                        case "actions": {
                                            if (templateData == null) {
                                                templateData = new TransformTemplate(set);
                                                transform.setTemplate(isMale, templateData);
                                            }

                                            set.set("actions", z.getTextContent());
                                            templateData.setActions(Arrays.stream(set.getIntArray("actions", " "))
                                                    .boxed()
                                                    .toList());
                                            break;
                                        }
                                        case "additionalSkills": {
                                            if (templateData == null) {
                                                templateData = new TransformTemplate(set);
                                                transform.setTemplate(isMale, templateData);
                                            }

                                            for (Node s = z.getFirstChild(); s != null; s = s.getNextSibling()) {
                                                if ("skill".equals(s.getNodeName())) {
                                                    attrs = s.getAttributes();
                                                    final int skillId = parseInteger(attrs, "id");
                                                    final int skillLevel = parseInteger(attrs, "level");
                                                    final int minLevel = parseInteger(attrs, "minLevel");
                                                    templateData.addAdditionalSkill(
                                                            new AdditionalSkillHolder(skillId, skillLevel, minLevel));
                                                }
                                            }
                                            break;
                                        }
                                        case "items": {
                                            if (templateData == null) {
                                                templateData = new TransformTemplate(set);
                                                transform.setTemplate(isMale, templateData);
                                            }

                                            for (Node s = z.getFirstChild(); s != null; s = s.getNextSibling()) {
                                                if ("item".equals(s.getNodeName())) {
                                                    attrs = s.getAttributes();
                                                    final int itemId = parseInteger(attrs, "id");
                                                    final boolean allowed = parseBoolean(attrs, "allowed");
                                                    templateData.addAdditionalItem(
                                                            new AdditionalItemHolder(itemId, allowed));
                                                }
                                            }
                                            break;
                                        }
                                        case "levels": {
                                            if (templateData == null) {
                                                templateData = new TransformTemplate(set);
                                                transform.setTemplate(isMale, templateData);
                                            }

                                            final StatSet levelsSet = new StatSet();
                                            for (Node s = z.getFirstChild(); s != null; s = s.getNextSibling()) {
                                                if ("level".equals(s.getNodeName())) {
                                                    attrs = s.getAttributes();
                                                    for (int i = 0; i < attrs.getLength(); i++) {
                                                        final Node att = attrs.item(i);
                                                        levelsSet.set(att.getNodeName(), att.getNodeValue());
                                                    }
                                                }
                                            }

                                            templateData.addLevelData(new TransformLevelData(levelsSet));
                                            break;
                                        }
                                    }
                                }
                            }
                        }

                        ids.add(transform.getId(), file);
                        loadingTransformData.put(transform.getId(), transform);
                    }
                }
            }
        }
    }

    public Transform getTransform(int id) {
        return transformData.get(id);
    }

    public boolean transformPlayer(int id, Player player) {
        final Transform transform = getTransform(id);
        if (transform != null) {
            Transformations.begin(player, transform);
        }

        return transform != null;
    }

    public static TransformData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final TransformData INSTANCE = new TransformData();
    }
}
