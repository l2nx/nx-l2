/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import app.l2nx.highfive.boot.integration.recording.WornRecord.Given;
import app.l2nx.highfive.data.holders.ArmorSet;
import app.l2nx.highfive.data.xml.ArmorSetData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.data.xml.TransformData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.transform.Transformations;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.mechanics.options.Augmentation;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.playerclass.PlayedClasses;
import app.l2nx.highfive.subclass.Subclasses;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntPredicate;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Where the order in which items are put on, or two sources of one skill, could make a difference. */
public final class WornScenes {
    private static final int HIGHEST = 85;
    private static final int CHEST = 365;
    private static final int LEGS = 388;
    private static final int HEAD = 512;
    private static final int GLOVES = 5_765;
    private static final int FEET = 5_777;
    private static final int SHIELD = 641;
    private static final int HOLY_SPIRITS_CLOAK = 13_890;
    private static final int BRACELET = 9_592;
    private static final int BRACELET_OF_ONE_SLOT = 9_589;
    private static final int TALISMAN = 9_914;
    private static final int TALISMAN_OF_A_BUFFALO = 10_142;
    private static final int BUFFALO = 103;
    private static final int OTHER_TALISMAN = 9_915;
    private static final int RUNE_OF_30_PERCENT = 20_335;
    /** Gives the same skill as the other one, a level higher. */
    private static final int RUNE_OF_50_PERCENT = 20_336;

    private static final int SWORD = 1;
    private static final int BOW = 13;
    private static final int ARROW = 17;
    /** Has a skill of its own and another one from +4 on. */
    private static final int DUAL_SWORD = 52;
    /** Its skill waits half a minute after the ring is put on. */
    private static final int RING_WITH_A_DELAY = 10_140;

    private static final int RING = 881;
    private static final int OPTION_OF_STATS = 1;
    private static final int OPTION_WITH_AN_ACTIVE = 14_561;
    private static final int OPTION_WITH_A_TRIGGER = 14_568;
    private static final int OPTION_WITH_A_PASSIVE = 14_575;
    private static final int ITEM_WITH_OPTIONS_OF_AN_ENCHANT = 15_383;
    private static final int AGGRESSION = 28;
    private static final int AURA_OF_HATE = 18;
    private static final int TWO_HANDED_WEAPON_MASTERY = 293;
    private static final int DIVINE_WARRIOR = 312;
    private static final int BLESSED_WEAPON_SCROLL_S = 6_577;
    private static final int BLESSED_ARMOR_SCROLL_A = 6_570;

    private WornScenes() {}

    /** @param level of the character: below 76 it may lack the expertise for the grade of an item */
    public record Scene(PlayerClass playerClass, int level, Consumer<WornRecord> wearing) {
        public List<String> play(RecordedFight fight, Function<Player, Map<String, Double>> stats) {
            final WornRecord record = new WornRecord(fight, stats, playerClass, level);
            wearing.accept(record);
            return record.lines();
        }
    }

    public static Map<String, Scene> all(Function<Player, Supplier<Player>> saved) {
        final Map<String, Consumer<WornRecord>> scenes = new LinkedHashMap<>();
        scenes.put("set with its shield last", record -> onAndOff(record, 0, CHEST, LEGS, HEAD, GLOVES, FEET, SHIELD));
        scenes.put("shield then chest of a set", record -> onAndOff(record, 0, SHIELD, CHEST));
        scenes.put("set enchanted to six", record -> onAndOff(record, 6, CHEST, LEGS, HEAD, GLOVES, FEET, SHIELD));
        scenes.put("cloak over a set", WornScenes::cloaked);
        scenes.put("runes in the bag", record -> runes(record, saved));
        scenes.put("rings of two levels", record -> pair(record, 14_592, 15_291));
        scenes.put("earrings of two levels", record -> pair(record, 14_664, 14_801));
        scenes.put("earrings of Zaken", record -> pair(record, 6_659, 21_712));
        scenes.put("two rings with a delay", WornScenes::ringsWithADelay);
        scenes.put("sword and shield with one skill", record -> pair(record, 20_255, 20_266));
        scenes.put("weapon enchanted to three and to four", WornScenes::enchanted);
        scenes.put("enchanting what is worn", WornScenes::enchantedWhileWorn);
        scenes.put("login with a delay that runs", record -> loginAgain(record, saved));
        scenes.put("bow and sword in turns", WornScenes::bowAndSword);
        scenes.put("bracelet with talismans", record -> onAndOff(record, 0, BRACELET, TALISMAN, OTHER_TALISMAN));
        scenes.put("talismans through a login and a change of the class", record -> talismansGoAlong(record, saved));
        scenes.put("talisman in the place of a transformation", WornScenes::talismanEndsATransformation);
        scenes.put("augmentation of every kind", WornScenes::augmented);
        scenes.put("attributes and options of an enchant", WornScenes::withAttributes);
        scenes.put("formal wear over a weapon", record -> onAndOff(record, 0, SWORD, CHEST, 6_408));

        final Map<String, Scene> all = new LinkedHashMap<>();
        scenes.forEach((name, wearing) -> all.put(name, new Scene(PlayerClass.WARRIOR, HIGHEST, wearing)));
        all.put(
                "grade above the expertise",
                new Scene(PlayerClass.WARRIOR, 40, record -> onAndOff(record, 0, SWORD, CHEST, SHIELD, DUAL_SWORD)));
        all.put(
                "active skills of the class in a transformation",
                new Scene(PlayerClass.PHOENIX_KNIGHT, HIGHEST, WornScenes::activeSkillsTransformed));
        all.put(
                "passive skill of the class in a transformation",
                new Scene(PlayerClass.TITAN, HIGHEST, WornScenes::passiveSkillTransformed));
        return all;
    }

