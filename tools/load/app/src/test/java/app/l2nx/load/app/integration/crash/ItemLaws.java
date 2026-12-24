/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Barter;
import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.Holder;
import app.l2nx.load.app.integration.crash.model.PaidLines;
import app.l2nx.load.app.integration.crash.model.PaidLines.Growth;
import app.l2nx.load.app.integration.crash.model.Recipe;
import app.l2nx.load.app.integration.crash.model.RowChange;
import app.l2nx.load.app.integration.crash.model.StoredItem;
import app.l2nx.load.app.integration.crash.model.StreamMark;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Items only change hands: after every commit each seeded item that does not stack is there once, unchanged, and each
 * stackable template keeps its seeded sum, but for what the crafts of the commit turn into something else; templates not seeded are not counted. No held item has a place on the
 * ground, and on a saved ground every dropped item has one.
 *
 * <p>Adena only falls, by the fee of what the commit adds: exactly for a freight or a mail, at least for warehouses. A line put into
 * a warehouse and taken out again between two saves leaves its fee and no trace of the item.
 *
 * <p>While goods are only sold, each commit pays for what it hands over, a craft to the crafter: a price that commits apart from its goods breaks it.
 */
final class ItemLaws {
    static final int WAREHOUSE_FEE = 30;
    /** Of one commit. What an exchange costs is a multiple of the fee too, and must not pass for one. */
    private static final long MOST_FEES_WITHOUT_A_LINE = 1_000;

    static final int FREIGHT_FEE = 1_000;
    static final int MAIL_FEE = 100;
    static final int ATTACHMENT_FEE = 1_000;

    /** What the pets of a run eat between two saves; one move takes hundreds of pieces. */
    static final int MOST_EATEN_IN_A_COMMIT = 20;

    private static final String ITEMS = "game.items";
    private static final String AUGMENTATIONS = "game.item_augmentations";
    private static final String ELEMENTS = "game.item_elementals";
    private static final String PETS = "game.pets";
    private static final String GROUND = "game.ground_items";
    private static final String MAILS = "game.mails";
    private static final String RECIPES = "game.character_recipes";
    private static final Map<String, List<String>> PRIMARY_KEYS = Map.of(
            ITEMS, List.of("id"),
            AUGMENTATIONS, List.of("item_id"),
            ELEMENTS, List.of("item_id", "element"),
            PETS, List.of("item_id"),
            GROUND, List.of("item_id"),
            MAILS, List.of("id"));

    private static final String TRANSACTIONS = "game.value_transactions";
    private static final String LEDGER = "game.value_ledger";
    /** Of no seeded item. */
    private static final int NO_LEVEL = -1;

    private static final Set<String> NAMED = Set.of("game.characters", "game.clans");
    private static final Set<String> WAREHOUSES = Set.of("WAREHOUSE", "CLANWH");

    private static final List<String> ELEMENT_CODES = List.of("0", "1", "2", "3", "4", "5");

    private final Set<Integer> stackableTemplates;
    private final int petFood;
    private final int adena;
    private final Map<Integer, Long> prices;
    private final List<Recipe> recipes;
    private final Barter barter;
    private long barterWorth;
    private final Map<String, Map<List<String>, Map<String, String>>> tables =
            PRIMARY_KEYS.keySet().stream().collect(Collectors.toMap(Function.identity(), _ -> new HashMap<>()));
    private Set<Integer> wholeTemplates;
    private Map<StoredItem, Long> whole;
    private Map<Integer, Long> totals;
    private long foodLeft;
    private int checked;
    private int removedByStarts;
    private final List<PaidLines> paidLines = new ArrayList<>();
    /** Of characters and clans, by id. */
    private final Map<String, String> names = new HashMap<>();
    /** The only character with a recipe. */
    private String crafter;

    private boolean starting;
    private int collarsToGo;
    private boolean refusedValueTaken;
    /** 0 until it is stored. */
    private int enchantedTemplate;

    private boolean groundSaved;
    private boolean goodsOnlySold;
    private String violation;

