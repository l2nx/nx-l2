/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.seed.model;

import java.util.List;
import lombok.Builder;

/**
 * What a seeded character is, on top of the starting gear of its base class, whose sword and wand stay equipped: no
 * scenario puts another weapon on, so the kit's item is carried only.
 *
 * @param baseClassId the class created, which must be a starting class
 * @param skillId a single-target skill of the class at {@link #LEVEL}: the fighter's needs the starting sword
 * @param townSkillId a skill on oneself that is cheap and ready again within 3 s, so it can be cast for a whole run
 * @param areaSkillId {@code null} for a class whose area skills need charges or another weapon
 * @param slowSkillId {@code null} for a class without one
 * @param buffSkillIds what a party gives a character of its kind before a siege: as many buffs as it may have at this
 *     level, less one place for {@code selfBuffSkillId}, or each cast of that would push out another, and as many songs
 *     and dances. The blessing last
 */
@Builder(toBuilder = true)
public record CharacterKit(
        int race,
        int baseClassId,
        int classId,
        int skillId,
        int selfBuffSkillId,
        int townSkillId,
        Integer areaSkillId,
        Integer slowSkillId,
        int itemId,
        long itemCount,
        List<Integer> buffSkillIds) {
    public static final int LEVEL = 75;
    public static final int FEATHER_OF_BLESSING = 10649;

    public static final int FEATHERS = 1_000;

    public static final int LEATHER_BOOTS = 40;
    public static final int HASTE_POTION = 734;
    public static final int HASTE_POTIONS = 30;

    /** Gives 100 MP back. */
    public static final int MANA_POTION = 728;

    /**
     * Sixteen minutes of the boss fight for the Sorcerer that drinks the most, 143 of them. They weigh 180 each, and with half of its
     * limit a Sorcerer gets a weight penalty: from 149 on.
     */
    public static final int MANA_POTIONS = 145;

    /** Aura Flash uses up four at a time. */
    public static final int SPIRIT_ORE = 3031;

    public static final int ORES = 10_000;

    /** Keeps the other effects of whoever dies, and ends with that. Every noble casts it, for five spirit ores. */
    public static final int NOBLESSE_BLESSING = 1323;

    /** Two more buffs than the 20 of everybody, at this level. */
    public static final int DIVINE_INSPIRATION = 1405;

    public static final int DIVINE_INSPIRATION_LEVEL = 2;

    private static final int HUMAN = 0;

    private static final List<Integer> FIGHTER_BUFFS = List.of(
            1068, // Might
            1040, // Shield
            1077, // Focus
            1242, // Death Whisper
            1086, // Haste
            1240, // Guidance
            1268, // Vampiric Rage
            1045, // Bless the Body
            1048, // Bless the Soul
            1062, // Berserker Spirit
            1204, // Wind Walk
            1087, // Agility
            1036, // Magic Barrier
            1044, // Regeneration
            1388, // Greater Might
            1259, // Resist Shock
            1035, // Mental Shield
            1397, // Clarity
            1352, // Elemental Protection
            1363, // Chant of Victory
            264, // Song of Earth
            267, // Song of Warding
            268, // Song of Wind
            269, // Song of Hunter
            304, // Song of Vitality
            349, // Song of Renewal
            364, // Song of Champion
            271, // Dance of the Warrior
            274, // Dance of Fire
            275, // Dance of Fury
            310, // Dance of the Vampire
            311, // Dance of Protection
            NOBLESSE_BLESSING);

    private static final List<Integer> MAGE_BUFFS = List.of(
            1059, // Empower
            1085, // Acumen
            1303, // Wild Magic
            1078, // Concentration
            1040, // Shield
            1389, // Greater Shield
            1045, // Bless the Body
            1048, // Bless the Soul
            1062, // Berserker Spirit
            1204, // Wind Walk
            1087, // Agility
            1036, // Magic Barrier
            1044, // Regeneration
            1259, // Resist Shock
            1035, // Mental Shield
            1397, // Clarity
            1352, // Elemental Protection
            1353, // Divine Protection
            1354, // Arcane Protection
            1355, // Prophecy of Water
            264, // Song of Earth
            265, // Song of Life
            266, // Song of Water
            267, // Song of Warding
            268, // Song of Wind
            304, // Song of Vitality
            349, // Song of Renewal
            363, // Song of Meditation
            273, // Dance of the Mystic
            276, // Dance of Concentration
            365, // Dance of Siren
            311, // Dance of Protection
            NOBLESSE_BLESSING);

    /** Gladiator with Fatal Strike, War Cry and Detect Insect Weakness, and no-grade soulshots. */
    private static final CharacterKit FIGHTER = CharacterKit.builder()
            .race(HUMAN)
            .baseClassId(0)
            .classId(2)
            .skillId(190)
            .selfBuffSkillId(78)
            .townSkillId(75)
            .itemId(1835)
            .itemCount(100)
            .buffSkillIds(FIGHTER_BUFFS)
            .build();

    /** Sorcerer with Prominence, Seed of Fire, Aura Flash, Slow and Self Heal, and no-grade spiritshots. */
    private static final CharacterKit MAGE = CharacterKit.builder()
            .race(HUMAN)
            .baseClassId(10)
            .classId(12)
            .skillId(1230)
            .selfBuffSkillId(1285)
            .townSkillId(1216)
            .areaSkillId(1417)
            .slowSkillId(1160)
            .itemId(2509)
            .itemCount(100)
            .buffSkillIds(MAGE_BUFFS)
            .build();

    public static final int GREATER_BATTLE_HEAL = 1218;
    public static final int RESURRECTION = 1016;

    /** Bishop, for the healers of a siege, with the skills above and no-grade spiritshots. */
    public static final CharacterKit HEALER = MAGE.toBuilder()
            .classId(16)
            .skillId(GREATER_BATTLE_HEAL)
            .areaSkillId(null)
            .slowSkillId(null)
            .build();

    /** In pairs of indexes, as teams go by parity: each team gets both kits. */
    public static CharacterKit of(int index) {
        return (index / 2) % 2 == 0 ? FIGHTER : MAGE;
    }
}
