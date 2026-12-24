/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut;

import app.l2nx.engine.core.persistence.aggregate.Snapshot;
import app.l2nx.highfive.autoshot.AutoShots;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.PlayerInventoryHook;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.repository.character.model.CharacterShortcut;
import app.l2nx.highfive.shortcut.view.ShortcutShown;
import app.l2nx.highfive.shortcut.view.ShortcutsShown;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import org.springframework.stereotype.Component;

/** The bars of a player, one for each class. A shortcut of an item is there only while the item is in the bag. */
@Component
public class Shortcuts implements PlayerInventoryHook {
    private static final ComponentKey<Bars> KEY = ComponentKey.of(Bars.class);
    // While a character is loaded its class may change and items may leave its bag.
    private static final Bars NOT_LOADED = new Bars(Map.of());

    /**
     * A change replaces the whole value and never touches the one before, so the save knows by the instance that nothing
     * changed.
     *
     * @param byClass by class index the shortcuts by position, in the order placed, in which the client gets them
     */
    private record Bars(Map<Integer, Map<Integer, Shortcut>> byClass) {
        private Map<Integer, Shortcut> of(int classIndex) {
            return byClass.getOrDefault(classIndex, Map.of());
        }
    }

    private record TakenShortcuts(
            UUID characterId, Map<Integer, Map<Integer, Shortcut>> byClass, Map<Integer, UUID> itemIds)
            implements Snapshot<CharacterShortcut.Key, CharacterShortcut> {
        @Override
        public Set<CharacterShortcut.Key> keys() {
            return rows(_ -> null).keySet();
        }

        @Override
        public Map<CharacterShortcut.Key, CharacterShortcut> rows(
                Function<CharacterShortcut.Key, CharacterShortcut> saved) {
            return Snapshot.index(Shortcuts.rows(characterId, byClass, itemIds), CharacterShortcut::id);
        }
    }

    /** After the bag. */
    public static void load(Player player, Map<Integer, List<CharacterShortcut>> stored) {
        final Map<Integer, Map<Integer, Shortcut>> byClass = new HashMap<>();
        stored.forEach((classIndex, rows) -> {
            final Map<Integer, Shortcut> placed = new LinkedHashMap<>();
            for (CharacterShortcut row : rows) {
                final Shortcut shortcut = shortcut(row);
                if (isInTheBag(player, shortcut)) {
                    placed.put(shortcut.position(), shortcut);
                }
            }
            byClass.put(classIndex, placed);
        });
        KEY.attach(player, new Bars(byClass));
    }

    // An item without a handle is held by nobody loaded; no container holds the handle 0.
    private static Shortcut shortcut(CharacterShortcut row) {
        return Shortcut.builder()
                .position((row.id().page() * ShownShortcut.SLOTS_ON_PAGE)
                        + row.id().slot())
                .type(row.shortcutType())
                .id(
                        row.itemId() == null
                                ? row.targetId()
                                : IdManager.getInstance()
                                        .findHandle(row.itemId())
                                        .orElse(0))
                .level(row.skillLevel() == null ? 0 : row.skillLevel())
                .build();
    }

    private static boolean isInTheBag(Player player, Shortcut shortcut) {
        return (shortcut.type() != ShortcutType.ITEM)
                || (player.getInventory().getItemIncludingPending(shortcut.id()) != null);
    }

    /** Of the active class, in the order placed. */
    public static Collection<Shortcut> of(Player player) {
        return Collections.unmodifiableCollection(
                bars(player).of(PlayerClasses.of(player).getIndex()).values());
    }

    private static Bars bars(Player player) {
        final Bars bars = KEY.get(player);
        return bars == null ? NOT_LOADED : bars;
    }

    public static void put(Player player, Shortcut shortcut) {
        if (isInTheBag(player, shortcut)) {
            change(player, PlayerClasses.of(player).getIndex(), placed -> placed.put(shortcut.position(), shortcut));
        }
    }

    public static void remove(Player player, int position) {
        final Shortcut removed =
                bars(player).of(PlayerClasses.of(player).getIndex()).get(position);
        if (removed != null) {
            change(player, PlayerClasses.of(player).getIndex(), placed -> placed.remove(position));
            showAfter(player, removed);
        }
    }

    @Override
    public void leaves(Player player, Item item) {
        forget(player, ShortcutType.ITEM, item.getObjectId());
    }

    /** What it leads to is gone for the character, so the bars of all its classes lose it. */
    public static void forget(Player player, ShortcutType type, int id) {
        forget(player, bars(player).byClass().keySet(), type, id);
    }

    /** What it leads to is gone for the active class; another one may still have it. */
    public static void forgetInActiveClass(Player player, ShortcutType type, int id) {
        forget(player, Set.of(PlayerClasses.of(player).getIndex()), type, id);
    }