    /**
     * @param stackableTemplates with {@code adena}
     * @param petFood the only template that may become less without a trace, a few pieces at a time
     * @param prices of a piece, by template, while goods are only sold
     * @param recipes what turns some items into others, each with a counter of its own
     * @param barter what the reward of a quest is given for
     */
    ItemLaws(
            Set<Integer> stackableTemplates,
            int petFood,
            int adena,
            Map<Integer, Long> prices,
            List<Recipe> recipes,
            Barter barter) {
        this.stackableTemplates = Set.copyOf(stackableTemplates);
        this.petFood = petFood;
        this.adena = adena;
        this.prices = Map.copyOf(prices);
        this.recipes = List.copyOf(recipes);
        this.barter = barter;
    }

    void accept(Commit commit) {
        final List<StoredItem> removedByStart = starting ? removedFromGround(commit) : List.of();
        final List<StoredItem> goneCollars = goneCollars(commit);
        boolean itemsChanged = false;
        final List<Growth> growths = new ArrayList<>();
        final Map<String, Long> adenaInBags = new HashMap<>();
        final Map<String, Long> worth = new HashMap<>();
        final Map<Recipe, Map<String, Long>> crafts = new HashMap<>();
        for (RowChange change : commit.changes()) {
            if (change.table().equals(RECIPES) && change.kind() != RowChange.Kind.DELETE) {
                crafter = change.columns().get("character_id");
            }
            if (NAMED.contains(change.table()) && change.kind() != RowChange.Kind.DELETE) {
                names.put(change.columns().get("id"), change.columns().get("name"));
            }
            if (isWarehouseLine(change)) {
                growths.add(growth(change));
            }
            if (change.table().equals(ITEMS)) {
                final Map<String, String> before = tables.get(ITEMS).get(key(change));
                final Map<String, String> after = change.kind() == RowChange.Kind.DELETE ? null : change.columns();
                addWorth(worth, before, -1);
                addWorth(worth, after, 1);
                addAdena(adenaInBags, before, -1);
                addAdena(adenaInBags, after, 1);
                addCounter(crafts, before, 1);
                addCounter(crafts, after, -1);
            }
            itemsChanged |= apply(change);
        }
        if (commit.marks().contains(StreamMark.SEEDED)) {
            final List<StoredItem> seeded = items();
            whole = whole(seeded);
            wholeTemplates = whole.keySet().stream().map(StoredItem::templateId).collect(Collectors.toSet());
            totals = totals(seeded);
            foodLeft = foodOf(seeded);
            barterWorth = barterWorth(seeded);
            // What only a recipe makes is there not once yet.
            stackableTemplates.forEach(templateId -> totals.putIfAbsent(templateId, 0L));
        }
        if (commit.marks().contains(StreamMark.STARTING)) {
            starting = true;
            groundSaved = false;
            goodsOnlySold = false;
        }
        if (commit.marks().contains(StreamMark.GOODS_ONLY_SOLD)) {
            goodsOnlySold = true;
        }
        if (commit.marks().contains(StreamMark.REFUSED_VALUE_TAKEN)) {
            refusedValueTaken = true;
        }
        if (commit.marks().contains(StreamMark.COLLAR_GOES)) {
            collarsToGo++;
        }
        if (commit.marks().contains(StreamMark.GROUND_SAVED)) {
            groundSaved = true;
        }
        if (violation != null || whole == null) {
            return;
        }
        checked++;
        removedByStart.forEach(this::forget);
        goneCollars.forEach(this::forget);
        collarsToGo -= goneCollars.size();
        removedByStarts += removedByStart.size();
        final List<String> broken = new ArrayList<>();
        if (commit.marks().contains(StreamMark.STARTING) && collarsToGo > 0) {
            broken.add("the collar of a pet that is gone is still there");
        }
        if (itemsChanged) {
            craft();
            broken.addAll(brokenFee(commit, growths, payers(adenaInBags)));
            broken.addAll(brokenTotals());
            broken.addAll(heldAndOnTheGround());
            broken.addAll(mailsWithoutTheirItems());
            if (goodsOnlySold && !isValueTransaction(commit)) {
                broken.addAll(soldWithoutPayment(worth, crafts));
            }
        }
        if (commit.marks().contains(StreamMark.STARTED)) {
            starting = false;
        }
        if (groundSaved && !starting) {
            broken.addAll(droppedWithoutAPlace());
        }
        if (!broken.isEmpty()) {
            violation = "Commit %d (transaction %d): %s\n%s"
                    .formatted(
                            commit.number(),
                            commit.transactionId(),
                            String.join("; ", broken),
                            commit.changes().stream().map(RowChange::toString).collect(Collectors.joining("\n")));
        }
    }

