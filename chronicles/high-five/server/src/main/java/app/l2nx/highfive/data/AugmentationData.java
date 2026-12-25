/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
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
package app.l2nx.highfive.data;

import app.l2nx.highfive.augmentation.LifeStone;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.data.xml.IXmlReader;
import app.l2nx.highfive.data.xml.OptionData;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.mechanics.options.Augmentation;
import app.l2nx.highfive.mechanics.options.Options;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.Node;

/**
 * Loads augmentation bonuses and skills.
 * @author durgus, Gigiikun
 */
@Slf4j
public class AugmentationData implements IXmlReader {
    private static final String ACCESSORY_CHANCES = "retailchances_accessory.xml";

    // stats
    private static final int STAT_BLOCKSIZE = 3640;
    private static final int STAT_SUBBLOCKSIZE = 91;
    public static final int MIN_SKILL_ID = STAT_BLOCKSIZE * 4;

    // skills
    private static final int BLUE_START = 14561;
    private static final int SKILLS_BLOCKSIZE = 178;

    // basestats
    private static final int BASESTAT_STR = 16341;
    private static final int BASESTAT_MEN = 16344;

    // accessory
    private static final int ACC_START = 16669;
    private static final int ACC_BLOCKS_NUM = 10;
    private static final int ACC_STAT_SUBBLOCKSIZE = 21;

    private static final int ACC_RING_START = ACC_START;
    private static final int ACC_RING_SKILLS = 18;
    private static final int ACC_RING_BLOCKSIZE = ACC_RING_SKILLS + (4 * ACC_STAT_SUBBLOCKSIZE);
    private static final int ACC_RING_END = (ACC_RING_START + (ACC_BLOCKS_NUM * ACC_RING_BLOCKSIZE)) - 1;

    private static final int ACC_EAR_START = ACC_RING_END + 1;
    private static final int ACC_EAR_SKILLS = 18;
    private static final int ACC_EAR_BLOCKSIZE = ACC_EAR_SKILLS + (4 * ACC_STAT_SUBBLOCKSIZE);
    private static final int ACC_EAR_END = (ACC_EAR_START + (ACC_BLOCKS_NUM * ACC_EAR_BLOCKSIZE)) - 1;

    private static final int ACC_NECK_START = ACC_EAR_END + 1;
    private static final int ACC_NECK_SKILLS = 24;
    private static final int ACC_NECK_BLOCKSIZE = ACC_NECK_SKILLS + (4 * ACC_STAT_SUBBLOCKSIZE);

    private List<List<Integer>> blueSkills = new ArrayList<>();
    private List<List<Integer>> purpleSkills = new ArrayList<>();
    private List<List<Integer>> redSkills = new ArrayList<>();

    private List<AugmentationChance> augmentationChances = new ArrayList<>();
    private List<AugmentationChance> augmentationChancesAcc = new ArrayList<>();

    protected AugmentationData() {
        for (int i = 0; i < 10; i++) {
            blueSkills.add(new ArrayList<>());
            purpleSkills.add(new ArrayList<>());
            redSkills.add(new ArrayList<>());
        }

        load();
        blueSkills = blueSkills.stream().map(List::copyOf).toList();
        purpleSkills = purpleSkills.stream().map(List::copyOf).toList();
        redSkills = redSkills.stream().map(List::copyOf).toList();
        augmentationChances = List.copyOf(augmentationChances);
        augmentationChancesAcc = List.copyOf(augmentationChancesAcc);
        if (!PlayerConfig.RETAIL_LIKE_AUGMENTATION) {
            for (int i = 0; i < 10; i++) {
                log.info(
                        "Loaded {} blue, {} purple and {} red skills for lifeStoneLevel {}",
                        blueSkills.get(i).size(),
                        purpleSkills.get(i).size(),
                        redSkills.get(i).size(),
                        i);
            }
        } else {
            log.info("Loaded {} augmentations.", augmentationChances.size());
            log.info("Loaded {} accessory augmentations.", augmentationChancesAcc.size());
        }
    }

    public class AugmentationChance {
        @Getter
        private final String weaponType;

