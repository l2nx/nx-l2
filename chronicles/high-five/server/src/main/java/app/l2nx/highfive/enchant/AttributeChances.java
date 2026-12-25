/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.item.enums.AttributeStoneType;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.EnumMap;
import java.util.Map;

/** The chances a game master may set in play. Until then they are those of the settings; a reload does not take them back. */
@SingleWriter
public final class AttributeChances {
    private static final Map<AttributeStoneType, Double> SET_IN_PLAY = new EnumMap<>(AttributeStoneType.class);

    private AttributeChances() {}

    /** @return in percent */
    public static double of(AttributeStoneType stone) {
        WorldPartition.assertOwner();
        final Double inPlay = SET_IN_PLAY.get(stone);
        if (inPlay != null) {
            return inPlay;
        }
        final AttributeSettings.Chance chance = GameSettings.ATTRIBUTE.get().chance();
        return switch (stone) {
            case STONE, ROUGH_ORE -> chance.stone();
            case CRYSTAL -> chance.crystal();
            case JEWEL -> chance.jewel();
            case ENERGY -> chance.energy();
        };
    }

    /** @param chance in percent */
    public static void set(AttributeStoneType stone, double chance) {
        WorldPartition.assertOwner();
        if (!(chance >= 0) || (chance > 100)) {
            throw new IllegalArgumentException("A chance is from 0 to 100, not " + chance);
        }
        SET_IN_PLAY.put(stone, chance);
        if (stone == AttributeStoneType.STONE) {
            SET_IN_PLAY.put(AttributeStoneType.ROUGH_ORE, chance);
        }
    }
}
