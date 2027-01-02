/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.item;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.item.enums.ItemSkillType;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Comment;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/** The comment of an item is the hint the client shows for it. */
class ItemBonusesOfTheDatapackTest {
    private static final String SOUL_CRYSTAL = "<Soul Crystal Enhancement>";
    private static final String ABILITY = "Special Ability: ";

    /** Critical rate against players only: no skill gives it, and no player can get the weapon. */
    private static final int METEOR_SHOWER_P_FOCUS = 4758;

    private static final Set<String> BOSS_JEWELS = Set.of(
            "icon.accessory_earring_of_antaras_i00",
            "icon.accessory_necklace_of_valakas_i00",
            "icon.accessory_ring_of_baium_i00",
            "icon.accessory_earring_of_zaken_i00",
            "icon.accessory_ring_of_queen_ant_i00",
            "icon.accessory_earring_of_orfen_i00",
            "icon.accessory_ring_of_core_i00");

    private static List<WeaponRow> weapons;
    private static Map<String, WeaponRow> byName;

    private record GivenSkill(String name, String type) {}

    private record WeaponRow(int id, String name, String hint, Map<String, String> sets, List<GivenSkill> skills) {
        int number(String set, int part) {
            return Integer.parseInt(sets.get(set).split(";")[part]);
        }

        boolean has(String skill) {
            return skills.stream().anyMatch(given -> letters(given.name()).equals(letters(skill)));
        }

        boolean hasOneOf(ItemSkillType type) {
            return skills.stream().anyMatch(given -> given.type().equals(type.name()));
        }

        String ability() {
            return name.substring(name.lastIndexOf(" - ") + 3);
        }

        /** "Hell Hound - Earth - Quick Recovery" is a Hell Hound. */
        WeaponRow plain() {
            return byName.get(name.split(" - ")[0].replace(" {PvP}", ""));
        }
    }

    @BeforeAll
    static void read() throws IOException {
        final Map<String, String> skillNames = new HashMap<>();
        rows("data/stats/skills", "skill")
                .forEach(skill -> skillNames.put(skill.getAttribute("id"), skill.getAttribute("name")));
        weapons = rows("data/stats/items", "item").stream()
                .filter(item -> item.getAttribute("type").equals("Weapon"))
                .map(item -> weapon(item, skillNames))
                .toList();
        byName = new HashMap<>();
        weapons.forEach(weapon -> byName.putIfAbsent(weapon.name(), weapon));
    }

    @Test
    void weapon_shouldHaveTheBonusOfItsSoulCrystal() {
        final List<WeaponRow> withACrystal = weapons.stream()
                .filter(weapon -> weapon.hint().contains(SOUL_CRYSTAL))
                .toList();

        assertThat(withACrystal).hasSizeGreaterThan(1_000);
        assertThat(withACrystal)
                .filteredOn(weapon -> !hasItsBonus(weapon))
                .extracting(WeaponRow::id)
                .containsExactly(METEOR_SHOWER_P_FOCUS);
    }

    @Test
    void weapon_shouldHaveTheBonusItsHintPromisesFromFourOn() {
        final List<WeaponRow> promising = weapons.stream()
                .filter(weapon -> weapon.hint().toLowerCase(Locale.ROOT).contains("enchanted to 4 or more"))
                .toList();

        assertThat(promising).hasSizeGreaterThan(300);
        assertThat(promising)
                .filteredOn(weapon -> !weapon.hasOneOf(ItemSkillType.EQUIPPED_ENCHANT))
                .extracting(WeaponRow::id)
                .isEmpty();
    }

    /** A jewel that is lent for some days looks as the one of the boss does, and does what it does. */
    @Test
    void jewelOfABoss_shouldHaveTheSkillOfItsKin() throws IOException {
        final List<Element> jewels = rows("data/stats/items", "item").stream()
                .filter(item -> icon(item) != null && BOSS_JEWELS.contains(icon(item)))
                .toList();

        assertThat(jewels).hasSizeGreaterThan(BOSS_JEWELS.size());
        assertThat(jewels)
                .filteredOn(jewel -> children(jewel, "skills").findAny().isEmpty())
                .extracting(jewel -> jewel.getAttribute("id"))
                .isEmpty();
    }

    private static String icon(Element item) {
        return children(item, "set")
                .filter(set -> set.getAttribute("name").equals("icon"))
                .map(set -> set.getAttribute("val"))
                .findFirst()
                .orElse(null);
    }

    private static boolean hasItsBonus(WeaponRow weapon) {
        return switch (weapon.ability()) {
            case "Miser" -> weapon.sets().containsKey("reduced_soulshot");
            case "Cheap Shot" -> weapon.sets().containsKey("reduced_mp_consume") || weapon.has(ABILITY + "Cheap Shot");
            case "Quick Recovery" ->
                weapon.number("reuse_delay", 0) < weapon.plain().number("reuse_delay", 0);
            case "Towering Blow" ->
                weapon.number("damage_range", 2) > weapon.plain().number("damage_range", 2);
            case "Wide Blow", "Wild Blow" ->
                weapon.number("damage_range", 3) > weapon.plain().number("damage_range", 3);
            case "Mortal Strike" -> weapon.has(ABILITY + "Mighty Mortal");
            default ->
                // "Magic Hold" casts Dryad Root.
                weapon.hint().contains("when using a magic skill")
                        ? weapon.hasOneOf(ItemSkillType.ON_MAGIC_SKILL_CAST)
                        : weapon.has(ABILITY + weapon.ability());
        };
    }

    // Some skills are called "Crtical".
    private static String letters(String name) {
        return name.toLowerCase(Locale.ROOT).replace("crtical", "critical").replaceAll("[^a-z]", "");
    }

    private static WeaponRow weapon(Element item, Map<String, String> skillNames) {
        final Map<String, String> sets = new HashMap<>();
        children(item, "set").forEach(set -> sets.put(set.getAttribute("name"), set.getAttribute("val")));
        final List<GivenSkill> skills = children(item, "skills")
                .flatMap(given -> children(given, "skill"))
                .map(skill -> new GivenSkill(skillNames.get(skill.getAttribute("id")), skill.getAttribute("type")))
                .toList();
        final String hint = nodes(item.getChildNodes())
                .filter(Comment.class::isInstance)
                .map(Node::getNodeValue)
                .collect(Collectors.joining(" "));
        return new WeaponRow(Integer.parseInt(item.getAttribute("id")), item.getAttribute("name"), hint, sets, skills);
    }

    private static List<Element> rows(String directory, String tag) throws IOException {
        try (Stream<Path> files = Files.list(Path.of(directory))) {
            return files.map(Path::toFile)
                    .filter(file -> file.getName().endsWith(".xml"))
                    .flatMap(file -> children(withComments(file).getDocumentElement(), tag))
                    .toList();
        }
    }

    private static Stream<Element> children(Element parent, String tag) {
        return nodes(parent.getChildNodes())
                .filter(node -> node.getNodeName().equals(tag))
                .map(Element.class::cast);
    }

    private static Stream<Node> nodes(NodeList nodes) {
        return IntStream.range(0, nodes.getLength()).mapToObj(nodes::item);
    }

    // The reader of the server leaves the comments out.
    private static Document withComments(File file) {
        try {
            return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot read " + file, e);
        }
    }
}
