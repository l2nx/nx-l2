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
package app.l2nx.highfive.util;

import app.l2nx.highfive.data.xml.EnchantSkillGroupsData;
import app.l2nx.highfive.mechanics.conditions.Condition;
import app.l2nx.highfive.mechanics.skill.EffectScope;
import app.l2nx.highfive.mechanics.skill.Skill;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.Getter;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * @author mkizub, Mobius
 */
public class DocumentSkill extends DocumentBase {
    private static final int ENCHANT_ROUTES = 8;

    /** By the name in lower case, as {@link #nameOf} gives it. */
    private static final Map<String, EffectScope> SCOPES = Map.of(
            "starteffects", EffectScope.START,
            "channelingeffects", EffectScope.CHANNELING,
            "pveeffects", EffectScope.PVE,
            "pvpeffects", EffectScope.PVP,
            "endeffects", EffectScope.END,
            "selfeffects", EffectScope.SELF);

    private CurrentSkill currentSkill;

    @Getter
    private final List<Skill> skills = new ArrayList<>();

    private static class CurrentSkill {
        private int id;
        private String name;
        private int lastLevel;
        private List<Node> elements;
        private StatSet numbers;

        /** The place in the tables that conditions and effects are read from, the first is 1. */
        private int tableLevel;

        private final List<Skill> levels = new ArrayList<>();
    }

    public DocumentSkill(File file) {
        super(file);
    }

    @Override
    protected StatSet getStatSet() {
        return currentSkill.numbers;
    }

    @Override
    protected String getTableValue(String name) {
        return getTableValue(name, currentSkill.tableLevel);
    }

    @Override
    protected String getTableValue(String name, int idx) {
        return tables.get(name)[idx - 1];
    }

    @Override
    protected void parseDocument(Document document) {
        for (Node n = document.getFirstChild(); n != null; n = n.getNextSibling()) {
            if ("list".equalsIgnoreCase(n.getNodeName())) {
                for (Node d = n.getFirstChild(); d != null; d = d.getNextSibling()) {
                    if ("skill".equalsIgnoreCase(d.getNodeName())) {
                        read(d);
                        resetTable();
                    }
                }
            } else if ("skill".equalsIgnoreCase(n.getNodeName())) {
                read(n);
            }
        }
    }

    private void read(Node skill) {
        currentSkill = new CurrentSkill();
        try {
            parseSkill(skill);
        } catch (Exception e) {
            throw new IllegalArgumentException(
                    "the skill " + currentSkill.id + ": " + ExceptionUtils.getRootCauseMessage(e), e);
        }
        skills.addAll(currentSkill.levels);
    }

    private void parseSkill(Node skill) {
        final NamedNodeMap attributes = skill.getAttributes();
        final int id = Integer.parseInt(attributes.getNamedItem("id").getNodeValue());
        final String name = attributes.getNamedItem("name").getNodeValue();
        final int lastLevel = Integer.parseInt(attributes.getNamedItem("levels").getNodeValue());
        final int[] stepsByRoute = registerEnchantRoutes(attributes, id, lastLevel);

        currentSkill.id = id;
        currentSkill.name = name;
        currentSkill.lastLevel = lastLevel;
        currentSkill.elements = elementsOf(skill);
        readTables();

        for (int level = 1; level <= lastLevel; level++) {
            currentSkill.levels.add(readLevel(level));
        }

        for (int route = 1; route <= ENCHANT_ROUTES; route++) {
            for (int step = 1; step <= stepsByRoute[route - 1]; step++) {
                currentSkill.levels.add(readEnchantLevel(route, step));
            }
        }
    }

    /** @return the number of steps of each route, 0 for one that the skill does not have */
    private static int[] registerEnchantRoutes(NamedNodeMap attributes, int skillId, int lastLevel) {
        final int[] stepsByRoute = new int[ENCHANT_ROUTES];
        for (int route = 1; route <= ENCHANT_ROUTES; route++) {
            final Node group = attributes.getNamedItem("enchantGroup" + route);
            if (group != null) {
                stepsByRoute[route - 1] = EnchantSkillGroupsData.getInstance()
                        .addNewRouteForSkill(skillId, lastLevel, route, Integer.parseInt(group.getNodeValue()));
            }
        }

        return stepsByRoute;
    }

    private static List<Node> elementsOf(Node skill) {
        final List<Node> elements = new ArrayList<>();
        for (Node n = skill.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n.getNodeType() == Node.ELEMENT_NODE) {
                elements.add(n);
            }
        }

