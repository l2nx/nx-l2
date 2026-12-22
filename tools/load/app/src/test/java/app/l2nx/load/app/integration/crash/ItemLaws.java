/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.crash.model.Commit;
import app.l2nx.load.app.integration.crash.model.RowChange;
import app.l2nx.load.app.integration.crash.model.StoredItem;
import app.l2nx.load.app.integration.crash.model.StreamMark;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Items only change hands: after every commit the items that do not stack are the seeded ones, each once and
 * unchanged, and each stackable template sums to what was seeded. Templates that were not seeded are ignored. No item
 * has a place on the ground while somebody holds it, and on a saved ground every dropped item has one: the next start
 * deletes the others.
 */
final class ItemLaws {
    private static final String ITEMS = "game.items";
    private static final String AUGMENTATIONS = "game.item_augmentations";
    private static final String ELEMENTS = "game.item_elementals";
    private static final String PETS = "game.pets";
    private static final String GROUND = "game.ground_items";
    private static final Map<String, List<String>> PRIMARY_KEYS = Map.of(
            ITEMS, List.of("id"),
            AUGMENTATIONS, List.of("item_id"),
            ELEMENTS, List.of("item_id", "element"),
            PETS, List.of("item_id"),
            GROUND, List.of("item_id"));

    private static final List<String> ELEMENT_CODES = List.of("0", "1", "2", "3", "4", "5");

    private final Set<Integer> stackableTemplates;
    private final Map<String, Map<List<String>, Map<String, String>>> tables =
            PRIMARY_KEYS.keySet().stream().collect(Collectors.toMap(Function.identity(), _ -> new HashMap<>()));
    private Set<Integer> wholeTemplates;
    private Map<StoredItem, Long> whole;
    private Map<Integer, Long> totals;
    private int checked;
    private int removedByStarts;
    private boolean starting;
    private boolean groundSaved;
    private String violation;

    ItemLaws(Set<Integer> stackableTemplates) {
        this.stackableTemplates = Set.copyOf(stackableTemplates);
    }

    void accept(Commit commit) {
        final List<StoredItem> removedByStart = starting ? removedFromGround(commit) : List.of();
        boolean itemsChanged = false;
        for (RowChange change : commit.changes()) {
            itemsChanged |= apply(change);
        }
        if (commit.marks().contains(StreamMark.SEEDED)) {
            final List<StoredItem> seeded = items();
            whole = whole(seeded);
            wholeTemplates = whole.keySet().stream().map(StoredItem::templateId).collect(Collectors.toSet());
            totals = totals(seeded);
        }
        if (commit.marks().contains(StreamMark.STARTING)) {
            starting = true;
            groundSaved = false;
        }
        if (commit.marks().contains(StreamMark.GROUND_SAVED)) {
            groundSaved = true;
        }
        if (violation != null || whole == null) {
            return;
        }
        checked++;
        removedByStart.forEach(this::forget);
        removedByStarts += removedByStart.size();
        final List<String> broken = new ArrayList<>();
        if (itemsChanged) {
            broken.addAll(brokenTotals());
            broken.addAll(heldAndOnTheGround());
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
                .enchantLevel(Integer.parseInt(row.get("enchant_level")))
                .augmentation(augmentation == null ? null : augmentation.get("augmentation_id"))
                .elements(elements)
                .pet(tables.get(PETS).containsKey(List.of(id)))
                .build();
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

    private void forget(StoredItem item) {
        if (stackableTemplates.contains(item.templateId())) {
            totals.computeIfPresent(item.templateId(), (_, total) -> total - item.count());
        } else {
            whole.computeIfPresent(item, (_, count) -> count > 1 ? count - 1 : null);
        }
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
                broken.add("too many of " + item);
            }
        });
        final Map<Integer, Long> actualTotals = totals(items);
        totals.forEach((templateId, expected) -> {
            final long actual = actualTotals.getOrDefault(templateId, 0L);
            if (actual != expected) {
                broken.add("template %d was %d, is %d".formatted(templateId, expected, actual));
            }
        });
        return broken;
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
                .filter(item -> !stackableTemplates.contains(item.templateId()))
                .collect(Collectors.groupingBy(Function.identity(), HashMap::new, Collectors.counting()));
    }

    private Map<Integer, Long> totals(List<StoredItem> items) {
        return items.stream()
                .filter(item -> stackableTemplates.contains(item.templateId()))
                .collect(Collectors.groupingBy(
                        StoredItem::templateId, HashMap::new, Collectors.summingLong(StoredItem::count)));
    }
}
