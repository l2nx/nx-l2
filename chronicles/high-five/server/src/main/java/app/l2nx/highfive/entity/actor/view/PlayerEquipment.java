/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.view;

import static app.l2nx.highfive.repository.LegacyValues.nullIfZero;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.world.view.EquipmentView;

public record PlayerEquipment(Player player) implements EquipmentView {
    @Override
    public boolean isWorn(int slot) {
        return itemHandle(slot) != 0;
    }

    @Override
    public int itemHandle(int slot) {
        return player.getInventory().getPaperdollObjectId(slot);
    }

    @Override
    public int itemId(int slot) {
        return player.getInventory().getPaperdollItemDisplayId(slot);
    }

    @Override
    public Integer augmentation(int slot) {
        return nullIfZero(player.getInventory().getPaperdollAugmentationId(slot));
    }

    @Override
    public int enchantEffect() {
        return (player.isMounted() || isAtHelm()) ? 0 : player.getEnchantEffect();
    }

    @Override
    public int talismanSlots() {
        return player.getInventory().getTalismanSlots();
    }

    @Override
    public boolean cloakSlot() {
        return player.getInventory().canEquipCloak();
    }

    @Override
    public boolean weaponEquipped() {
        return player.getActiveWeaponInstance() != null;
    }

    private boolean isAtHelm() {
        return player.isInAirShip()
                && player.getAirShip().isCaptain(player)
                && (player.getAirShip().getHelmItemId() != 0);
    }
}
