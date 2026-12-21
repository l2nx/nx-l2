/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
package app.l2nx.highfive.entity.actor.holders.player;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.ShortcutType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.EtcItemType;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExAutoSoulShot;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ShortcutInit;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ShortcutRegister;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.model.CharacterShortcut;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@SingleWriter
public class Shortcuts {
    private static final int MAX_SHORTCUTS_PER_BAR = 12;
    private final Player owner;
    // Registration order is the order of the client's shortcut list.
    private final Int2ObjectLinkedOpenHashMap<Shortcut> shortcuts = new Int2ObjectLinkedOpenHashMap<>();
    // The shortcuts of the classes not active, by class index.
    private final Map<Integer, List<Shortcut>> otherClasses = new HashMap<>();

    public Shortcuts(Player owner) {
        this.owner = owner;
    }

    public Collection<Shortcut> getAllShortcuts() {
        WorldPartition.assertOwner();
        return shortcuts.isEmpty() ? List.of() : ObjectLists.unmodifiable(new ObjectArrayList<>(shortcuts.values()));
    }

    public Shortcut getShortcut(int slot, int page) {
        WorldPartition.assertOwner();
        Shortcut sc = shortcuts.get(slot + (page * MAX_SHORTCUTS_PER_BAR));

        if ((sc != null)
                && (sc.getType() == ShortcutType.ITEM)
                && (owner.getInventory().getItemIncludingPending(sc.getId()) == null)) {
            deleteShortcut(sc.getSlot(), sc.getPage());
            sc = null;
        }

        return sc;
    }

    public void registerShortcut(Shortcut shortcut) {
        WorldPartition.assertOwner();
        if (shortcut.getType() == ShortcutType.ITEM) {
            final Item item = owner.getInventory().getItemIncludingPending(shortcut.getId());
            if (item == null) {
                return;
            }

            shortcut.setSharedReuseGroup(item.getSharedReuseGroup());
        }

        shortcuts.put(shortcut.getSlot() + (shortcut.getPage() * MAX_SHORTCUTS_PER_BAR), shortcut);
    }

    public void deleteShortcut(int slot, int page) {
        WorldPartition.assertOwner();
        final Shortcut old = shortcuts.remove(slot + (page * MAX_SHORTCUTS_PER_BAR));
        if ((old == null) || (owner == null)) {
            return;
        }

        if (old.getType() == ShortcutType.ITEM) {
            final Item item = owner.getInventory().getItemIncludingPending(old.getId());
            if ((item != null) && (item.getItemType() == EtcItemType.SHOT) && owner.removeAutoSoulShot(item.getId())) {
                owner.sendPacket(new ExAutoSoulShot(item.getId(), 0));
            }
        }

        owner.sendPacket(new ShortcutInit(owner));

        for (int shotId : owner.getAutoSoulShot()) {
            owner.sendPacket(new ExAutoSoulShot(shotId, 1));
        }
    }

    public void deleteShortcutByObjectId(int objectId) {
        WorldPartition.assertOwner();
        Shortcut found = null;
        for (Shortcut shortcut : shortcuts.values()) {
            if ((shortcut.getType() == ShortcutType.ITEM) && (shortcut.getId() == objectId)) {
                found = shortcut;
                break;
            }
        }

        if (found != null) {
            deleteShortcut(found.getSlot(), found.getPage());
        }
    }

    public void keepClass(int classIndex, List<CharacterShortcut> stored) {
        WorldPartition.assertOwner();
        otherClasses.put(classIndex, shortcutsOf(stored));
    }

    public void forgetClass(int classIndex) {
        WorldPartition.assertOwner();
        otherClasses.remove(classIndex);
    }

    /** Keeps the shortcuts of the class left and takes those of the class switched to, all in memory. */
    public void switchClass(int leftClassIndex, int classIndex) {
        WorldPartition.assertOwner();
        otherClasses.put(leftClassIndex, List.copyOf(shortcuts.values()));
        final List<Shortcut> taken = otherClasses.remove(classIndex);
        apply(taken == null ? List.of() : taken);
    }