    int checked() {
        return checked;
    }

    /** Items the server starts took off the ground, which breaks no law. */
    int removedByStarts() {
        return removedByStarts;
    }

    /** The commits that show something of a warehouse, in their order. */
    List<PaidLines> paidLines() {
        return List.copyOf(paidLines);
    }

    /** The first broken law with the commit that broke it. */
    Optional<String> violation() {
        return Optional.ofNullable(violation);
    }

    private List<StoredItem> items() {
        return tables.get(ITEMS).values().stream().map(this::item).toList();
    }

    private StoredItem item(Map<String, String> row) {
        final String id = row.get("id");
        final Map<String, String> augmentation = tables.get(AUGMENTATIONS).get(List.of(id));
        final Map<String, String> elements = new HashMap<>();
        for (String element : ELEMENT_CODES) {
            final Map<String, String> stored = tables.get(ELEMENTS).get(List.of(id, element));
            if (stored != null) {
                elements.put(element, stored.get("element_value"));
            }
        }
        return StoredItem.builder()
                .templateId(Integer.parseInt(row.get("item_template_id")))
                .count(Long.parseLong(row.get("count")))
                .enchantLevel(enchantLevel(row))
                .augmentation(augmentation == null ? null : augmentation.get("augmentation_id"))
                .elements(elements)
                .pet(tables.get(PETS).containsKey(List.of(id)))
                .build();
    }

    /** The first item stored with the level that was refused counts as the seeded one, as long as it keeps the level. */
    private int enchantLevel(Map<String, String> row) {
        final int level = Integer.parseInt(row.get("enchant_level"));
        final int templateId = Integer.parseInt(row.get("item_template_id"));
        if (refusedValueTaken && enchantedTemplate == 0 && level == SeededItems.REFUSED_ENCHANT_LEVEL) {
            enchantedTemplate = templateId;
        }
        if (templateId != enchantedTemplate) {
            return level;
        }
        return level == SeededItems.REFUSED_ENCHANT_LEVEL ? seededEnchantLevel(templateId) : NO_LEVEL;
    }

    private int seededEnchantLevel(int templateId) {
        return whole.keySet().stream()
                .filter(item -> item.templateId() == templateId)
                .mapToInt(StoredItem::enchantLevel)
                .findFirst()
                .orElse(NO_LEVEL);
    }

    private boolean apply(RowChange change) {
        final Map<List<String>, Map<String, String>> table = tables.get(change.table());
        if (table == null) {
            return false;
        }
        final List<String> key = key(change);
        if (change.kind() == RowChange.Kind.DELETE) {
            table.remove(key);
        } else {
            table.put(key, change.columns());
        }
        return true;
    }

    private static List<String> key(RowChange change) {
        return PRIMARY_KEYS.get(change.table()).stream()
                .map(change.columns()::get)
                .toList();
    }

    /** The start deletes a dropped item without a place; read before the commit is applied. */
    private List<StoredItem> removedFromGround(Commit commit) {
        return commit.changes().stream()
                .filter(change ->
                        change.kind() == RowChange.Kind.DELETE && change.table().equals(ITEMS))
                .map(ItemLaws::key)
                .filter(key -> !tables.get(GROUND).containsKey(key))
                .map(tables.get(ITEMS)::get)
                .filter(row -> row != null && row.get("location").equals("VOID"))
                .map(this::item)
                .toList();
    }

    /** As many as may go; read before the commit is applied, while the pet still has its row. */
    private List<StoredItem> goneCollars(Commit commit) {
        return commit.changes().stream()
                .filter(change ->
                        change.kind() == RowChange.Kind.DELETE && change.table().equals(ITEMS))
                .map(ItemLaws::key)
                .filter(tables.get(PETS)::containsKey)
                .map(tables.get(ITEMS)::get)
                .map(this::item)
                .limit(collarsToGo)
                .toList();
    }

