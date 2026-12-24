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
package app.l2nx.highfive.pet;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** What a player can tell its servitor or pet, by the number of the action, which both clients share. */
public sealed interface SummonOrder {
    int number();

    /** Obeyed by nobody: it is the player who mounts, or dismounts. */
    record Mount(int number) implements SummonOrder {}

    /** @param isForPet or else for a servitor */
    record Simple(int number, boolean isForPet, Kind kind) implements SummonOrder {}

    /**
     * @param name of the skill in the parameters of the NPC, {@code null} when it goes by the id
     * @param id {@code null} when it goes by the name
     */
    record UseSkill(int number, boolean isForPet, String name, Integer id, Aim aim) implements SummonOrder {}

    enum Kind {
        FOLLOW_OR_STAY,
        ATTACK,
        STOP,
        MOVE,
        SEND_AWAY,
        /** Of a baby pet: whether it helps its owner and uses skills. */
        SWITCH_STATE,
        SPEAK
    }

    enum Aim {
        /** Of the owner. */
        TARGET,
        OWNER,
        DOOR,
        /** A door, or a flag of a siege. */
        WALL
    }

    /** @return {@code null} for an action that is no order */
    static SummonOrder byNumber(int number) {
        return Table.BY_NUMBER.get(number);
    }

    /** Whether the client has the order in the window of a transformed character. */
    default boolean isForTheTransformed() {
        return number() < 5000 && number() != 38 && (number() < 1086 || number() > 1088);
    }