        @Getter
        private final int stoneId;

        @Getter
        private final int variationId;

        @Getter
        private final int categoryChance;

        @Getter
        private final int augmentId;

        @Getter
        private final float augmentChance;

        public AugmentationChance(
                String weaponType,
                int stoneId,
                int variationId,
                int categoryChance,
                int augmentId,
                float augmentChance) {
            this.weaponType = weaponType;
            this.stoneId = stoneId;
            this.variationId = variationId;
            this.categoryChance = categoryChance;
            this.augmentId = augmentId;
            this.augmentChance = augmentChance;
        }
    }

    @Override
    public void load() {
        if (PlayerConfig.RETAIL_LIKE_AUGMENTATION) {
            read("retailchances.xml");
        } else {
            read("augmentation_skillmap.xml");
        }
        if (PlayerConfig.RETAIL_LIKE_AUGMENTATION_ACCESSORY) {
            read(ACCESSORY_CHANCES);
        }
    }

    private void read(String name) {
        parseFile(new File(ServerConfig.DATAPACK_ROOT, "data/stats/augmentation/" + name));
    }

    @Override
    public void parseDocument(Document document, File file) {
        final List<AugmentationChance> chances =
                file.getName().equals(ACCESSORY_CHANCES) ? augmentationChancesAcc : augmentationChances;
        forEach(document, "list", list -> {
            forEach(list, "augmentation", this::readSkill);
            forEach(list, "weapon", weapon -> forEach(weapon, "stone", stone -> readStone(weapon, stone, chances)));
        });
    }

    /** Only new augmentations need these; the client expects another id to show the skill of an item. */
    private void readSkill(Node augmentation) {
        final int id = parseInteger(augmentation.getAttributes(), "id");
        final int lifeStoneLevel = (id - BLUE_START) / SKILLS_BLOCKSIZE;
        forEach(augmentation, "type", type -> {
            final List<List<Integer>> skills = switch (parseString(type.getAttributes(), "val")) {
                case "blue" -> blueSkills;
                case "purple" -> purpleSkills;
                default -> redSkills;
            };
            skills.get(lifeStoneLevel).add(id);
        });
    }

    private void readStone(Node weapon, Node stone, List<AugmentationChance> chances) {
        final String weaponType = parseString(weapon.getAttributes(), "type");
        final int stoneId = parseInteger(stone.getAttributes(), "id");
        forEach(
                stone,
                "variation",
                variation -> forEach(variation, "category", category -> {
                    final int variationId = parseInteger(variation.getAttributes(), "id");
                    final int categoryChance = parseInteger(category.getAttributes(), "probability");
                    forEach(
                            category,
                            "augment",
                            augment -> chances.add(new AugmentationChance(
                                    weaponType,
                                    stoneId,
                                    variationId,
                                    categoryChance,
                                    parseInteger(augment.getAttributes(), "id"),
                                    parseFloat(augment.getAttributes(), "chance"))));
                }));
    }

    /**
     * Generate a new random augmentation
     * @param stone
     * @param bodyPart
     * @param lifeStoneId
     * @param targetItem
     * @return
     */
    public Augmentation generateRandomAugmentation(
            LifeStone stone, BodyPart bodyPart, int lifeStoneId, Item targetItem) {
        switch (bodyPart) {
            case BodyPart.LR_FINGER:
            case BodyPart.LR_EAR:
            case BodyPart.NECK: {
                return generateRandomAccessoryAugmentation(stone.level(), bodyPart, lifeStoneId);
            }
            default: {
                return generateRandomWeaponAugmentation(stone.level(), stone.grade(), lifeStoneId, targetItem);
            }
        }
    }

