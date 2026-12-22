/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.SkillLevel;
import app.l2nx.load.app.integration.crash.model.SkillPrice;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/** What each level of a skill costs by the skill trees of the datapack: the server is not asked what it should have taken. */
record SkillPrices(Map<SkillLevel, SkillPrice> prices) {
    SkillPrices {
        prices = Map.copyOf(prices);
    }

    /** The class of {@link LearnClient} and the classes before it. */
    static SkillPrices ofTheClass(Path gameDistribution) throws IOException {
        return read(
                gameDistribution, "StartingClass/HumanFighter.xml", "1stClass/Warrior.xml", "2ndClass/Gladiator.xml");
    }

    static SkillPrices ofTheClan(Path gameDistribution) throws IOException {
        return read(gameDistribution, "pledgeSkillTree.xml");
    }

    private static SkillPrices read(Path gameDistribution, String... files) throws IOException {
        final Path trees = gameDistribution.resolve("data/stats/players/skillTrees");
        final Map<SkillLevel, SkillPrice> prices = new HashMap<>();
        for (String file : files) {
            for (Element skill : elements(trees.resolve(file), "skill")) {
                final Map<Integer, Long> items = new HashMap<>();
                for (Element item : elements(skill.getElementsByTagName("item"))) {
                    items.merge(number(item, "id"), (long) number(item, "count"), Long::sum);
                }
                prices.put(
                        new SkillLevel(number(skill, "skillId"), number(skill, "skillLevel")),
                        new SkillPrice(skill.hasAttribute("levelUpSp") ? number(skill, "levelUpSp") : 0, items));
            }
        }
        return new SkillPrices(prices);
    }

    private static List<Element> elements(Path file, String tag) throws IOException {
        try {
            return elements(DocumentBuilderFactory.newInstance()
                    .newDocumentBuilder()
                    .parse(file.toFile())
                    .getElementsByTagName(tag));
        } catch (ParserConfigurationException | SAXException e) {
            throw new IOException("Cannot read " + file, e);
        }
    }

    private static List<Element> elements(NodeList nodes) {
        return IntStream.range(0, nodes.getLength())
                .mapToObj(nodes::item)
                .map(Element.class::cast)
                .toList();
    }

    private static int number(Element element, String attribute) {
        return Integer.parseInt(element.getAttribute(attribute));
    }

    boolean costsItems(SkillLevel level) {
        final SkillPrice price = prices.get(level);
        return price != null && !price.items().isEmpty();
    }

    long points() {
        return prices.values().stream().mapToLong(SkillPrice::points).sum();
    }

    /** Of the skills at these levels, with every level below. */
    long points(Collection<SkillLevel> skills) {
        return paid(skills).mapToLong(SkillPrice::points).sum();
    }

    /** Of all levels. */
    Map<Integer, Long> items() {
        return items(prices.values().stream());
    }

    /** Of the skills at these levels, with every level below. */
    Map<Integer, Long> items(Collection<SkillLevel> skills) {
        return items(paid(skills));
    }

    private Stream<SkillPrice> paid(Collection<SkillLevel> skills) {
        return skills.stream()
                .flatMap(skill -> IntStream.rangeClosed(1, skill.level())
                        .mapToObj(level -> prices.get(new SkillLevel(skill.skillId(), level))))
                .filter(price -> price != null);
    }

    private static Map<Integer, Long> items(Stream<SkillPrice> prices) {
        final Map<Integer, Long> items = new HashMap<>();
        prices.forEach(price -> price.items().forEach((id, count) -> items.merge(id, count, Long::sum)));
        return items;
    }
}
