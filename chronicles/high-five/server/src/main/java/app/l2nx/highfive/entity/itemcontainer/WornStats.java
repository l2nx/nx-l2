/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.itemcontainer;

import app.l2nx.highfive.data.holders.ArmorSet;
import app.l2nx.highfive.data.xml.ArmorSetData;
import app.l2nx.highfive.data.xml.EnchantItemHPBonusData;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.ArmorType;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.stats.EnchantBonus;
import app.l2nx.highfive.mechanics.stats.Modifier;
import app.l2nx.highfive.mechanics.stats.Modifier.Op;
import app.l2nx.highfive.mechanics.stats.ModifierTemplate;
import app.l2nx.highfive.mechanics.stats.Stat;
import java.util.ArrayList;
import java.util.List;

final class WornStats {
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

    private WornStats() {}

    static List<Modifier> of(Inventory inventory) {
        final Creature owner = inventory.getOwner();
        final List<Modifier> modifiers = new ArrayList<>();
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

        final Player player = owner.controller();
        if (owner.isPlayer()) {
            replaceBareDefence(modifiers, player, inventory);
            addArmorSet(modifiers, player);
        } else if (owner.isPet() && !inventory.isPaperdollSlotEmpty(Inventory.PAPERDOLL_NECK)) {
            modifiers.add(Modifier.always(Stat.MAGIC_DEFENCE, Op.BASE, -PET_NECKLESS_DEFENCE));
        }

        return modifiers;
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
        final int defence = player.isTransformed()
                ? player.getTransformation().getBaseDefBySlot(player, slot)
                : player.getTemplate().getBaseDefBySlot(slot);
        return Modifier.always(stat, Op.BASE, -defence);
    }

    private static void addArmorSet(List<Modifier> modifiers, Player player) {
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
    }
}