    private static void onAndOff(WornRecord record, int enchant, int... templates) {
        final List<Given> items = IntStream.of(templates)
                .mapToObj(template -> record.give(template, 1, enchant))
                .toList();
        items.forEach(item -> record.use("put on " + item.template(), item));
        for (Given item : items) {
            if (record.isWorn(item)) {
                record.use("take off " + item.template(), item);
                record.use("put on again " + item.template(), item);
            }
        }
        for (Given item : items.reversed()) {
            if (record.isWorn(item)) {
                record.use("take off " + item.template(), item);
            }
        }
    }

    /** The set opens the slot of the cloak. */
    private static void cloaked(WornRecord record) {
        record.enterWorld();
        final List<Given> items = IntStream.of(9_416, 9_421, 9_422, 9_423, 9_424, HOLY_SPIRITS_CLOAK)
                .mapToObj(record::give)
                .toList();
        items.forEach(item -> record.use("put on " + item.template(), item));
        record.use("take off the chest", items.getFirst());
    }

    /** The bracelet opens their slots; the skills of a talisman wait after it is put on. */
    private static void talismansGoAlong(WornRecord record, Function<Player, Supplier<Player>> saved) {
        final Given bracelet = record.give(BRACELET);
        final Given talisman = record.give(TALISMAN);
        final Given other = record.give(OTHER_TALISMAN);
        for (Given item : List.of(bracelet, talisman, other)) {
            record.use("put on " + item.template(), item);
        }
        record.waitFor(Duration.ofSeconds(31));
        record.loginAgain(saved);
        final Given afterLogin = record.held(TALISMAN);
        record.use("take off " + TALISMAN, afterLogin);
        record.use("put on again " + TALISMAN, afterLogin);
        record.waitFor(Duration.ofSeconds(31));
        record.happens("change to the same class", player -> Subclasses.change(player, PlayedClasses.BASE_INDEX));
    }

    /** Taking the first one off ends the transformation, and that reckons what is worn while the change still runs. */
    private static void talismanEndsATransformation(WornRecord record) {
        final List<Given> items = IntStream.of(BRACELET_OF_ONE_SLOT, TALISMAN_OF_A_BUFFALO, TALISMAN)
                .mapToObj(record::give)
                .toList();
        record.use("put on the bracelet", items.get(0));
        record.use("put on the talisman of a buffalo", items.get(1));
        record.happens("transform", player -> TransformData.getInstance().transformPlayer(BUFFALO, player));
        record.use("put on another talisman", items.get(2));
    }

    private static void runes(WornRecord record, Function<Player, Supplier<Player>> saved) {
        record.receive(RUNE_OF_50_PERCENT);
        record.receive(RUNE_OF_30_PERCENT);
        record.loginAgain(saved);
        record.lose(RUNE_OF_50_PERCENT);
        record.lose(RUNE_OF_30_PERCENT);
    }

