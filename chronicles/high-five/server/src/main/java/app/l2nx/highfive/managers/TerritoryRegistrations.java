/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import app.l2nx.highfive.entity.clan.Clan;
import it.unimi.dsi.fastutil.ints.Int2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.objects.Reference2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2IntMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Who fights for the territory of which castle in one war. Owners of a castle are not registered. */
final class TerritoryRegistrations {
    private final Reference2IntMap<Clan> clans = new Reference2IntLinkedOpenHashMap<>();
    private final Int2IntMap mercenaries = new Int2IntLinkedOpenHashMap();

    void register(int castleId, Clan clan) {
        clans.put(clan, castleId);
    }

    void registerMercenary(int castleId, int objectId) {
        mercenaries.put(objectId, castleId);
    }

    void remove(int castleId, Clan clan) {
        clans.remove(clan, castleId);
    }

    void removeMercenary(int castleId, int objectId) {
        mercenaries.remove(objectId, castleId);
    }

    /** @return the castle, 0 for a clan that is not registered */
    int castleOf(Clan clan) {
        return clans.getInt(clan);
    }

    /** @return the castle, 0 for who is not registered */
    int castleOfMercenary(int objectId) {
        return mercenaries.get(objectId);
    }

    Collection<Clan> clans() {
        return clans.keySet();
    }

    Collection<Integer> mercenaries() {
        return mercenaries.keySet();
    }

    List<Clan> clansOf(int castleId) {
        final List<Clan> registered = new ArrayList<>();
        for (Reference2IntMap.Entry<Clan> entry : clans.reference2IntEntrySet()) {
            if (entry.getIntValue() == castleId) {
                registered.add(entry.getKey());
            }
        }
        return List.copyOf(registered);
    }

    List<Integer> mercenariesOf(int castleId) {
        final List<Integer> registered = new ArrayList<>();
        for (Int2IntMap.Entry entry : mercenaries.int2IntEntrySet()) {
            if (entry.getIntValue() == castleId) {
                registered.add(entry.getIntKey());
            }
        }
        return List.copyOf(registered);
    }
}