    private void forget(StoredItem item) {
        if (stackableTemplates.contains(item.templateId())) {
            totals.computeIfPresent(item.templateId(), (_, total) -> total - item.count());
        } else {
            whole.computeIfPresent(item, (_, count) -> count > 1 ? count - 1 : null);
        }
    }

    /** A row that is new in a warehouse or grew there; read before the change is applied. */
    private boolean isWarehouseLine(RowChange change) {
        final Map<String, String> after = change.columns();
        if (!change.table().equals(ITEMS)
                || change.kind() == RowChange.Kind.DELETE
                || !WAREHOUSES.contains(after.get("location"))) {
            return false;
        }
        final Map<String, String> before = tables.get(ITEMS).get(key(change));
        return before == null
                || !before.get("location").equals(after.get("location"))
                || Long.parseLong(before.get("count")) < Long.parseLong(after.get("count"));
    }

    private Growth growth(RowChange line) {
        final Map<String, String> after = line.columns();
        final Map<String, String> before = tables.get(ITEMS).get(key(line));
        final long pieces = Long.parseLong(after.get("count"));
        final boolean wasThere = before != null && before.get("location").equals(after.get("location"));
        final Holder.Place place =
                after.get("location").equals("CLANWH") ? Holder.Place.CLAN_WAREHOUSE : Holder.Place.WAREHOUSE;
        return new Growth(
                Integer.parseInt(after.get("item_template_id")),
                new Holder(place, names.get(after.get("owner_id"))),
                wasThere ? pieces - Long.parseLong(before.get("count")) : pieces);
    }

    private void addAdena(Map<String, Long> byOwner, Map<String, String> row, int sign) {
        if (row != null
                && row.get("location").equals("INVENTORY")
                && Integer.parseInt(row.get("item_template_id")) == adena) {
            byOwner.merge(row.get("owner_id"), sign * Long.parseLong(row.get("count")), Long::sum);
        }
    }