    private static void pair(WornRecord record, int first, int second) {
        final Given one = record.give(first);
        final Given other = record.give(second);
        for (List<Given> order : List.of(List.of(one, other), List.of(other, one))) {
            for (List<Given> back : List.of(order, order.reversed())) {
                order.forEach(item -> record.use("put on " + item.template(), item));
                back.forEach(item -> record.use("take off " + item.template(), item));
            }
        }
    }

    private static void enchanted(WornRecord record) {
        for (int enchant : new int[] {3, 4}) {
            final Given weapon = record.give(DUAL_SWORD, 1, enchant);
            record.use("put on +" + enchant, weapon);
            record.use("take off +" + enchant, weapon);
        }
    }

    private static void enchantedWhileWorn(WornRecord record) {
        final Given weapon = record.give(DUAL_SWORD);
        record.use("put on " + weapon.template(), weapon);
        record.enchant(weapon, 3, 4, BLESSED_WEAPON_SCROLL_S);
        record.use("take off " + weapon.template(), weapon);
        final List<Given> set = IntStream.of(CHEST, LEGS, HEAD, GLOVES, FEET)
                .mapToObj(template -> record.give(template, 1, 6))
                .toList();
        set.forEach(item -> record.use("put on " + item.template(), item));
        record.enchant(set.getFirst(), 3, 4, BLESSED_ARMOR_SCROLL_A);
        record.enchant(set.getFirst(), 5, 6, BLESSED_ARMOR_SCROLL_A);
        record.use("take off " + CHEST, set.getFirst());
        record.use("put on again " + CHEST, set.getFirst());
        record.enchant(set.getFirst(), 6, 0, BLESSED_ARMOR_SCROLL_A);
    }

    private static void loginAgain(WornRecord record, Function<Player, Supplier<Player>> saved) {
        final Given ring = record.give(RING_WITH_A_DELAY);
        final Given chest = record.give(CHEST);
        final Given shield = record.give(SHIELD);
        for (Given item : List.of(ring, shield, chest)) {
            record.use("put on " + item.template(), item);
        }
        record.waitFor(Duration.ofSeconds(10));
        record.loginAgain(saved);
        record.waitFor(Duration.ofSeconds(30));
        record.loginAgain(saved);
    }

    /** Two rings share the options: one of a passive skill and one of an active skill. */
    private static void augmented(WornRecord record) {
        final Given weapon = record.give(DUAL_SWORD);
        final Given ring = record.give(RING);
        final Given other = record.give(RING);
        record.happens("augment", _ -> {
            weapon.item().setAugmentation(new Augmentation((OPTION_OF_STATS << 16) + OPTION_WITH_A_TRIGGER));
            ring.item().setAugmentation(new Augmentation((OPTION_WITH_AN_ACTIVE << 16) + OPTION_WITH_A_PASSIVE));
            other.item().setAugmentation(new Augmentation((OPTION_WITH_AN_ACTIVE << 16) + OPTION_WITH_A_PASSIVE));
        });
        for (Given item : List.of(weapon, ring, other)) {
            record.use("put on " + item.template(), item);
        }
        for (Given item : List.of(ring, other, weapon)) {
            record.use("take off " + item.template(), item);
        }
    }

    private static void withAttributes(WornRecord record) {
        final Given weapon = record.give(DUAL_SWORD);
        final Given chest = record.give(CHEST);
        record.happens("put attributes on", _ -> {
            weapon.item().setElementAttr(Elementals.FIRE, 150);
            chest.item().setElementAttr(Elementals.WATER, 60);
            chest.item().setElementAttr(Elementals.HOLY, 30);
        });
        final Given withOptions = record.give(ITEM_WITH_OPTIONS_OF_AN_ENCHANT, 1, 4);
        final List<Given> items = List.of(weapon, chest, withOptions);
        items.forEach(item -> record.use("put on " + item.template(), item));
        record.happens("one level more", _ -> withOptions.item().setEnchantLevel(5));
        items.forEach(item -> record.use("take off " + item.template(), item));
    }

    private static void bowAndSword(WornRecord record) {
        record.give(ARROW, 100, 0);
        final Given sword = record.give(SWORD);
        final Given bow = record.give(BOW);
        record.use("bow", bow);
        record.use("sword", sword);
        record.use("bow", bow);
        record.use("no weapon", bow);
    }

