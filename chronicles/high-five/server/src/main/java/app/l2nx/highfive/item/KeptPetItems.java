/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.managers.ItemManager;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** The pet items while no pet carries them: stored under the master, they wait in memory for the next summon. */
public final class KeptPetItems {
    private static final ComponentKey<Kept> KEPT = ComponentKey.of(Kept.class);
    private static final ComponentKey<ControlItemsHeld> HELD = ComponentKey.of(ControlItemsHeld.class);

    private KeptPetItems() {}

    private record ControlItemsHeld() {}

    public static List<Item> of(Player master) {
        final Kept kept = KEPT.get(master);
        return kept == null ? List.of() : List.copyOf(kept.items());
    }

    /** While a pet has something in its bag, the item that calls it is not sold, traded or dropped. */
    public static void holdControlItems(Player master, boolean held) {
        if (held) {
            HELD.attach(master, new ControlItemsHeld());
        } else {
            HELD.detach(master);
        }
    }

    public static boolean areControlItemsHeld(Player master) {
        return HELD.get(master) != null;
    }

    /** The master keeps none of them any more. */
    public static List<Item> takeFrom(Player master) {
        final List<Item> taken = of(master);
        KEPT.detach(master);
        return taken;
    }

    public static void keep(Player master, Collection<Item> items) {
        final Kept kept = KEPT.get(master);
        if (kept != null) {
            kept.items().addAll(items);
        } else if (!items.isEmpty()) {
            KEPT.attach(master, new Kept(new ArrayList<>(items)));
        }
    }

    /** @return whether the item was one of them */
    public static boolean destroy(Player master, ItemProcessType process, Item item) {
        final Kept kept = KEPT.get(master);
        if ((kept == null) || !kept.items().remove(item)) {
            return false;
        }

        holdControlItems(master, !kept.items().isEmpty());
        ItemManager.destroyItem(process, item, master, null);
        return true;
    }

    /** The master leaves the memory; the rows stay. */
    public static void forget(Player master) {
        takeFrom(master).forEach(LiveItems::remove);
    }

    private record Kept(List<Item> items) {}
}
