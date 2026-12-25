/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import app.l2nx.highfive.data.xml.LevelUpCrystalData;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Which crystals grow, and with the souls of which monsters. */
@Component
public class SoulCrystals {
    /** Of every stage that has a next one. */
    public Collection<SoulCrystal> all() {
        return LevelUpCrystalData.getInstance().getSoulCrystals().values();
    }

    public Set<Integer> monstersWithASoul() {
        return LevelUpCrystalData.getInstance().getNpcsSoulInfo().keySet();
    }

    /** @return what the monster does for a crystal, by the stage of the crystal; empty for one without a soul */
    public Map<Integer, LevelingSoulCrystalInfo> soulsOf(int npcId) {
        return LevelUpCrystalData.getInstance().getNpcsSoulInfo().getOrDefault(npcId, Map.of());
    }
}