    private static void forget(Player player, Set<Integer> classIndexes, ShortcutType type, int id) {
        final Optional<Shortcut> removed = of(player).stream()
                .filter(shortcut -> shortcut.leadsTo(type, id))
                .findFirst();
        for (int classIndex : classIndexes) {
            if (bars(player).of(classIndex).values().stream().anyMatch(shortcut -> shortcut.leadsTo(type, id))) {
                change(player, classIndex, placed -> placed.values().removeIf(shortcut -> shortcut.leadsTo(type, id)));
            }
        }
        removed.ifPresent(shortcut -> showAfter(player, shortcut));
    }

    // The client gives up a shortcut only for a new list.
    private static void showAfter(Player player, Shortcut removed) {
        final Item item = removed.type() == ShortcutType.ITEM
                ? player.getInventory().getItemIncludingPending(removed.id())
                : null;
        if (item != null) {
            AutoShots.turnOff(player, item.getId());
        }
        show(player);
    }

    /** With each new list the client switches off the shots it uses by itself, so those in use follow the list. */
    public static void show(Player player) {
        player.getPort().emit(ShortcutsShown.of(player));
        AutoShots.show(player);
    }

    public static void changeSkillLevel(Player player, int skillId, int level) {
        for (Shortcut shortcut : of(player)) {
            if (shortcut.leadsTo(ShortcutType.SKILL, skillId)) {
                final Shortcut changed = shortcut.toBuilder().level(level).build();
                put(player, changed);
                player.getPort().emit(ShortcutShown.of(player, changed));
            }
        }
    }

    public static void forgetClass(Player player, int classIndex) {
        change(player, classIndex, Map::clear);
    }

    private static void change(Player player, int classIndex, Consumer<Map<Integer, Shortcut>> change) {
        final Bars before = KEY.require(player);
        final Map<Integer, Shortcut> placed = new LinkedHashMap<>(before.of(classIndex));
        change.accept(placed);
        if (placed.equals(before.of(classIndex))) {
            return;
        }

        final Map<Integer, Map<Integer, Shortcut>> byClass = new HashMap<>(before.byClass());
        byClass.put(classIndex, placed);
        KEY.attach(player, new Bars(byClass));
    }

    /** The same instance as long as nothing changes. */
    public static Object state(Player player) {
        return KEY.get(player);
    }

    /** Fails for a player that was never loaded: taken for one without shortcuts, its save would delete the rows. */
    public static Snapshot<CharacterShortcut.Key, CharacterShortcut> take(Player player) {
        final Map<Integer, Map<Integer, Shortcut>> byClass = KEY.require(player).byClass();
        return new TakenShortcuts(player.getCharacterId(), byClass, itemIds(player, byClass));
    }

    public static List<CharacterShortcut> rows(Player player) {
        final Map<Integer, Map<Integer, Shortcut>> byClass = KEY.require(player).byClass();
        return rows(player.getCharacterId(), byClass, itemIds(player, byClass));
    }

    /** By handle; only the loop may look into the bag. */
    private static Map<Integer, UUID> itemIds(Player player, Map<Integer, Map<Integer, Shortcut>> byClass) {
        final Map<Integer, UUID> itemIds = new HashMap<>();
        byClass.values()
                .forEach(placed -> placed.values().forEach(shortcut -> {
                    if (shortcut.type() == ShortcutType.ITEM) {
                        itemIds.computeIfAbsent(
                                shortcut.id(),
                                handle -> player.getInventory()
                                        .getItemIncludingPending(handle)
                                        .getPersistentId());
                    }
                }));
        return itemIds;
    }

    private static List<CharacterShortcut> rows(
            UUID characterId, Map<Integer, Map<Integer, Shortcut>> byClass, Map<Integer, UUID> itemIds) {
        final List<CharacterShortcut> rows = new ArrayList<>();
        byClass.forEach((classIndex, placed) ->
                placed.values().forEach(shortcut -> rows.add(row(characterId, classIndex, shortcut, itemIds))));
        return rows;
    }

    private static CharacterShortcut row(
            UUID characterId, int classIndex, Shortcut shortcut, Map<Integer, UUID> itemIds) {
        final boolean ofItem = shortcut.type() == ShortcutType.ITEM;
        return CharacterShortcut.builder()
                .id(CharacterShortcut.Key.builder()
                        .characterId(characterId)
                        .classIndex(classIndex)
                        .page(shortcut.position() / ShownShortcut.SLOTS_ON_PAGE)
                        .slot(shortcut.position() % ShownShortcut.SLOTS_ON_PAGE)
                        .build())
                .shortcutType(shortcut.type())
                .itemId(ofItem ? itemIds.get(shortcut.id()) : null)
                .targetId(ofItem ? null : shortcut.id())
                .skillLevel((shortcut.type() == ShortcutType.SKILL) && (shortcut.level() > 0) ? shortcut.level() : null)
                .build();
    }
}