    final class Table {
        private static final SummonOrder[] SKILLS = {
            // @formatter:off
            servitor(32, "DDMagic"), // Wild Hog Cannon - Wild Cannon
            servitor(36, "RangeDebuff"), // Soulless - Toxic Smoke
            servitor(39, "RangeDD"), // Soulless - Parasite Burst
            servitor(41, 4230, Aim.WALL), // Wild Hog Cannon - Attack
            servitor(42, "HealMagic"), // Kai the Cat - Self Damage Shield
            servitor(43, "DDMagic"), // Merrow the Unicorn - Hydro Screw
            servitor(44, "DDMagic"), // Big Boom - Boom Attack
            servitor(45, "HealMagic", Aim.OWNER), // Boxer the Unicorn - Master Recharge
            servitor(46, "DDMagic"), // Mew the Cat - Mega Storm Strike
            servitor(47, "DDMagic"), // Silhouette - Steal Blood
            servitor(48, "DDMagic"), // Mechanic Golem - Mech. Cannon
            servitor(1000, 4079, Aim.DOOR), // Siege Golem - Siege Hammer
            pet(1003, "PhysicalSpecial"), // Wind Hatchling/Strider - Wild Stun
            pet(1004, "Buff", Aim.OWNER), // Wind Hatchling/Strider - Wild Defense
            pet(1005, "DDMagic"), // Star Hatchling/Strider - Bright Burst
            pet(1006, "Heal", Aim.OWNER), // Star Hatchling/Strider - Bright Heal
            servitor(1007, "Buff1", Aim.OWNER), // Feline Queen - Blessing of Queen
            servitor(1008, "Buff2", Aim.OWNER), // Feline Queen - Gift of Queen
            servitor(1009, "DDMagic"), // Feline Queen - Cure of Queen
            servitor(1010, "Buff1", Aim.OWNER), // Unicorn Seraphim - Blessing of Seraphim
            servitor(1011, "Buff2", Aim.OWNER), // Unicorn Seraphim - Gift of Seraphim
            servitor(1012, "DDMagic"), // Unicorn Seraphim - Cure of Seraphim
            servitor(1013, "DeBuff1"), // Nightshade - Curse of Shade
            servitor(1014, "DeBuff2"), // Nightshade - Mass Curse of Shade
            servitor(1015, "Heal"), // Nightshade - Shade Sacrifice
            servitor(1016, "PhysicalSpecial1"), // Cursed Man - Cursed Blow
            servitor(1017, "PhysicalSpecial2"), // Cursed Man - Cursed Strike
            servitor(1031, "PhysicalSpecial1"), // Feline King - Slash
            servitor(1032, "PhysicalSpecial2"), // Feline King - Spinning Slash
            servitor(1033, "PhysicalSpecial3"), // Feline King - Hold of King
            servitor(1034, "PhysicalSpecial1"), // Magnus the Unicorn - Whiplash
            servitor(1035, "PhysicalSpecial2"), // Magnus the Unicorn - Tridal Wave
            servitor(1036, "PhysicalSpecial1"), // Spectral Lord - Corpse Kaboom
            servitor(1037, "PhysicalSpecial2"), // Spectral Lord - Dicing Death
            servitor(1038, "PhysicalSpecial3"), // Spectral Lord - Dark Curse
            servitor(1039, 5110), // Swoop Cannon - Cannon Fodder
            servitor(1040, 5111), // Swoop Cannon - Big Bang
            pet(1041, "Skill01"), // Great Wolf - Bite Attack
            pet(1042, "Skill03"), // Great Wolf - Maul
            pet(1043, "Skill02"), // Great Wolf - Cry of the Wolf
            pet(1044, "Skill04"), // Great Wolf - Awakening
            pet(1045, 5584), // Great Wolf - Howl
            pet(1046, 5585), // Strider - Roar
            servitor(1047, 5580), // Divine Beast - Bite
            servitor(1048, 5581), // Divine Beast - Stun Attack
            servitor(1049, 5582), // Divine Beast - Fire Breath
            servitor(1050, 5583), // Divine Beast - Roar
            servitor(1051, "buff3"), // Feline Queen - Bless The Body
            servitor(1052, "buff4"), // Feline Queen - Bless The Soul
            servitor(1053, "buff5"), // Feline Queen - Haste
            servitor(1054, "buff3"), // Unicorn Seraphim - Acumen
            servitor(1055, "buff4"), // Unicorn Seraphim - Clarity
            servitor(1056, "buff5"), // Unicorn Seraphim - Empower
            servitor(1057, "buff6"), // Unicorn Seraphim - Wild Magic
            servitor(1058, "buff3"), // Nightshade - Death Whisper
            servitor(1059, "buff4"), // Nightshade - Focus
            servitor(1060, "buff5"), // Nightshade - Guidance
            pet(1061, 5745), // Wild Beast Fighter, White Weasel - Death blow
            pet(1062, 5746), // Wild Beast Fighter - Double attack
            pet(1063, 5747), // Wild Beast Fighter - Spin attack
            pet(1064, 5748), // Wild Beast Fighter - Meteor Shower
            pet(1065, 5753), // Fox Shaman and others - Awakening
            pet(1066, 5749), // Fox Shaman, Spirit Shaman - Thunder Bolt
            pet(1067, 5750), // Fox Shaman, Spirit Shaman - Flash
            pet(1068, 5751), // Fox Shaman, Spirit Shaman - Lightning Wave
            pet(1069, 5752), // Fox Shaman, Fairy Princess - Flare
            pet(1070, 5771), // White Weasel and others - Buff control
            pet(1071, "DDMagic"), // Tigress - Power Strike
            pet(1072, 6046), // Toy Knight - Piercing attack
            pet(1073, 6047), // Toy Knight - Whirlwind
            pet(1074, 6048), // Toy Knight - Lance Smash
            pet(1075, 6049), // Toy Knight - Battle Cry
            pet(1076, 6050), // Turtle Ascetic - Power Smash
            pet(1077, 6051), // Turtle Ascetic - Energy Burst
            pet(1078, 6052), // Turtle Ascetic - Shockwave
            pet(1079, 6053), // Turtle Ascetic - Howl
            servitor(1080, 6041), // Phoenix Rush
            servitor(1081, 6042), // Phoenix Cleanse
            servitor(1082, 6043), // Phoenix Flame Feather
            servitor(1083, 6044), // Phoenix Flame Beak
            servitor(1086, 6094), // Panther Cancel
            servitor(1087, 6095), // Panther Dark Claw
            servitor(1088, 6096), // Panther Fatal Claw
            pet(1089, 6199), // Deinonychus - Tail Strike
            pet(1090, 6205), // Guardian's Strider - Strider Bite
            pet(1091, 6206), // Guardian's Strider - Strider Fear
            pet(1092, 6207), // Guardian's Strider - Strider Dash
            pet(1093, 6618), // Maguen - Maguen Strike
            pet(1094, 6681), // Maguen - Maguen Wind Walk
            pet(1095, 6619), // Elite Maguen - Maguen Power Strike
            pet(1096, 6682), // Elite Maguen - Elite Maguen Wind Walk
            pet(1097, 6683), // Maguen - Maguen Return
            pet(1098, 6684), // Elite Maguen - Maguen Party Return
            pet(5000, 23155), // Baby Rudolph - Reindeer Scratch
            pet(5001, 23167), // Deseloph and others - Rosy Seduction
            pet(5002, 23168), // Deseloph and others - Critical Seduction
            pet(5003, 5749), // Hyum, Lapham, Hyum, Lapham - Thunder Bolt
            pet(5004, 5750), // Hyum, Lapham, Hyum, Lapham - Flash
            pet(5005, 5751), // Hyum, Lapham, Hyum, Lapham - Lightning Wave
            pet(5006, 5771), // Deseloph and others - Buff Control
            pet(5007, 6046), // Deseloph, Lilias, Deseloph, Lilias - Piercing Attack
            pet(5008, 6047), // Deseloph, Lilias, Deseloph, Lilias - Spin Attack
            pet(5009, 6048), // Deseloph, Lilias, Deseloph, Lilias - Smash
            pet(5010, 6049), // Deseloph, Lilias, Deseloph, Lilias - Ignite
            pet(5011, 6050), // Rekang, Mafum, Rekang, Mafum - Power Smash
            pet(5012, 6051), // Rekang, Mafum, Rekang, Mafum - Energy Burst
            pet(5013, 6052), // Rekang, Mafum, Rekang, Mafum - Shockwave
            pet(5014, 6053), // Rekang, Mafum, Rekang, Mafum - Ignite
            // @formatter:on
        };