        return elements;
    }

    private static String nameOf(Node element) {
        return element.getNodeName().toLowerCase(Locale.ROOT);
    }

    private void readTables() {
        for (Node element : currentSkill.elements) {
            if (nameOf(element).equals("table")) {
                parseTable(element);
            }
        }
    }

    private Skill readLevel(int level) {
        readNumbers(level);
        final Skill skill = new Skill(currentSkill.numbers);

        currentSkill.tableLevel = level;
        for (Node element : currentSkill.elements) {
            readConditionsOrEffects(element, nameOf(element), skill);
        }

        return skill;
    }

    private Skill readEnchantLevel(int route, int step) {
        readEnchantNumbers(route, step);
        final Skill skill = new Skill(currentSkill.numbers);
        readEnchantConditionsAndEffects("enchant" + route, step, skill);
        return skill;
    }

    private void readNumbers(int level) {
        currentSkill.numbers = numbersOf(level);
        for (Node element : currentSkill.elements) {
            if (isNumber(nameOf(element))) {
                readNumber(element, level, "levelValues", level);
            }
        }
    }

    /** What the route does not name is as at the last level of the skill. */
    private void readEnchantNumbers(int route, int step) {
        currentSkill.numbers = numbersOf((route * 100) + step);
        for (Node element : currentSkill.elements) {
            final String name = nameOf(element);
            if (name.equals("enchant" + route)) {
                parseBeanSet(element, currentSkill.numbers, step);
            } else if (isNumber(name)) {
                readNumber(element, currentSkill.lastLevel, "subLevel" + route + "Values", step);
            }
        }
    }

    private StatSet numbersOf(int level) {
        final StatSet numbers = new StatSet();
        numbers.set("skill_id", currentSkill.id);
        numbers.set("level", level);
        numbers.set("name", currentSkill.name);
        return numbers;
    }

    private static boolean isNumber(String name) {
        return !name.equals("table")
                && !name.equals("conditions")
                && !name.endsWith("effects")
                && !name.startsWith("enchant");
    }

    /**
     * @param level the level that a table or a plain value is read for
     * @param attribute the one that may list the values in the element itself
     * @param place the place of the value in that attribute, the first is 1
     */
    private void readNumber(Node element, int level, String attribute, int place) {
        final Node values = element.getAttributes().getNamedItem(attribute);
        if (nameOf(element).equals("set")) {
            parseBeanSet(element, currentSkill.numbers, level);
        } else if (values == null) {
            parseElementValue(element, currentSkill.numbers, level);
        } else {
            readListedNumber(element, values, place);
        }
    }

    private void readListedNumber(Node element, Node values, int place) {
        final String[] listed = values.getNodeValue().trim().split("\\s+");
        if (place <= listed.length) {
            currentSkill.numbers.set(element.getNodeName().trim(), parseValue(listed[place - 1]));
        }
    }

    private static Object parseValue(String value) {
        final String val = value.trim();
        if (val.equalsIgnoreCase("true")) {
            return Boolean.TRUE;
        }

        if (val.equalsIgnoreCase("false")) {
            return Boolean.FALSE;
        }

        try {
            return Long.valueOf(val);
        } catch (NumberFormatException e) {
            // Not an integral value.
        }

        try {
            return Float.valueOf(val);
        } catch (NumberFormatException e) {
            return val;
        }
    }

    /** Each kind that the route does not name is as at the last level of the skill. */
    private void readEnchantConditionsAndEffects(String enchant, int step, Skill skill) {
        final Set<String> names =
                currentSkill.elements.stream().map(DocumentSkill::nameOf).collect(Collectors.toSet());

        currentSkill.tableLevel = step;
        for (Node element : currentSkill.elements) {
            final String name = nameOf(element);
            if (name.startsWith(enchant)) {
                readConditionsOrEffects(element, name.substring(enchant.length()), skill);
            }
        }

        currentSkill.tableLevel = currentSkill.lastLevel;
        for (Node element : currentSkill.elements) {
            final String name = nameOf(element);
            if (!names.contains(enchant + name)) {
                readConditionsOrEffects(element, name, skill);
            }
        }
    }

    /** @param kind the name of the element without its route; an element of another kind is passed over */
    private void readConditionsOrEffects(Node element, String kind, Skill skill) {
        if (kind.equals("conditions")) {
            readConditions(element, skill);
        } else if (kind.equals("effects")) {
            parseTemplate(element, skill);
        } else if (SCOPES.containsKey(kind)) {
            parseTemplate(element, skill, SCOPES.get(kind));
        }
    }

    private void readConditions(Node conditions, Skill skill) {
        final Condition condition = parseCondition(conditions.getFirstChild(), skill);
        final Node msg = conditions.getAttributes().getNamedItem("msg");
        final Node msgId = conditions.getAttributes().getNamedItem("msgId");
        if ((condition != null) && (msg != null)) {
            condition.setMessage(msg.getNodeValue());
        } else if ((condition != null) && (msgId != null)) {
            condition.setMessageId(Integer.decode(getValue(msgId.getNodeValue(), null)));
            final Node addName = conditions.getAttributes().getNamedItem("addName");
            if ((addName != null) && (Integer.decode(getValue(msgId.getNodeValue(), null)) > 0)) {
                condition.addName();
            }
        }

        skill.attach(condition, false);
    }
}
