/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.quests.Q00348_AnArrogantSearch;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Items;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/** What Hanellin pays for a piece of work: the part of a weapon for the class of the player, with materials. */
enum HanellinsReward {
    DAGGER(
            69,
            List.of(Items.item(Goods.KRIS_EDGE, 1), Items.item(Goods.SYNTHETIC_COKES, 2)),
            List.of(Items.item(Goods.DEMONS_DAGGER_EDGE, 1), Items.item(Goods.COKES, 2)),
            PlayerClass.TREASURE_HUNTER,
            PlayerClass.PLAINS_WALKER,
            PlayerClass.ABYSS_WALKER,
            PlayerClass.ADVENTURER,
            PlayerClass.WIND_RIDER,
            PlayerClass.GHOST_HUNTER,
            PlayerClass.MALE_SOULBREAKER,
            PlayerClass.FEMALE_SOULBREAKER,
            PlayerClass.MALE_SOUL_HOUND,
            PlayerClass.FEMALE_SOUL_HOUND,
            PlayerClass.INSPECTOR,
            PlayerClass.JUDICATOR),
    FIST(
            69,
            List.of(
                    Items.item(Goods.ARTHRO_NAIL_BLADE, 1),
                    Items.item(Goods.SYNTHETIC_COKES, 2),
                    Items.item(Goods.COKES, 1)),
            List.of(Items.item(Goods.BELLION_CESTUS_EDGE, 1), Items.item(Goods.ORIHARUKON_ORE, 2)),
            PlayerClass.TYRANT,
            PlayerClass.GRAND_KHAVATARI),
    SWORD(
            69,
            List.of(Items.item(Goods.KESHANBERK_BLADE, 1), Items.item(Goods.SYNTHETIC_COKES, 2)),
            List.of(Items.item(Goods.SWORD_OF_DAMASCUS_BLADE, 1), Items.item(Goods.ORIHARUKON_ORE, 2)),
            PlayerClass.PALADIN,
            PlayerClass.DARK_AVENGER,
            PlayerClass.PROPHET,
            PlayerClass.TEMPLE_KNIGHT,
            PlayerClass.SWORDSINGER,
            PlayerClass.SHILLIEN_KNIGHT,
            PlayerClass.BLADEDANCER,
            PlayerClass.SHILLIEN_ELDER,
            PlayerClass.PHOENIX_KNIGHT,
            PlayerClass.HELL_KNIGHT,
            PlayerClass.HIEROPHANT,
            PlayerClass.EVA_TEMPLAR,
            PlayerClass.SWORD_MUSE,
            PlayerClass.SHILLIEN_TEMPLAR,
            PlayerClass.SPECTRAL_DANCER,
            PlayerClass.SHILLIEN_SAINT),
    BOW(
            69,
            List.of(Items.item(Goods.DARK_ELVEN_LONGBOW_SHAFT, 1), Items.item(Goods.SYNTHETIC_COKES, 2)),
            List.of(Items.item(Goods.BOW_OF_PERIL_SHAFT, 1), Items.item(Goods.COARSE_BONE_POWDER, 9)),
            PlayerClass.HAWKEYE,
            PlayerClass.SILVER_RANGER,
            PlayerClass.PHANTOM_RANGER,
            PlayerClass.SAGITTARIUS,
            PlayerClass.MOONLIGHT_SENTINEL,
            PlayerClass.GHOST_SENTINEL,
            PlayerClass.ARBALESTER,
            PlayerClass.TRICKSTER),
    BLUNT(
            69,
            List.of(
                    Items.item(Goods.HEAVY_WAR_AXE_HEAD, 1),
                    Items.item(Goods.SYNTHETIC_COKES, 2),
                    Items.item(Goods.COKES, 1)),
            List.of(Items.item(Goods.ART_OF_BATTLE_AXE_BLADE, 1), Items.item(Goods.ORIHARUKON_ORE, 2)),
            PlayerClass.GLADIATOR,
            PlayerClass.BISHOP,
            PlayerClass.ELDER,
            PlayerClass.DUELIST,
            PlayerClass.CARDINAL,
            PlayerClass.EVA_SAINT),
    SPEAR(
            63,
            List.of(Items.item(Goods.GREAT_AXE_HEAD, 1), Items.item(Goods.ENRIA, 1), Items.item(Goods.COKES, 1)),
            List.of(Items.item(Goods.LANCE_BLADE, 1), Items.item(Goods.ORIHARUKON_ORE, 2)),
            PlayerClass.WARLORD,
            PlayerClass.BOUNTY_HUNTER,
            PlayerClass.WARSMITH,
            PlayerClass.DREADNOUGHT,
            PlayerClass.FORTUNE_SEEKER,
            PlayerClass.MAESTRO),
    STAFF(
            63,
            List.of(
                    Items.item(Goods.SPRITES_STAFF_HEAD, 1),
                    Items.item(Goods.ORIHARUKON_ORE, 4),
                    Items.item(Goods.COARSE_BONE_POWDER, 1)),
            List.of(Items.item(Goods.EVIL_SPIRIT_HEAD, 1), Items.item(Goods.ANIMAL_BONE, 5)),
            PlayerClass.SORCERER,
            PlayerClass.SPELLSINGER,
            PlayerClass.OVERLORD,
            PlayerClass.ARCHMAGE,
            PlayerClass.MYSTIC_MUSE,
            PlayerClass.DOMINATOR),
    KNIFE(
            List.of(
                    Items.item(Goods.HELL_KNIFE_EDGE, 1),
                    Items.item(Goods.SYNTHETIC_COKES, 2),
                    Items.item(Goods.ANIMAL_BONE, 2)),
            PlayerClass.NECROMANCER,
            PlayerClass.SPELLHOWLER,
            PlayerClass.SOULTAKER,
            PlayerClass.STORM_SCREAMER),
    GREAT_SWORD(
            List.of(
                    Items.item(Goods.GREAT_SWORD_BLADE, 1),
                    Items.item(Goods.VARNISH_OF_PURITY, 2),
                    Items.item(Goods.SYNTHETIC_COKES, 2)),
            PlayerClass.DESTROYER,
            PlayerClass.TITAN,
            PlayerClass.BERSERKER,
            PlayerClass.DOOMBRINGER),
    SWORD_OF_A_SUMMONER(
            List.of(Items.item(Goods.SWORD_OF_DAMASCUS_BLADE, 1), Items.item(Goods.ENRIA, 1)),
            PlayerClass.ELEMENTAL_SUMMONER,
            PlayerClass.PHANTOM_SUMMONER,
            PlayerClass.ELEMENTAL_MASTER,
            PlayerClass.SPECTRAL_MASTER),
    SWORD_OF_A_WARCRYER(
            List.of(
                    Items.item(Goods.SWORD_OF_VALHALLA_BLADE, 1),
                    Items.item(Goods.ORIHARUKON_ORE, 1),
                    Items.item(Goods.VARNISH_OF_PURITY, 1)),
            PlayerClass.WARCRYER,
            PlayerClass.DOOMCRYER),
    AXE_OF_A_WARLOCK(
            List.of(Items.item(Goods.ART_OF_BATTLE_AXE_BLADE, 1), Items.item(Goods.ENRIA, 1)),
            PlayerClass.WARLOCK,
            PlayerClass.ARCANA_LORD);

