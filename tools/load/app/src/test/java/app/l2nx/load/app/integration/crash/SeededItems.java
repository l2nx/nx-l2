/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Barter;
import app.l2nx.load.app.integration.crash.model.Recipe;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Every item that does not stack has a template of its own, so the wire, the database and the journal know it by the
 * same number.
 */
final class SeededItems {
    static final int PET_COLLAR = 2375;
    /** Food for wolves: only a pet uses it up. */
    static final int PET_FOOD = 2515;
    /** What a pet is seen to do with each piece of it. */
    static final int EATING = 2048;

    static final String PET_NPC_FILE = "12000-12099.xml";
    /** Fresh milk, one of the few stackable items a freight merchant takes. */
    static final int FREIGHT = 14739;

    static final int ADENA = 57;
    static final int PET_OWNERS = 4;

    private static final int WHOLE_ITEMS_PER_CHARACTER = 12;
    private static final int STACK_PER_CHARACTER = 5_000;
    /** Enough for the fees of a run. */
    private static final int ADENA_PER_CHARACTER = 1_000_000;
    /** Adena, arrows, stems and varnish: no character uses them up by itself. */
    private static final Set<Integer> STACKS = Set.of(ADENA, 17, 1864, 1865);

    /** Stems and varnish, by the price of a piece: what stores sell in the rounds that check each payment. */
    static final Map<Integer, Long> PRICES = Map.of(1864, 1_009L, 1865, 2_003L);

    /** Iron ore, which the bots only have made into arrows. */
    private static final int ORE = 1869;
    /** Wooden arrows, which never fail. A price that is no multiple of the warehouse fee: a missing one is seen. */
    static final Recipe ARROWS = Recipe.builder()
            .id(1)
            .counter(ORE)
            .changes(Map.of(1864, -4L, ORE, -2L, 17, 500L))
            .price(3_001)
            .build();

    /** Pieces of a cube, which the bots only exchange. */
    private static final int FRAGMENT = 10_633;

    private static final int SCROLL_OF_ENCHANT = 956;
    /** Of a warehouse keeper. */
    static final int EXCHANGE_LIST = 631;
    /** The second line of that list. */
    static final Recipe SCROLL = Recipe.builder()
            .id(2)
            .counter(FRAGMENT)
            .changes(Map.of(FRAGMENT, -1L, ADENA, -9_000L, SCROLL_OF_ENCHANT, 1L))
            .build();

    private static final int FRAGMENTS_PER_CHARACTER = 100;

    /** What {@link QuestClient} hands in, and the armour it gets for that. */
    static final Barter TEETH = Barter.builder()
            .templateId(9_809)
            .pieces(25)
            .products(Set.of(28, 35, 41, 48, 116))
            .build();
    /** A light ring, for a bag that has to be full. Never counted. */
    static final int FILLER = 117;

    /** An NPC does not talk to somebody with more than 72 slots used. */
    private static final int NECKLACES = 60;

    private static final int ENCHANT_LEVELS = 4;
    /** None of the seeded ones; for a while the test database refuses it. */
    static final int REFUSED_ENCHANT_LEVEL = 7;

    private static final int ATTRIBUTE_STEP = 5;

    private static final Pattern WEAPON =
            Pattern.compile("(?s)<item id=\"(\\d+)\" type=\"Weapon\" name=\"[^\"]*\">(.*?)</item>");
    /** Marks of a weapon that may not change hands. */
    private static final Pattern BOUND = Pattern.compile("name=\"(is_\\w+\" val=\"false|is_questitem|is_premium)");

    private final List<Integer> whole;

    private SeededItems(List<Integer> whole) {
        this.whole = whole;
    }

    static SeededItems read(Path gameDistribution, int characters) throws IOException {
        final int needed = characters * WHOLE_ITEMS_PER_CHARACTER;
        final List<Integer> weapons = new ArrayList<>();
        try (Stream<Path> files =
                Files.list(gameDistribution.resolve("data").resolve("stats").resolve("items"))) {
            for (Path file : files.sorted().toList()) {
                WEAPON.matcher(Files.readString(file))
                        .results()
                        .filter(weapon -> !BOUND.matcher(weapon.group(2)).find())
                        .forEach(weapon -> weapons.add(Integer.valueOf(weapon.group(1))));
                if (weapons.size() >= needed) {
                    return new SeededItems(List.copyOf(weapons.subList(0, needed)));
                }
            }
        }
        throw new IllegalStateException(
                "The datapack has " + weapons.size() + " weapons anybody may hand on, not " + needed);
    }

    Set<Integer> wholeTemplates() {
        return Set.copyOf(whole);
    }

    /** What bots hand to each other; {@link #FREIGHT} only goes to the freight merchant. */
    Set<Integer> stackableTemplates() {
        return STACKS;
    }

    ItemLaws laws() {
        final Set<Integer> stackable = new HashSet<>(STACKS);
        stackable.add(FREIGHT);
        stackable.add(ORE);
        stackable.add(FRAGMENT);
        stackable.add(SCROLL_OF_ENCHANT);
        return new ItemLaws(stackable, PET_FOOD, ADENA, PRICES, List.of(ARROWS, SCROLL), TEETH);
    }

    static void storeTeeth(Connection connection, String character) throws SQLException {
        insert(connection, character, TEETH.templateId(), 100 * TEETH.pieces(), 0, 0);
    }