    private static List<Integer> everyItem() {
        final ItemData data = ItemData.getInstance();
        return Stream.of(data.getAllArmorsId(), data.getAllWeaponsId(), data.getAllEtcItemsId())
                .flatMap(Collection::stream)
                .filter(id -> isWorn(data.getTemplate(id)))
                .sorted()
                .toList();
    }

    private static boolean isWorn(ItemTemplate template) {
        return template.isEquipable() && (template.getBodyPart() != BodyPart.NONE);
    }

    /** One is learned to the end, the other one enchanted. */
    private static void activeSkillsTransformed(WornRecord record) {
        learn(record, AGGRESSION, 49);
        learn(record, AURA_OF_HATE, 101);
        transformAndBack(record);
    }

    /** Not learned, then learned lower than the level of the transformation, then enchanted. */
    private static void passiveSkillTransformed(WornRecord record) {
        transformAndBack(record);
        for (int level : new int[] {8, 101}) {
            learn(record, TWO_HANDED_WEAPON_MASTERY, level);
            transformAndBack(record);
        }
    }

    private static void learn(WornRecord record, int skill, int level) {
        record.happens(
                "learn " + skill + " " + level,
                player -> LearnedSkills.learn(player, SkillData.getInstance().getSkill(skill, level)));
    }

    private static void transformAndBack(WornRecord record) {
        record.happens("transform", player -> TransformData.getInstance().transformPlayer(DIVINE_WARRIOR, player));
        // The skills come with the list for the client.
        record.waitFor(Duration.ofSeconds(1));
        record.happens("back", Transformations::end);
        record.waitFor(Duration.ofSeconds(1));
    }

    /** Every item on and off by itself; those that do the same share a line. */
    public static List<String> items(RecordedFight fight, Function<Player, Map<String, Double>> stats) {
        final WornRecord record = new WornRecord(fight, stats, PlayerClass.WARRIOR, HIGHEST);
        final Map<String, List<String>> does = new LinkedHashMap<>();
        for (int template : everyItem()) {
            final Given item = record.give(template);
            record.startAnew();
            does.computeIfAbsent(record.onAndOff(item).replace("=" + template + "+", "=it+"), _ -> new ArrayList<>())
                    .add(String.valueOf(template));
            record.destroy(item);
        }
        return does.entrySet().stream()
                .map(entry -> String.join(" ", entry.getValue()) + " | " + entry.getKey())
                .toList();
    }

    private static void ringsWithADelay(WornRecord record) {
        final Given one = record.give(RING_WITH_A_DELAY);
        final Given other = record.give(RING_WITH_A_DELAY);
        record.use("put on the first", one);
        record.waitFor(Duration.ofSeconds(5));
        record.use("put on the second while the skill waits", other);
        record.use("take off the first", one);
        record.waitFor(Duration.ofSeconds(31));
        record.use("put on the first when the skill is ready", one);
        record.waitFor(Duration.ofSeconds(31));
        record.use("take off the first when the skill is ready", one);
        record.use("take off the second", other);
        record.use("put on the second again", other);
    }

    public static List<Scene> sets() {
        return ItemData.getInstance().getAllArmorsId().stream()
                .filter(chest -> ArmorSetData.getInstance().getSet(chest) != null)
                .sorted()
                .map(chest -> new Scene(PlayerClass.WARRIOR, HIGHEST, record -> recordSet(record, chest)))
                .toList();
    }

    /** Its parts in the order of the slots, then the shield, then all of it off again. */
    private static void recordSet(WornRecord record, int chest) {
        final ArmorSet set = ArmorSetData.getInstance().getSet(chest);
        final IntStream parts = IntStream.of(
                        Inventory.PAPERDOLL_CHEST,
                        Inventory.PAPERDOLL_LEGS,
                        Inventory.PAPERDOLL_HEAD,
                        Inventory.PAPERDOLL_GLOVES,
                        Inventory.PAPERDOLL_FEET)
                .flatMap(slot -> firstOf(id -> set.containItem(slot, id)));
        final List<Given> items = IntStream.concat(parts, firstOf(set::containShield))
                .mapToObj(template -> record.give(template, 1, 6))
                .toList();
        items.forEach(item -> record.use(chest + " on " + item.template(), item));
        items.forEach(item -> record.use(chest + " off " + item.template(), item));
    }

    private static IntStream firstOf(IntPredicate fits) {
        return ItemData.getInstance().getAllArmorsId().stream()
                .mapToInt(Integer::intValue)
                .filter(fits)
                .sorted()
                .limit(1);
    }
}