    private Augmentation generateRandomWeaponAugmentation(
            int level, LifeStone.Grade lifeStoneGrade, int lifeStoneId, Item item) {
        int stat12 = 0;
        int stat34 = 0;
        if (PlayerConfig.RETAIL_LIKE_AUGMENTATION) {
            if (item.getTemplate().isMagicWeapon()) {
                final List<AugmentationChance> selectedChances12 = new ArrayList<>();
                final List<AugmentationChance> selectedChances34 = new ArrayList<>();
                for (AugmentationChance ac : augmentationChances) {
                    if (ac.getWeaponType().equals("mage") && (ac.getStoneId() == lifeStoneId)) {
                        if (ac.getVariationId() == 1) {
                            selectedChances12.add(ac);
                        } else {
                            selectedChances34.add(ac);
                        }
                    }
                }

                int r = ClockBridge.random().nextInt(10000);
                float s = 10000;
                for (AugmentationChance ac : selectedChances12) {
                    if (s > r) {
                        s -= (ac.getAugmentChance() * 100);
                        stat12 = ac.getAugmentId();
                    }
                }

                int[] gradeChance = null;
                switch (lifeStoneGrade) {
                    case NONE: {
                        gradeChance = PlayerConfig.RETAIL_LIKE_AUGMENTATION_NG_CHANCE;
                        break;
                    }
                    case MID: {
                        gradeChance = PlayerConfig.RETAIL_LIKE_AUGMENTATION_MID_CHANCE;
                        break;
                    }
                    case HIGH: {
                        gradeChance = PlayerConfig.RETAIL_LIKE_AUGMENTATION_HIGH_CHANCE;
                        break;
                    }
                    case TOP: {
                        gradeChance = PlayerConfig.RETAIL_LIKE_AUGMENTATION_TOP_CHANCE;
                        break;
                    }
                    default: {
                        gradeChance = PlayerConfig.RETAIL_LIKE_AUGMENTATION_NG_CHANCE;
                    }
                }

                int c = ClockBridge.random().nextInt(100);
                if (c < gradeChance[0]) {
                    c = 55;
                } else if (c < (gradeChance[0] + gradeChance[1])) {
                    c = 35;
                } else if (c < (gradeChance[0] + gradeChance[1] + gradeChance[2])) {
                    c = 7;
                } else {
                    c = 3;
                }

                final List<AugmentationChance> selectedChances34final = new ArrayList<>();
                for (AugmentationChance ac : selectedChances34) {
                    if (ac.getCategoryChance() == c) {
                        selectedChances34final.add(ac);
                    }
                }

                r = ClockBridge.random().nextInt(10000);
                s = 10000;
                for (AugmentationChance ac : selectedChances34final) {
                    if (s > r) {
                        s -= (ac.getAugmentChance() * 100);
                        stat34 = ac.getAugmentId();
                    }
                }
            } else {
                final List<AugmentationChance> selectedChances12 = new ArrayList<>();
                final List<AugmentationChance> selectedChances34 = new ArrayList<>();
                for (AugmentationChance ac : augmentationChances) {
                    if (ac.getWeaponType().equals("warrior") && (ac.getStoneId() == lifeStoneId)) {
                        if (ac.getVariationId() == 1) {
                            selectedChances12.add(ac);
                        } else {
                            selectedChances34.add(ac);
                        }
                    }
                }

                int r = ClockBridge.random().nextInt(10000);
                float s = 10000;
                for (AugmentationChance ac : selectedChances12) {
                    if (s > r) {
                        s -= (ac.getAugmentChance() * 100);
                        stat12 = ac.getAugmentId();
                    }
                }

                int[] gradeChance = null;
                switch (lifeStoneGrade) {
                    case NONE: {
                        gradeChance = PlayerConfig.RETAIL_LIKE_AUGMENTATION_NG_CHANCE;
                        break;
                    }
                    case MID: {
                        gradeChance = PlayerConfig.RETAIL_LIKE_AUGMENTATION_MID_CHANCE;
                        break;
                    }
                    case HIGH: {
                        gradeChance = PlayerConfig.RETAIL_LIKE_AUGMENTATION_HIGH_CHANCE;
                        break;
                    }
                    case TOP: {
                        gradeChance = PlayerConfig.RETAIL_LIKE_AUGMENTATION_TOP_CHANCE;
                        break;
                    }
                    default: {
                        gradeChance = PlayerConfig.RETAIL_LIKE_AUGMENTATION_NG_CHANCE;
                    }
                }

                int c = ClockBridge.random().nextInt(100);
                if (c < gradeChance[0]) {
                    c = 55;
                } else if (c < (gradeChance[0] + gradeChance[1])) {
                    c = 35;
                } else if (c < (gradeChance[0] + gradeChance[1] + gradeChance[2])) {
                    c = 7;
                } else {
                    c = 3;
                }

                final List<AugmentationChance> selectedChances34final = new ArrayList<>();
                for (AugmentationChance ac : selectedChances34) {
                    if (ac.getCategoryChance() == c) {
                        selectedChances34final.add(ac);
                    }
                }

                r = ClockBridge.random().nextInt(10000);
                s = 10000;
                for (AugmentationChance ac : selectedChances34final) {
                    if (s > r) {
                        s -= (ac.getAugmentChance() * 100);
                        stat34 = ac.getAugmentId();
                    }
                }
            }

            return new Augmentation(((stat34 << 16) + stat12));
        }

        boolean generateSkill = false;
        boolean generateGlow = false;

        // life stone level is used for stat Id and skill level, but here the max level is 9
        int lifeStoneLevel = Math.min(level, 9);

        switch (lifeStoneGrade) {
            case NONE: {
                if (ClockBridge.random().nextInt(1, 101) <= PlayerConfig.AUGMENTATION_NG_SKILL_CHANCE) {
                    generateSkill = true;
                }

                if (ClockBridge.random().nextInt(1, 101) <= PlayerConfig.AUGMENTATION_NG_GLOW_CHANCE) {
                    generateGlow = true;
                }
                break;
            }
            case MID: {
                if (ClockBridge.random().nextInt(1, 101) <= PlayerConfig.AUGMENTATION_MID_SKILL_CHANCE) {
                    generateSkill = true;
                }

                if (ClockBridge.random().nextInt(1, 101) <= PlayerConfig.AUGMENTATION_MID_GLOW_CHANCE) {
                    generateGlow = true;
                }
                break;
            }
            case HIGH: {
                if (ClockBridge.random().nextInt(1, 101) <= PlayerConfig.AUGMENTATION_HIGH_SKILL_CHANCE) {
                    generateSkill = true;
                }

                if (ClockBridge.random().nextInt(1, 101) <= PlayerConfig.AUGMENTATION_HIGH_GLOW_CHANCE) {
                    generateGlow = true;
                }
                break;
            }
            case TOP: {
                if (ClockBridge.random().nextInt(1, 101) <= PlayerConfig.AUGMENTATION_TOP_SKILL_CHANCE) {
                    generateSkill = true;
                }

                if (ClockBridge.random().nextInt(1, 101) <= PlayerConfig.AUGMENTATION_TOP_GLOW_CHANCE) {
                    generateGlow = true;
                }
                break;
            }
            case JEWELRY: {
                if (ClockBridge.random().nextInt(1, 101) <= PlayerConfig.AUGMENTATION_ACC_SKILL_CHANCE) {
                    generateSkill = true;
                }
            }
        }

        if (!generateSkill && (ClockBridge.random().nextInt(1, 101) <= PlayerConfig.AUGMENTATION_BASESTAT_CHANCE)) {
            stat34 = ClockBridge.random().nextInt(BASESTAT_STR, BASESTAT_MEN + 1);
        }

        // Second: decide which grade the augmentation result is going to have:
        // 0:yellow, 1:blue, 2:purple, 3:red
        // The chances used here are most likely custom,
        // what's known is: you can't have yellow with skill(or baseStatModifier)
        // noGrade stone can not have glow, mid only with skill, high has a chance(custom), top allways glow
        int resultColor = ClockBridge.random().nextInt(101);
        if ((stat34 == 0) && !generateSkill) {
            if (resultColor <= ((15 * lifeStoneGrade.ordinal()) + 40)) {
                resultColor = 1;
            } else {
                resultColor = 0;
            }
        } else {
            if ((resultColor <= ((10 * lifeStoneGrade.ordinal()) + 5)) || (stat34 != 0)) {
                resultColor = 3;
            } else if (resultColor <= ((10 * lifeStoneGrade.ordinal()) + 10)) {
                resultColor = 1;
            } else {
                resultColor = 2;
            }
        }

        // generate a skill if necessary
        if (generateSkill) {
            switch (resultColor) {
                case 1: // blue skill
                {
                    stat34 = blueSkills
                            .get(lifeStoneLevel)
                            .get(ClockBridge.random()
                                    .nextInt(blueSkills.get(lifeStoneLevel).size()));
                    break;
                }
                case 2: // purple skill
                {
                    stat34 = purpleSkills
                            .get(lifeStoneLevel)
                            .get(ClockBridge.random()
                                    .nextInt(purpleSkills.get(lifeStoneLevel).size()));
                    break;
                }
                case 3: // red skill
                {
                    stat34 = redSkills
                            .get(lifeStoneLevel)
                            .get(ClockBridge.random()
                                    .nextInt(redSkills.get(lifeStoneLevel).size()));
                    break;
                }
            }
        }

        // Third: Calculate the subblock offset for the chosen color,
        // and the level of the lifeStone
        // from large number of retail augmentations:
        // no skill part
        // Id for stat12:
        // A:1-910 B:911-1820 C:1821-2730 D:2731-3640 E:3641-4550 F:4551-5460 G:5461-6370 H:6371-7280
        // Id for stat34(this defines the color):
        // I:7281-8190(yellow) K:8191-9100(blue) L:10921-11830(yellow) M:11831-12740(blue)
        // you can combine I-K with A-D and L-M with E-H
        // using C-D or G-H Id you will get a glow effect
        // there seems no correlation in which grade use which Id except for the glowing restriction
        // skill part
        // Id for stat12:
        // same for no skill part
        // A same as E, B same as F, C same as G, D same as H
        // A - no glow, no grade LS
        // B - weak glow, mid grade LS?
        // C - glow, high grade LS?
        // D - strong glow, top grade LS?

        // Is neither a skill nor basestat used for stat34? Then generate a normal stat.
        int offset;
        if (stat34 == 0) {
            final int temp = ClockBridge.random().nextInt(2, 4);
            final int colorOffset = (resultColor * (10 * STAT_SUBBLOCKSIZE)) + (temp * STAT_BLOCKSIZE) + 1;
            offset = (lifeStoneLevel * STAT_SUBBLOCKSIZE) + colorOffset;
            stat34 = ClockBridge.random().nextInt(offset, offset + STAT_SUBBLOCKSIZE);
            if (generateGlow && (lifeStoneGrade.ordinal() >= 2)) {
                offset = (lifeStoneLevel * STAT_SUBBLOCKSIZE)
                        + ((temp - 2) * STAT_BLOCKSIZE)
                        + (lifeStoneGrade.ordinal() * (10 * STAT_SUBBLOCKSIZE))
                        + 1;
            } else {
                offset = (lifeStoneLevel * STAT_SUBBLOCKSIZE)
                        + ((temp - 2) * STAT_BLOCKSIZE)
                        + (ClockBridge.random().nextInt(2) * (10 * STAT_SUBBLOCKSIZE))
                        + 1;
            }
        } else {
            if (!generateGlow) {
                offset = (lifeStoneLevel * STAT_SUBBLOCKSIZE)
                        + (ClockBridge.random().nextInt(2) * STAT_BLOCKSIZE)
                        + 1;
            } else {
                offset = (lifeStoneLevel * STAT_SUBBLOCKSIZE)
                        + (ClockBridge.random().nextInt(2) * STAT_BLOCKSIZE)
                        + (((lifeStoneGrade.ordinal() + resultColor) / 2) * (10 * STAT_SUBBLOCKSIZE))
                        + 1;
            }
        }

        stat12 = ClockBridge.random().nextInt(offset, offset + STAT_SUBBLOCKSIZE);
        return new Augmentation(((stat34 << 16) + stat12));
    }