    /** @param pieces by template */
    static void store(Connection connection, String character, Map<Integer, Long> pieces) throws SQLException {
        int slot = 0;
        for (Map.Entry<Integer, Long> piece : pieces.entrySet()) {
            insert(connection, character, piece.getKey(), piece.getValue(), 0, slot++);
        }
    }

    /** Necklaces that may break at once, and enough of everything for all rounds. */
    static void storeEnchantables(Connection connection, String character) throws SQLException {
        store(
                connection,
                character,
                Map.of(
                        EnchantLaws.SCROLL,
                        2_000L,
                        EnchantLaws.BLESSED_SCROLL,
                        2_000L,
                        HennaLaws.DYE,
                        5_000L,
                        ADENA,
                        100_000_000L));
        for (int necklace = 0; necklace < NECKLACES; necklace++) {
            insert(connection, character, EnchantLaws.NECKLACE, 1, EnchantLaws.SAFE_LEVEL, 4 + necklace);
        }
    }

    /** Two weapons, and enough of everything for all rounds. */
    static void storeForTheSmith(Connection connection, String character) throws SQLException {
        store(
                connection,
                character,
                Map.of(
                        SmithLaws.LIFE_STONE,
                        2_000L,
                        SmithLaws.GEMSTONE,
                        2_000L * SmithLaws.GEMSTONES,
                        SmithLaws.BOOK,
                        1_000L,
                        SmithLaws.UNTRAIN_BOOK,
                        1_000L,
                        ADENA,
                        2_000_000_000L));
        insert(connection, character, SmithLaws.WEAPON, 1, 0, 5);
        insert(connection, character, SmithLaws.WEAPON, 1, 0, 6);
    }

    /** The server must be down. What was left on the ground goes too: nobody else sees it there. */
    static void fillBag(Connection connection, String character, int slots) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
            WITH owner AS (SELECT id FROM game.characters WHERE name = ?),
            old AS (DELETE FROM game.items WHERE item_template_id = ?),
            kept AS (
                SELECT count(*) AS slots FROM game.items i JOIN owner ON i.owner_id = owner.id
                WHERE i.item_template_id NOT IN (?, ?))
            INSERT INTO game.items (id, owner_id, item_template_id, count, enchant_level, location, location_slot,
                custom_type1, custom_type2)
            SELECT uuidv7(), owner.id, ?, 1, 0, 'INVENTORY', slot, 0, 0
            FROM owner, kept, generate_series(1, ? - kept.slots) slot
            """)) {
            statement.setString(1, character);
            statement.setInt(2, FILLER);
            statement.setInt(3, FILLER);
            statement.setInt(4, TEETH.templateId());
            statement.setInt(5, FILLER);
            statement.setInt(6, slots);
            statement.executeUpdate();
        }
    }

    void store(Connection connection, List<String> characters) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("DELETE FROM game.items");
        }
        for (int index = 0; index < characters.size(); index++) {
            final String character = characters.get(index);
            int slot = 0;
            for (int item = 0; item < WHOLE_ITEMS_PER_CHARACTER; item++) {
                final int number = index * WHOLE_ITEMS_PER_CHARACTER + item;
                insert(connection, character, whole.get(number), 1, number % ENCHANT_LEVELS, slot++);
            }
            for (int stack : STACKS) {
                insert(
                        connection,
                        character,
                        stack,
                        stack == ADENA ? ADENA_PER_CHARACTER : STACK_PER_CHARACTER,
                        0,
                        slot++);
            }
            insert(connection, character, FREIGHT, STACK_PER_CHARACTER, 0, slot++);
            insert(connection, character, ORE, STACK_PER_CHARACTER, 0, slot++);
            insert(connection, character, FRAGMENT, FRAGMENTS_PER_CHARACTER, 0, slot++);
            if (index < PET_OWNERS) {
                insert(connection, character, PET_COLLAR, 1, 1, slot++);
                insert(connection, character, PET_FOOD, STACK_PER_CHARACTER, 0, slot);
            }
        }
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                INSERT INTO game.item_elementals (item_id, element, element_value)
                SELECT id, 0, 20 FROM game.items WHERE count = 1 AND item_template_id %% %d = 0 AND item_template_id <> %d
                """.formatted(ATTRIBUTE_STEP, PET_COLLAR));
            statement.execute("""
                INSERT INTO game.pets
                    (item_id, pet_level, current_hp, current_mp, exp, sp, fed, restore_on_login)
                SELECT id, 1, 19, 20, 0, 0, 248, false FROM game.items WHERE item_template_id = %d
                """.formatted(PET_COLLAR));
        }
    }

    private static void insert(
            Connection connection, String character, int templateId, long count, int enchantLevel, int slot)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
            INSERT INTO game.items (id, owner_id, item_template_id, count, enchant_level, location, location_slot,
                custom_type1, custom_type2)
            SELECT uuidv7(), id, ?, ?, ?, 'INVENTORY', ?, 0, 0 FROM game.characters WHERE name = ?
            """)) {
            statement.setInt(1, templateId);
            statement.setLong(2, count);
            statement.setInt(3, enchantLevel);
            statement.setInt(4, slot);
            statement.setString(5, character);
            if (statement.executeUpdate() != 1) {
                throw new IllegalStateException("No character " + character);
            }
        }
    }
}
