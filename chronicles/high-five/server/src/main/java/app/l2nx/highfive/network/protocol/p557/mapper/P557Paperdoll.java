/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.entity.itemcontainer.Inventory;
import java.util.ArrayList;
import java.util.List;
import lombok.Builder;

/** Where the client shows what a High Five character wears. It has more slots, for items High Five does not have. */
final class P557Paperdoll {
    private static final int FIRST_TALISMAN = 24;
    private static final int TALISMANS = 6;
    private static final int BELT = 30;
    // The client's slots 0 to 18.
    private static final int[] FIRST = {
        Inventory.PAPERDOLL_UNDER,
        Inventory.PAPERDOLL_REAR,
        Inventory.PAPERDOLL_LEAR,
        Inventory.PAPERDOLL_NECK,
        Inventory.PAPERDOLL_RFINGER,
        Inventory.PAPERDOLL_LFINGER,
        Inventory.PAPERDOLL_HEAD,
        Inventory.PAPERDOLL_RHAND,
        Inventory.PAPERDOLL_LHAND,
        Inventory.PAPERDOLL_GLOVES,
        Inventory.PAPERDOLL_CHEST,
        Inventory.PAPERDOLL_LEGS,
        Inventory.PAPERDOLL_FEET,
        Inventory.PAPERDOLL_CLOAK,
        Inventory.PAPERDOLL_RHAND,
        Inventory.PAPERDOLL_HAIR,
        Inventory.PAPERDOLL_HAIR2,
        Inventory.PAPERDOLL_RBRACELET,
        Inventory.PAPERDOLL_LBRACELET,
    };

    /** In the order of the client. */
    static final List<Slot> SLOTS = slots();

    private P557Paperdoll() {}

    /** @param worn a slot of {@link Inventory} */
    @Builder(toBuilder = true)
    record Slot(int client, int worn) {}

    private static List<Slot> slots() {
        final List<Slot> slots = new ArrayList<>();
        for (int client = 0; client < FIRST.length; client++) {
            slots.add(Slot.builder().client(client).worn(FIRST[client]).build());
        }
        for (int talisman = 0; talisman < TALISMANS; talisman++) {
            slots.add(Slot.builder()
                    .client(FIRST_TALISMAN + talisman)
                    .worn(Inventory.PAPERDOLL_DECO1 + talisman)
                    .build());
        }
        slots.add(Slot.builder().client(BELT).worn(Inventory.PAPERDOLL_BELT).build());
        return List.copyOf(slots);
    }
}
