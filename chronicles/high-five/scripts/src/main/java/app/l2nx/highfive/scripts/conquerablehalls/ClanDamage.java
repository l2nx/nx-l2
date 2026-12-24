/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.conquerablehalls;

import app.l2nx.highfive.entity.clan.Clan;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** How much each clan has hurt the lord of a hall in one siege. */
public final class ClanDamage {
    private final Map<Clan, Long> byClan = new LinkedHashMap<>();

    public void add(Clan clan, int damage) {
        byClan.merge(clan, (long) damage, Long::sum);
    }

    public Optional<Clan> most() {
        return byClan.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey);
    }
}