    public void restore(List<CharacterShortcut> stored) {
        WorldPartition.assertOwner();
        apply(shortcutsOf(stored));
    }

    /**
     * @return the shortcuts of every class; the shortcut of an item the character no longer holds has no row, since
     *     the item's row is gone or another holder's
     */
    public List<CharacterShortcut> rows(UUID characterId, int activeClassIndex) {
        WorldPartition.assertOwner();
        final List<CharacterShortcut> rows = new ArrayList<>();
        addRows(rows, characterId, activeClassIndex, shortcuts.values());
        otherClasses.forEach((classIndex, classShortcuts) -> addRows(rows, characterId, classIndex, classShortcuts));
        return rows;
    }

    private void addRows(List<CharacterShortcut> rows, UUID characterId, int classIndex, Collection<Shortcut> from) {
        for (Shortcut shortcut : from) {
            final CharacterShortcut.CharacterShortcutBuilder row = CharacterShortcut.builder()
                    .id(CharacterShortcut.Key.builder()
                            .characterId(characterId)
                            .classIndex(classIndex)
                            .page(shortcut.getPage())
                            .slot(shortcut.getSlot())
                            .build())
                    .shortcutType(shortcut.getType());
            if (shortcut.getType() == ShortcutType.ITEM) {
                owner.findHeldItemId(shortcut.getId())
                        .ifPresent(itemId -> rows.add(row.itemId(itemId).build()));
            } else {
                final boolean leveled = (shortcut.getType() == ShortcutType.SKILL) && (shortcut.getLevel() > 0);
                rows.add(row.targetId(shortcut.getId())
                        .skillLevel(leveled ? shortcut.getLevel() : null)
                        .build());
            }
        }
    }

    // An item without a handle is held by nobody loaded: its shortcut gets handle 0, which no container holds.
    private static List<Shortcut> shortcutsOf(List<CharacterShortcut> stored) {
        return stored.stream()
                .map(row -> new Shortcut(
                        row.id().slot(),
                        row.id().page(),
                        row.shortcutType(),
                        row.itemId() == null
                                ? row.targetId()
                                : IdManager.getInstance()
                                        .findHandle(row.itemId())
                                        .orElse(0),
                        row.skillLevel() == null ? 0 : row.skillLevel(),
                        1))
                .toList();
    }

    private void apply(List<Shortcut> taken) {
        shortcuts.clear();
        for (Shortcut shortcut : taken) {
            shortcuts.put(shortcut.getSlot() + (shortcut.getPage() * MAX_SHORTCUTS_PER_BAR), shortcut);
        }

        try (ScratchBuffers.Snapshot<Shortcut> restored = ScratchBuffers.snapshot(shortcuts.values())) {
            for (Shortcut sc : restored) {
                if (sc.getType() == ShortcutType.ITEM) {
                    final Item item = owner.getInventory().getItemIncludingPending(sc.getId());
                    if (item == null) {
                        deleteShortcut(sc.getSlot(), sc.getPage());
                    } else if (item.isEtcItem()) {
                        sc.setSharedReuseGroup(item.getEtcItem().getSharedReuseGroup());
                    }
                }
            }
        }
    }

    public void updateShortcuts(int skillId, int skillLevel) {
        WorldPartition.assertOwner();
        try (ScratchBuffers.Snapshot<Shortcut> current = ScratchBuffers.snapshot(shortcuts.values())) {
            for (Shortcut sc : current) {
                if ((sc.getId() == skillId) && (sc.getType() == ShortcutType.SKILL)) {
                    final Shortcut newsc =
                            new Shortcut(sc.getSlot(), sc.getPage(), sc.getType(), sc.getId(), skillLevel, 1);
                    owner.sendPacket(new ShortcutRegister(newsc));
                    owner.registerShortcut(newsc);
                }
            }
        }
    }
}
