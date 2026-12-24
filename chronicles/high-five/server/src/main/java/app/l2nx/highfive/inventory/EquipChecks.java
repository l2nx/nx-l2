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
package app.l2nx.highfive.inventory;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.item.Armor;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.ArmorType;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.siege.CombatFlags;

/** Whether a player may put an item on or take it off by using it. */
public final class EquipChecks {
    private static final int FORMAL_WEAR = 6_408;
    private static final int COMBAT_FLAG = 9_819;

    private EquipChecks() {}

    /** Tells the player why not. */
    public static boolean admits(Player player, Item item) {
        if (player.isCastingNow() || player.isCastingSimultaneouslyNow()) {
            player.tell(MessageKey.YOU_CANNOT_CHANGE_WEAPONS_DURING_AN_ATTACK);
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }
        if (FortSiegeManager.getInstance().isCombat(item.getId())) {
            player.tell(ActionCancelled.INSTANCE);
            return false;
        }
        if (isBarred(player, item)) {
            player.tell(MessageKey.YOU_DO_NOT_MEET_THE_REQUIRED_CONDITION_TO_EQUIP_THAT_ITEM);
            return false;
        }
        return true;
    }

    /** What {@link #admits} asks without telling the player, for a change that has waited. */
    public static boolean isBarred(Player player, Item item) {
        if (CombatFlags.isHeldBy(player) || (CursedHolders.isHolder(player) && (item.getId() == FORMAL_WEAR))) {
            return true;
        }
        final ItemTemplate template = item.getTemplate();
        return switch (template.getBodyPart()) {
            case LR_HAND, L_HAND, R_HAND ->
                areHandsBusy(player) || (!item.isEquipped() && !player.isGM() && !fitsRace(player.getRace(), template));
            case CHEST, BACK, GLOVES, FEET, HEAD, FULL_ARMOR, LEGS -> !fitsRace(player.getRace(), template);
            case DECO -> !item.isEquipped() && (player.getInventory().getTalismanSlots() == 0);
            default -> false;
        };
    }

    /** Only a Kamael wields the three weapons of its race, and it wears neither heavy armour nor a robe. */
    public static boolean fitsRace(Race race, ItemTemplate item) {
        return switch (item) {
            case Weapon weapon -> mayWield(race, weapon.getItemType());
            case Armor armor ->
                (race != Race.KAMAEL)
                        || ((armor.getItemType() != ArmorType.HEAVY) && (armor.getItemType() != ArmorType.MAGIC));
            default -> true;
        };
    }

    private static boolean areHandsBusy(Player player) {
        final Weapon held = player.getActiveWeaponItem();
        return ((held != null) && (held.getId() == COMBAT_FLAG))
                || player.isMounted()
                || player.isDisarmed()
                || CursedHolders.isHolder(player);
    }

    /** Shields have no weapon type, and a Kamael cannot use one. */
    private static boolean mayWield(Race race, WeaponType type) {
        return switch (type) {
            case NONE -> race != Race.KAMAEL;
            case RAPIER, CROSSBOW, ANCIENTSWORD -> race == Race.KAMAEL;
            default -> true;
        };
    }
}
