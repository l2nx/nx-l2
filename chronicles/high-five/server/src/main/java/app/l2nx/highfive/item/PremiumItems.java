/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.item;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.PremiumItem;
import app.l2nx.highfive.repository.character.model.CharacterPremiumItem;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** The items an NPC keeps for a player, bought or given from outside of the game, by the number they are asked for. */
public final class PremiumItems {
    private static final ComponentKey<Kept> KEPT = ComponentKey.of(Kept.class);

    private PremiumItems() {}

    private record Kept(Int2ObjectLinkedOpenHashMap<PremiumItem> items) {}

    public static void load(Player player, List<CharacterPremiumItem> stored) {
        if (stored.isEmpty()) {
            return;
        }
        final Int2ObjectLinkedOpenHashMap<PremiumItem> items = new Int2ObjectLinkedOpenHashMap<>(stored.size());
        for (CharacterPremiumItem item : stored) {
            items.put(item.id().itemNum(), new PremiumItem(item.itemTemplateId(), item.count(), item.senderName()));
        }
        KEPT.attach(player, new Kept(items));
    }

    public static Map<Integer, PremiumItem> of(Player player) {
        final Kept kept = KEPT.get(player);
        return kept == null ? Map.of() : Int2ObjectMaps.unmodifiable(new Int2ObjectLinkedOpenHashMap<>(kept.items()));
    }

    public static boolean hasAny(Player player) {
        return KEPT.get(player) != null;
    }

    /** @return {@code null} for a number none has */
    public static @Nullable PremiumItem find(Player player, int number) {
        final Kept kept = KEPT.get(player);
        return kept == null ? null : kept.items().get(number);
    }

    /** @param left of the item, none of it for one that is taken whole */
    public static void leave(Player player, int number, long left) {
        final Int2ObjectLinkedOpenHashMap<PremiumItem> items =
                KEPT.require(player).items();
        if (left > 0) {
            items.get(number).updateCount(left);
            return;
        }
        items.remove(number);
        if (items.isEmpty()) {
            KEPT.detach(player);
        }
    }

    public static List<CharacterPremiumItem> rowsOf(Player player) {
        final Kept kept = KEPT.get(player);
        if (kept == null) {
            return List.of();
        }
        final List<CharacterPremiumItem> rows = new ArrayList<>(kept.items().size());
        kept.items()
                .forEach((number, item) -> rows.add(CharacterPremiumItem.builder()
                        .id(new CharacterPremiumItem.Key(player.getCharacterId(), number))
                        .itemTemplateId(item.getItemId())
                        .count(item.getCount())
                        .senderName(item.getSender())
                        .build()));
        return rows;
    }
}