    private Augmentation generateRandomAccessoryAugmentation(int level, BodyPart bodyPart, int lifeStoneId) {
        int stat12 = 0;
        int stat34 = 0;
        if (PlayerConfig.RETAIL_LIKE_AUGMENTATION_ACCESSORY) {
            final List<AugmentationChance> selectedChances12 = new ArrayList<>();
            final List<AugmentationChance> selectedChances34 = new ArrayList<>();
            for (AugmentationChance ac : augmentationChancesAcc) {
                if (ac.getWeaponType().equals("warrior") && (ac.getStoneId() == lifeStoneId)) {
                    if (ac.getVariationId() == 1) {
                        selectedChances12.add(ac);
                    } else {
                        selectedChances34.add(ac);
                    }
                }
            }

            int r = ClockBridge.random().nextInt(10000);
            float s = 10000;
            for (AugmentationChance ac : selectedChances12) {
                if (s > r) {
                    s -= (ac.getAugmentChance() * 100);
                    stat12 = ac.getAugmentId();
                }
            }

            int c = ClockBridge.random().nextInt(100);
            if (c < 55) {
                c = 55;
            } else if (c < 90) {
                c = 35;
            } else if (c < 99) {
                c = 9;
            } else {
                c = 1;
            }

            final List<AugmentationChance> selectedChances34final = new ArrayList<>();
            for (AugmentationChance ac : selectedChances34) {
                if (ac.getCategoryChance() == c) {
                    selectedChances34final.add(ac);
                }
            }

            r = ClockBridge.random().nextInt(10000);
            s = 10000;
            for (AugmentationChance ac : selectedChances34final) {
                if (s > r) {
                    s -= (ac.getAugmentChance() * 100);
                    stat34 = ac.getAugmentId();
                }
            }

            return new Augmentation(((stat34 << 16) + stat12));
        }

        int lifeStoneLevel = Math.min(level, 9);
        int base = 0;
        int skillsLength = 0;

        switch (bodyPart) {
            case BodyPart.LR_FINGER: {
                base = ACC_RING_START + (ACC_RING_BLOCKSIZE * lifeStoneLevel);
                skillsLength = ACC_RING_SKILLS;
                break;
            }
            case BodyPart.LR_EAR: {
                base = ACC_EAR_START + (ACC_EAR_BLOCKSIZE * lifeStoneLevel);
                skillsLength = ACC_EAR_SKILLS;
                break;
            }
            case BodyPart.NECK: {
                base = ACC_NECK_START + (ACC_NECK_BLOCKSIZE * lifeStoneLevel);
                skillsLength = ACC_NECK_SKILLS;
                break;
            }
            default: {
                return null;
            }
        }

        final int resultColor = ClockBridge.random().nextInt(4);

        // first augmentation (stats only)
        stat12 = ClockBridge.random().nextInt(ACC_STAT_SUBBLOCKSIZE);
        Options op = null;
        if (ClockBridge.random().nextInt(1, 101) <= PlayerConfig.AUGMENTATION_ACC_SKILL_CHANCE) {
            // second augmentation (skill)
            stat34 = base + ClockBridge.random().nextInt(skillsLength);
            op = OptionData.getInstance().getOptions(stat34);
        }

        if ((op == null) || (!op.hasActiveSkill() && !op.hasPassiveSkill() && !op.hasActivationSkills())) {
            // second augmentation (stats)
            // calculating any different from stat12 value inside sub-block
            // starting from next and wrapping over using remainder
            stat34 = (stat12 + 1 + ClockBridge.random().nextInt(ACC_STAT_SUBBLOCKSIZE - 1)) % ACC_STAT_SUBBLOCKSIZE;

            // this is a stats - skipping skills
            stat34 = base + skillsLength + (ACC_STAT_SUBBLOCKSIZE * resultColor) + stat34;
        }

        // stat12 has stats only
        stat12 = base + skillsLength + (ACC_STAT_SUBBLOCKSIZE * resultColor) + stat12;
        return new Augmentation(((stat34 << 16) + stat12));
    }

    public static AugmentationData getInstance() {
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final AugmentationData INSTANCE = new AugmentationData();
    }
}
