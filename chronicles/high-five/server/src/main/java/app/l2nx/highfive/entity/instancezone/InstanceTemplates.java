/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.entity.instancezone;

import app.l2nx.highfive.data.holders.InstanceReenterTimeHolder;
import app.l2nx.highfive.data.xml.IXmlReader;
import app.l2nx.highfive.data.xml.IdFiles;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.instancezone.InstanceTemplate.InstanceNpc;
import app.l2nx.highfive.entity.instancezone.InstanceTemplate.InstanceTemplateBuilder;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.io.File;
import java.time.DayOfWeek;
import java.util.Locale;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/** The templates of {@code data/instances}, all of them in memory: an instance is made while the world runs. */
public final class InstanceTemplates implements IXmlReader {
    private final IdFiles ids = new IdFiles();
    private static final String VALUE = "val";

    private final Int2ObjectMap<InstanceTemplate> templates = new Int2ObjectOpenHashMap<>();

    @Override
    public void load() {
        parseDatapackDirectory("data/instances", true);
    }

    public int size() {
        return templates.size();
    }

    /** @return {@code false} when there is no such template */
    public boolean applyTo(Instance instance, int id) {
        final InstanceTemplate template = templates.get(id);
        if (template == null) {
            return false;
        }
        instance.apply(template);
        return true;
    }

    @Override
    public void parseDocument(Document document, File file) {
        forEach(document, "instance", node -> {
            final InstanceTemplate template = templateOf(node);
            ids.add(template.id(), file);
            templates.put(template.id(), template);
        });
    }

    private InstanceTemplate templateOf(Node node) {
        final NamedNodeMap attributes = node.getAttributes();
        final Integer ejectSeconds = parseInteger(attributes, "ejectTime", null);
        final boolean randomWalk = parseBoolean(attributes, "allowRandomWalk", true);
        final InstanceTemplateBuilder template = InstanceTemplate.NONE.toBuilder()
                .id(parseInteger(attributes, "id"))
                .ejectMillis(ejectSeconds == null ? null : ejectSeconds * 1_000);
        forEach(node, IXmlReader::isNode, child -> readInto(template, child, randomWalk));
        return template.build();
    }

    private void readInto(InstanceTemplateBuilder template, Node node, boolean randomWalk) {
        final NamedNodeMap attributes = node.getAttributes();
        switch (node.getNodeName().toLowerCase(Locale.ROOT)) {
            case "activitytime" -> template.activityMinutes(parseInteger(attributes, VALUE));
            case "allowsummon" -> template.summonAllowed(parseBoolean(attributes, VALUE));
            case "emptydestroytime" -> template.emptyMillis(parseLong(attributes, VALUE) * 1_000);
            case "showtimer" ->
                template.timerShown(parseBoolean(attributes, VALUE))
                        .timerIncreases(parseBoolean(attributes, "increase", true))
                        .timerText(parseString(attributes, "text", null));
            case "pvpinstance" -> template.pvP(parseBoolean(attributes, VALUE));
            case "doorlist" -> forEach(node, "door", door -> template.doorId(parseInteger(door.getAttributes(), "id")));
            case "spawnlist" -> forEach(node, "group", group -> readGroup(template, group, randomWalk));
            case "exitpoint" -> template.exit(placeOf(node));
            case "spawnpoints" -> forEach(node, "Location", place -> template.entry(placeOf(place)));
            case "reenter" -> {
                template.reenterType(
                        parseEnum(attributes, InstanceReenterType.class, "additionStyle", InstanceReenterType.NONE));
                forEach(node, "reset", reset -> template.reenterTime(reenterTimeOf(reset.getAttributes())));
            }
            case "removebuffs" -> {
                template.removeBuffType(
                        parseEnum(attributes, InstanceRemoveBuffType.class, "type", InstanceRemoveBuffType.NONE));
                forEach(node, "skill", skill -> template.buffException(parseInteger(skill.getAttributes(), "id")));
            }
            default -> throw new IllegalArgumentException("An instance has no " + node.getNodeName());
        }
    }

    private void readGroup(InstanceTemplateBuilder template, Node group, boolean randomWalk) {
        final String name = parseString(group.getAttributes(), "name");
        forEach(group, "npc", npc -> {
            final NamedNodeMap attributes = npc.getAttributes();
            template.npc(InstanceNpc.builder()
                    .group(name)
                    .npcId(parseInteger(attributes, "id"))
                    .x(parseInteger(attributes, "x"))
                    .y(parseInteger(attributes, "y"))
                    .z(parseInteger(attributes, "z"))
                    .heading(parseInteger(attributes, "heading", 0))
                    .respawn(parseInteger(attributes, "respawn", 0))
                    .respawnRandom(parseInteger(attributes, "respawnRandom", 0))
                    .killDelayMillis(parseInteger(attributes, "onKillDelay", -1))
                    .randomWalk(parseBoolean(attributes, "allowRandomWalk", randomWalk))
                    .build());
        });
    }

    private Location placeOf(Node node) {
        final NamedNodeMap attributes = node.getAttributes();
        return new Location(
                parseInteger(attributes, "x"), parseInteger(attributes, "y"), parseInteger(attributes, "z"));
    }

    private InstanceReenterTimeHolder reenterTimeOf(NamedNodeMap attributes) {
        final Long millis = parseLong(attributes, "time", null);
        final String day = parseString(attributes, "day", null);
        return millis == null
                ? new InstanceReenterTimeHolder(
                        day == null ? null : DayOfWeek.valueOf(day.toUpperCase(Locale.ROOT)),
                        parseInteger(attributes, "hour", -1),
                        parseInteger(attributes, "minute", -1))
                : new InstanceReenterTimeHolder(millis);
    }
}