    /** Everybody whose adena has changed: who pays may get more from somebody else in the same commit. */
    private Set<String> payers(Map<String, Long> adenaInBags) {
        return adenaInBags.entrySet().stream()
                .filter(bag -> bag.getValue() != 0)
                .map(bag -> names.get(bag.getKey()))
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    private List<String> brokenFee(Commit commit, List<Growth> growths, Set<String> payers) {
        final long before = totals.getOrDefault(adena, 0L);
        final long now = totals(items()).getOrDefault(adena, 0L);
        final long fee = before - now;
        totals.put(adena, now);
        final Optional<String> transaction = commit.changes().stream()
                .filter(change -> change.table().equals(TRANSACTIONS))
                .map(change -> change.columns().get("type"))
                .findFirst();
        if (transaction.isPresent()) {
            final long price = switch (transaction.get()) {
                case "FREIGHT_SEND" -> lines(commit, "FREIGHT") * FREIGHT_FEE;
                case "MAIL_SEND" -> MAIL_FEE + lines(commit, "MAIL") * ATTACHMENT_FEE;
                default -> 0;
            };
            final List<String> broken = new ArrayList<>(unpaidMails(commit));
            if (fee != price) {
                broken.add("%s took %d adena, not %d".formatted(transaction.get(), fee, price));
            }
            return broken;
        }
        final long shown = (long) growths.size() * WAREHOUSE_FEE;
        if (fee > 0) {
            paidLines.add(PaidLines.builder()
                    .at(commit.at())
                    .payers(payers)
                    .growths(growths)
                    .feesWithoutAGrowth((int) Math.max(0, (fee - shown) / WAREHOUSE_FEE))
                    .build());
        }
        return fee % WAREHOUSE_FEE == 0 && fee >= shown && fee - shown < MOST_FEES_WITHOUT_A_LINE
                ? List.of()
                : List.of("%d warehouse lines took %d adena".formatted(growths.size(), fee));
    }

    /** Payment on delivery goes from the receiver to the sender with the items. */
    private List<String> unpaidMails(Commit commit) {
        return commit.changes().stream()
                .filter(change -> change.table().equals(MAILS))
                .map(RowChange::columns)
                .filter(mail -> "RECEIVED".equals(mail.get("attachments")) && mail.get("cod_adena") != null)
                .filter(mail -> !hasLedgerLine(commit, mail.get("receiver_id"), "-" + mail.get("cod_adena"))
                        || !hasLedgerLine(commit, mail.get("sender_id"), mail.get("cod_adena")))
                .map(mail -> "mail %s was received without its payment".formatted(mail.get("id")))
                .toList();
    }

    private boolean hasLedgerLine(Commit commit, String characterId, String adenaDelta) {
        return commit.changes().stream()
                .filter(change -> change.table().equals(LEDGER))
                .map(RowChange::columns)
                .anyMatch(line -> line.get("holder_id").equals(characterId)
                        && line.get("item_template_id").equals(String.valueOf(adena))
                        && line.get("delta").equals(adenaDelta));
    }

    private static boolean isValueTransaction(Commit commit) {
        return commit.changes().stream().anyMatch(change -> change.table().equals(TRANSACTIONS));
    }

    /** Adena and goods at their price, of the owner of the row. */
    private void addWorth(Map<String, Long> worth, Map<String, String> row, int sign) {
        if (row == null || row.get("owner_id") == null) {
            return;
        }
        worth.merge(
                row.get("owner_id"),
                sign * price(Integer.parseInt(row.get("item_template_id"))) * Long.parseLong(row.get("count")),
                Long::sum);
    }

    private long price(int templateId) {
        return templateId == adena ? 1 : prices.getOrDefault(templateId, 0L);
    }

    /** What the owner of the row used up of the material that counts crafts. */
    private void addCounter(Map<Recipe, Map<String, Long>> crafts, Map<String, String> row, int sign) {
        if (row == null || row.get("owner_id") == null) {
            return;
        }
        final int templateId = Integer.parseInt(row.get("item_template_id"));
        recipes.stream()
                .filter(recipe -> recipe.counter() == templateId)
                .forEach(recipe -> crafts.computeIfAbsent(recipe, _ -> new HashMap<>())
                        .merge(row.get("owner_id"), sign * Long.parseLong(row.get("count")), Long::sum));
    }

    /** Materials that are gone have become what the recipe makes of them, in the same commit. */
    private void craft() {
        final Map<Integer, Long> now = totals(items());
        for (Recipe recipe : recipes) {
            final long used = totals.getOrDefault(recipe.counter(), 0L) - now.getOrDefault(recipe.counter(), 0L);
            final long crafts = used / -recipe.changes().get(recipe.counter());
            if (crafts > 0) {
                recipe.changes().forEach((templateId, change) -> totals.merge(templateId, crafts * change, Long::sum));
            }
        }
    }

    /**
     * A sale changes what somebody has, not what it is worth; only the fee of a warehouse makes it less. A craft uses up
     * goods of the customer and moves its price to the crafter, who pays nothing for a craft of its own.
     */
    private List<String> soldWithoutPayment(Map<String, Long> worth, Map<Recipe, Map<String, Long>> crafts) {
        long due = 0;
        final Map<String, Long> unexplained = new HashMap<>(worth);
        for (Map.Entry<Recipe, Map<String, Long>> made : crafts.entrySet()) {
            final Recipe recipe = made.getKey();
            final long gain = recipe.changes().entrySet().stream()
                    .mapToLong(change -> price(change.getKey()) * change.getValue())
                    .sum();
            for (Map.Entry<String, Long> customer : made.getValue().entrySet()) {
                final long ordered =
                        Math.max(0, customer.getValue() / -recipe.changes().get(recipe.counter()));
                final long paid = customer.getKey().equals(crafter) ? 0 : recipe.price();
                unexplained.merge(customer.getKey(), -ordered * (gain - paid), Long::sum);
                due += ordered * paid;
            }
        }
        final List<String> broken = new ArrayList<>();
        for (Map.Entry<String, Long> owner : unexplained.entrySet()) {
            final long value = owner.getValue();
            if (due > 0 && value > 0 && owner.getKey().equals(crafter) && isOnlyFees(value - due)) {
                due = 0;
            } else if (!isOnlyFees(value)) {
                broken.add("goods and adena of %s are worth %+d".formatted(owner.getKey(), value));
            }
        }
        if (due > 0) {
            broken.add("the crafter did not get its %d adena".formatted(due));
        }
        return broken;
    }

    private static boolean isOnlyFees(long value) {
        return value <= 0 && value % WAREHOUSE_FEE == 0;
    }

    private static long lines(Commit commit, String holderType) {
        return commit.changes().stream()
                .filter(change -> change.table().equals(LEDGER)
                        && change.columns().get("holder_type").equals(holderType))
                .count();
    }

    /** A mail holds items until it is settled, and none afterwards. */
    private List<String> mailsWithoutTheirItems() {
        final Set<String> full = tables.get(ITEMS).values().stream()
                .filter(row -> row.get("location").equals("MAIL"))
                .map(row -> row.get("mail_id"))
                .collect(Collectors.toSet());
        final Set<String> attached = tables.get(MAILS).values().stream()
                .filter(row -> row.get("attachments").equals("ATTACHED"))
                .map(row -> row.get("id"))
                .collect(Collectors.toSet());
        return full.equals(attached)
                ? List.of()
                : List.of("mails with items %s, mails that say so %s".formatted(full, attached));
    }

    private List<String> brokenTotals() {
        final List<StoredItem> items = items();
        final List<String> broken = new ArrayList<>();
        final Map<StoredItem, Long> actualWhole = whole(items);
        whole.forEach((item, count) -> {
            if (actualWhole.getOrDefault(item, 0L) < count) {
                broken.add("lost " + item);
            }
        });
        actualWhole.forEach((item, count) -> {
            if (wholeTemplates.contains(item.templateId()) && count > whole.getOrDefault(item, 0L)) {
                broken.add("an extra row of " + item);
            }
        });
        if (barterWorth(items) != barterWorth) {
            broken.add("template %d and what it was given for were worth %d pieces, are worth %d"
                    .formatted(barter.templateId(), barterWorth, barterWorth(items)));
        }
        final long food = foodOf(items);
        if (food > foodLeft || food < foodLeft - MOST_EATEN_IN_A_COMMIT) {
            broken.add("the food of the pets was %d, is %d".formatted(foodLeft, food));
        }
        foodLeft = food;
        final Map<Integer, Long> actualTotals = totals(items);
        totals.forEach((templateId, expected) -> {
            final long actual = actualTotals.getOrDefault(templateId, 0L);
            if (actual != expected) {
                broken.add("template %d was %d, is %d".formatted(templateId, expected, actual));
            }
        });
        return broken;
    }

    private long foodOf(List<StoredItem> items) {
        return items.stream()
                .filter(item -> item.templateId() == petFood)
                .mapToLong(StoredItem::count)
                .sum();
    }

    private long barterWorth(List<StoredItem> items) {
        return items.stream()
                .mapToLong(item -> {
                    if (item.templateId() == barter.templateId()) {
                        return item.count();
                    }
                    return barter.products().contains(item.templateId()) ? barter.pieces() * item.count() : 0;
                })
                .sum();
    }

    private List<String> heldAndOnTheGround() {
        return tables.get(GROUND).keySet().stream()
                .map(tables.get(ITEMS)::get)
                .filter(row -> row != null && !row.get("location").equals("VOID"))
                .map(row -> "on the ground and in " + row.get("location") + " " + item(row))
                .toList();
    }

    private List<String> droppedWithoutAPlace() {
        return tables.get(ITEMS).entrySet().stream()
                .filter(row -> row.getValue().get("location").equals("VOID")
                        && !tables.get(GROUND).containsKey(row.getKey()))
                .map(row -> "dropped on a saved ground without a place " + item(row.getValue()))
                .toList();
    }

    private Map<StoredItem, Long> whole(List<StoredItem> items) {
        return items.stream()
                .filter(item -> !stackableTemplates.contains(item.templateId())
                        && item.templateId() != petFood
                        && item.templateId() != barter.templateId())
                .collect(Collectors.groupingBy(Function.identity(), HashMap::new, Collectors.counting()));
    }

    private Map<Integer, Long> totals(List<StoredItem> items) {
        return items.stream()
                .filter(item -> stackableTemplates.contains(item.templateId()))
                .collect(Collectors.groupingBy(
                        StoredItem::templateId, HashMap::new, Collectors.summingLong(StoredItem::count)));
    }
}
