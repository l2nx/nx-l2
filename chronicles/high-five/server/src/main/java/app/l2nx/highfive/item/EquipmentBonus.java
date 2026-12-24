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
package app.l2nx.highfive.item;

import app.l2nx.highfive.data.holders.ArmorSet;
import app.l2nx.highfive.data.xml.ArmorSetData;
import app.l2nx.highfive.data.xml.EnchantItemHPBonusData;
import app.l2nx.highfive.data.xml.OptionData;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.ArmorType;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.mechanics.options.OptionSkillHolder;
import app.l2nx.highfive.mechanics.options.Options;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.mechanics.stats.EnchantBonus;
import app.l2nx.highfive.mechanics.stats.Modifier;
import app.l2nx.highfive.mechanics.stats.Modifier.Op;
import app.l2nx.highfive.mechanics.stats.ModifierTemplate;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.shape.Shapes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

/**
 * What the worn items give their owner, reckoned anew from all of them after every change: a part taken off or enchanted
 * needs no undoing. A pet gets the modifiers alone.
 *
 * @param skills one skill may be there twice
 * @param triggers of augmentations: cast by a hit of the owner
 */
@Slf4j
record EquipmentBonus(List<Modifier> modifiers, List<Skill> skills, List<OptionSkillHolder> triggers) {
    private static final int[] ARMOR_SLOTS = {
        Inventory.PAPERDOLL_CHEST,
        Inventory.PAPERDOLL_HEAD,
        Inventory.PAPERDOLL_FEET,
        Inventory.PAPERDOLL_GLOVES,
        Inventory.PAPERDOLL_UNDER,
        Inventory.PAPERDOLL_CLOAK
    };
    private static final int[] ACCESSORY_SLOTS = {
        Inventory.PAPERDOLL_LFINGER,
        Inventory.PAPERDOLL_RFINGER,
        Inventory.PAPERDOLL_LEAR,
        Inventory.PAPERDOLL_REAR,
        Inventory.PAPERDOLL_NECK
    };
    private static final int PET_NECKLESS_DEFENCE = 13;

    /** The level from which on an item gives its second skill. */
    private static final int ENCHANTED = 4;

