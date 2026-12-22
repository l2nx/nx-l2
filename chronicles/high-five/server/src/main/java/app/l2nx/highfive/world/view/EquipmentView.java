/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.view;

/** A slot is a constant of {@code Inventory}. The other methods of a slot answer only for a worn one. */
public interface EquipmentView {
    boolean isWorn(int slot);

    int itemHandle(int slot);

    int itemId(int slot);

    /** Both options packed, {@code null} without an augmentation. */
    Integer augmentation(int slot);

    /** The glow of the weapon, 0 while it is not in the hands: on a mount, at the helm of an airship. */
    int enchantEffect();

    int talismanSlots();

    boolean cloakSlot();

    boolean weaponEquipped();
}