        private static final Map<Integer, SummonOrder> BY_NUMBER = Stream.concat(
                        Stream.of(
                                new Simple(15, true, Kind.FOLLOW_OR_STAY),
                                new Simple(16, true, Kind.ATTACK),
                                new Simple(17, true, Kind.STOP),
                                new Simple(19, true, Kind.SEND_AWAY),
                                new Simple(54, true, Kind.MOVE),
                                new Simple(21, false, Kind.FOLLOW_OR_STAY),
                                new Simple(22, false, Kind.ATTACK),
                                new Simple(23, false, Kind.STOP),
                                new Simple(52, false, Kind.SEND_AWAY),
                                new Simple(53, false, Kind.MOVE),
                                new Mount(38),
                                new Simple(1001, true, Kind.SPEAK),
                                new Simple(1084, true, Kind.SWITCH_STATE),
                                new Simple(5015, true, Kind.SWITCH_STATE)),
                        Arrays.stream(SKILLS))
                .collect(Collectors.toUnmodifiableMap(SummonOrder::number, Function.identity()));

        private Table() {}

        private static SummonOrder pet(int number, String name) {
            return pet(number, name, Aim.TARGET);
        }

        private static SummonOrder pet(int number, String name, Aim aim) {
            return new UseSkill(number, true, name, null, aim);
        }

        private static SummonOrder pet(int number, int id) {
            return new UseSkill(number, true, null, id, Aim.TARGET);
        }

        private static SummonOrder servitor(int number, String name) {
            return servitor(number, name, Aim.TARGET);
        }

        private static SummonOrder servitor(int number, String name, Aim aim) {
            return new UseSkill(number, false, name, null, aim);
        }

        private static SummonOrder servitor(int number, int id) {
            return servitor(number, id, Aim.TARGET);
        }

        private static SummonOrder servitor(int number, int id, Aim aim) {
            return new UseSkill(number, false, null, id, aim);
        }
    }
}