    private static final int ADENA_FOR_THE_OTHER_CLASSES = 49_000;

    private final Set<PlayerClass> classes;
    private final int higherLevel;
    private final List<ItemHolder> below;
    private final List<ItemHolder> fromThatLevel;

    HanellinsReward(List<ItemHolder> atEveryLevel, PlayerClass... classes) {
        this(0, atEveryLevel, atEveryLevel, classes);
    }

    HanellinsReward(int higherLevel, List<ItemHolder> below, List<ItemHolder> fromThatLevel, PlayerClass... classes) {
        this.classes = Set.of(classes);
        this.higherLevel = higherLevel;
        this.below = below;
        this.fromThatLevel = fromThatLevel;
    }

    static void pay(Items items, Player player) {
        Arrays.stream(values())
                .filter(reward -> reward.classes.contains(player.getPlayerClass()))
                .findFirst()
                .ifPresentOrElse(
                        reward -> reward.goodsFor(player)
                                .forEach(goods -> items.give(player, goods.getId(), goods.getCount())),
                        () -> items.rewardAdena(player, ADENA_FOR_THE_OTHER_CLASSES));
    }

    private List<ItemHolder> goodsFor(Player player) {
        return player.getLevel() < higherLevel ? below : fromThatLevel;
    }

    /** Apart, because the constants of an enum cannot use a field that stands after them. */
    private static final class Goods {
        private static final int ANIMAL_BONE = 1872;
        private static final int ORIHARUKON_ORE = 1874;
        private static final int COKES = 1879;
        private static final int COARSE_BONE_POWDER = 1881;
        private static final int VARNISH_OF_PURITY = 1887;
        private static final int SYNTHETIC_COKES = 1888;
        private static final int ENRIA = 4042;
        private static final int GREAT_SWORD_BLADE = 4104;
        private static final int HEAVY_WAR_AXE_HEAD = 4105;
        private static final int SPRITES_STAFF_HEAD = 4106;
        private static final int KESHANBERK_BLADE = 4107;
        private static final int SWORD_OF_VALHALLA_BLADE = 4108;
        private static final int KRIS_EDGE = 4109;
        private static final int HELL_KNIFE_EDGE = 4110;
        private static final int ARTHRO_NAIL_BLADE = 4111;
        private static final int DARK_ELVEN_LONGBOW_SHAFT = 4112;
        private static final int GREAT_AXE_HEAD = 4113;
        private static final int SWORD_OF_DAMASCUS_BLADE = 4114;
        private static final int LANCE_BLADE = 4115;
        private static final int ART_OF_BATTLE_AXE_BLADE = 4117;
        private static final int EVIL_SPIRIT_HEAD = 4118;
        private static final int DEMONS_DAGGER_EDGE = 4119;
        private static final int BELLION_CESTUS_EDGE = 4120;
        private static final int BOW_OF_PERIL_SHAFT = 4121;
    }
}