    static EquipmentBonus of(Inventory inventory) {
        final Creature owner = inventory.getOwner();
        final EquipmentBonus bonus = new EquipmentBonus(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        final List<Modifier> modifiers = bonus.modifiers;
        final Item rightHand = inventory.getPaperdollItem(Inventory.PAPERDOLL_RHAND);
        for (Item item : inventory.getPaperdollItems()) {
            if (item != rightHand) {
                addItem(modifiers, owner, item);
            }
        }
        // Right hand last so that its SET wins: two shields set an attack range too.
        if (rightHand != null) {
            addItem(modifiers, owner, rightHand);
        }

        if (owner instanceof Player player) {
            for (Item item : inventory.getPaperdollItems()) {
                bonus.addWhatOnlyPlayersGet(player, item);
            }
            replaceBareDefence(modifiers, player, inventory);
            bonus.addArmorSet(player);
        } else if (owner.isPet() && !inventory.isPaperdollSlotEmpty(Inventory.PAPERDOLL_NECK)) {
            modifiers.add(Modifier.always(Stat.MAGIC_DEFENCE, Op.BASE, -PET_NECKLESS_DEFENCE));
        }

        return bonus;
    }

    private void addWhatOnlyPlayersGet(Player player, Item item) {
        skills.addAll(skillsOf(item));
        final Skill ofTheEnchant =
                item.getEnchantLevel() >= ENCHANTED ? item.getTemplate().getEnchant4Skill() : null;
        if (ofTheEnchant != null) {
            skills.add(ofTheEnchant);
        }
        if (item.getElementals() != null) {
            for (Elementals attribute : item.getElementals()) {
                modifiers.add(attribute.modifier(item.isArmor()));
            }
        }
        if (item.isAugmented()) {
            item.getAugmentation().getOptions().forEach(option -> addOption(player, option));
        }
        for (int id : item.getEnchantOptions()) {
            final Options option = OptionData.getInstance().getOptions(id);
            if (option != null) {
                addOption(player, option);
            } else if (id != 0) {
                log.warn("Option {} of an enchant of {} does not exist", id, item);
            }
        }
    }

    private void addOption(Player player, Options option) {
        modifiers.addAll(option.modifiers(player));
        if (option.hasActiveSkill()) {
            skills.add(option.getActiveSkill());
        }
        if (option.hasPassiveSkill()) {
            skills.add(option.getPassiveSkill());
        }
        triggers.addAll(option.getActivationSkills());
    }

    /** By its template, whatever its enchant and its options add. */
    static List<Skill> skillsOf(Item item) {
        final SkillHolder[] holders = item.getTemplate().getSkills();
        return holders == null ? List.of() : existing(Arrays.asList(holders));
    }

    // A mistake in the datapack may not keep a character out of the game.
    private static List<Skill> existing(List<SkillHolder> holders) {
        final List<Skill> skills = new ArrayList<>(holders.size());
        for (SkillHolder holder : holders) {
            final Skill skill = holder.getSkill();
            if (skill == null) {
                log.warn("A worn item gives a skill that does not exist: {}", holder);
            } else {
                skills.add(skill);
            }
        }
        return skills;
    }

    private static void addItem(List<Modifier> modifiers, Creature owner, Item item) {
        modifiers.addAll(ModifierTemplate.bind(item.getTemplate().getModifiers(), owner, owner, owner, (Skill) null));
        addEnchant(modifiers, item);
    }

    private static void addEnchant(List<Modifier> modifiers, Item item) {
        final int enchant = item.getOlyEnchantLevel();
        if (enchant <= 0) {
            return;
        }

        final ItemTemplate template = item.getTemplate();
        if ((template instanceof Weapon weapon) && template.givesEnchantStats()) {
            final boolean twoHanded = weapon.getBodyPart() == BodyPart.LR_HAND;
            modifiers.add(Modifier.always(
                    Stat.POWER_ATTACK,
                    Op.BASE,
                    EnchantBonus.physicalAttack(
                            template.getCrystalTypePlus(), (WeaponType) item.getItemType(), twoHanded, enchant)));
            modifiers.add(Modifier.always(
                    Stat.MAGIC_ATTACK, Op.BASE, EnchantBonus.magicAttack(template.getCrystalTypePlus(), enchant)));
        } else if (template.isArmor() && template.givesEnchantStats() && (template.getItemType() != ArmorType.SHIELD)) {
            final boolean accessory = (template.getType1() == ItemTemplate.TYPE1_WEAPON_RING_EARRING_NECKLACE)
                    && (template.getType2() == ItemTemplate.TYPE2_ACCESSORY);
            modifiers.add(Modifier.always(
                    accessory ? Stat.MAGIC_DEFENCE : Stat.POWER_DEFENCE, Op.BASE, EnchantBonus.defence(enchant)));
        }
        if (template.givesEnchantHp()) {
            modifiers.add(Modifier.always(
                    Stat.MAX_HP, Op.ADD, EnchantItemHPBonusData.getInstance().getHPBonus(item)));
        }
    }

    /** The template counts a defence for every bare slot; a worn item takes its place. */
    private static void replaceBareDefence(List<Modifier> modifiers, Player player, Inventory inventory) {
        for (int slot : ARMOR_SLOTS) {
            if (!inventory.isPaperdollSlotEmpty(slot)) {
                modifiers.add(bareDefence(Stat.POWER_DEFENCE, player, slot));
            }
        }
        final Item chest = inventory.getPaperdollItem(Inventory.PAPERDOLL_CHEST);
        if (!inventory.isPaperdollSlotEmpty(Inventory.PAPERDOLL_LEGS)
                || ((chest != null) && (chest.getTemplate().getBodyPart() == BodyPart.FULL_ARMOR))) {
            modifiers.add(bareDefence(Stat.POWER_DEFENCE, player, Inventory.PAPERDOLL_LEGS));
        }
        for (int slot : ACCESSORY_SLOTS) {
            if (!inventory.isPaperdollSlotEmpty(slot)) {
                modifiers.add(bareDefence(Stat.MAGIC_DEFENCE, player, slot));
            }
        }
    }

    private static Modifier bareDefence(Stat stat, Player player, int slot) {
        final int defence = Shapes.isTransformed(player)
                ? Shapes.of(player).getBaseDefBySlot(player, slot)
                : player.getTemplate().getBaseDefBySlot(slot);
        return Modifier.always(stat, Op.BASE, -defence);
    }

    private void addArmorSet(Player player) {
        final Item chest = player.getChestArmorInstance();
        final ArmorSet set = chest == null ? null : ArmorSetData.getInstance().getSet(chest.getId());
        if ((set == null) || !set.containAll(player)) {
            return;
        }

        modifiers.add(Modifier.always(Stat.STAT_STR, Op.BASE, set.getSTR()));
        modifiers.add(Modifier.always(Stat.STAT_DEX, Op.BASE, set.getDEX()));
        modifiers.add(Modifier.always(Stat.STAT_CON, Op.BASE, set.getCON()));
        modifiers.add(Modifier.always(Stat.STAT_INT, Op.BASE, set.getINT()));
        modifiers.add(Modifier.always(Stat.STAT_WIT, Op.BASE, set.getWIT()));
        modifiers.add(Modifier.always(Stat.STAT_MEN, Op.BASE, set.getMEN()));

        skills.addAll(existing(set.getSkills()));
        if (set.containShield(player)) {
            skills.addAll(existing(set.getShieldSkillId()));
        }
        if (set.isEnchanted6(player)) {
            skills.addAll(existing(set.getEnchant6skillId()));
        }
    }
}
