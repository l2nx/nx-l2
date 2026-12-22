/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.seed.model;

import java.util.Map;
import lombok.Builder;

/**
 * What a seeded character is, on top of the starting gear of its base class, whose sword and wand stay equipped: no
 * scenario puts another weapon on, so the kit's item is carried only.
 *
 * @param baseClassId the class created, which must be a starting class
 * @param skillId a single-target skill of the class at {@link #LEVEL}: the fighter's needs the starting sword
 * @param areaSkillId {@code null} for a class whose area skills need charges or another weapon
 * @param slowSkillId {@code null} for a class without one
 */
@Builder(toBuilder = true)
public record CharacterKit(
        int race,
        int baseClassId,
        int classId,
        int skillId,
        int selfBuffSkillId,
        Integer areaSkillId,
        Integer slowSkillId,
        int itemId,
        long itemCount) {
    public static final int LEVEL = 75;
    public static final int FEATHER_OF_BLESSING = 10649;

    public static final int FEATHERS = 1_000;

    public static final int LEATHER_BOOTS = 40;
    public static final int HASTE_POTION = 734;

    /** Gives 100 MP back. */
    public static final int MANA_POTION = 728;

    /** Aura Flash uses up four at a time. */
    private static final int SPIRIT_ORE = 3031;

    /** What every load bot carries, by item template. */
    public static final Map<Integer, Integer> SUPPLIES = Map.of(
            FEATHER_OF_BLESSING,
            FEATHERS,
            LEATHER_BOOTS,
            1,
            HASTE_POTION,
            1_000,
            MANA_POTION,
            10_000,
            SPIRIT_ORE,
            10_000);

    private static final int HUMAN = 0;

    /** Gladiator with Fatal Strike and War Cry, and no-grade soulshots. */
    private static final CharacterKit FIGHTER = CharacterKit.builder()
            .race(HUMAN)
            .baseClassId(0)
            .classId(2)
            .skillId(190)
            .selfBuffSkillId(78)
            .itemId(1835)
            .itemCount(1_000)
            .build();

    /** Sorcerer with Prominence, Seed of Fire, Aura Flash and Slow, and no-grade spiritshots. */
    private static final CharacterKit MAGE = CharacterKit.builder()
            .race(HUMAN)
            .baseClassId(10)
            .classId(12)
            .skillId(1230)
            .selfBuffSkillId(1285)
            .areaSkillId(1417)
            .slowSkillId(1160)
            .itemId(2509)
            .itemCount(1_000)
            .build();

    /** In pairs of indexes, as teams go by parity: each team gets both kits. */
    public static CharacterKit of(int index) {
        return (index / 2) % 2 == 0 ? FIGHTER : MAGE;
    }
}
