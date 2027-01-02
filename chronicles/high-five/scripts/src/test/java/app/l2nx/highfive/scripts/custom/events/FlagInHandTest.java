/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.PlayerTemplate;
import app.l2nx.highfive.entity.item.Armor;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.PlayerInventoryHooksExtension;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith({WorldLoopExtension.class, PlayerInventoryHooksExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FlagInHandTest {
    private static final int FLAG = 20_000_201;
    private static final int SWORD = 20_000_202;
    private static final int DRESS = 20_000_203;
    private static final int SHIELD = 20_000_204;

    private final HeldItems held = new HeldItems();
    private final Weapon sword = held.weapon(SWORD, "bodypart", "rhand");
    private final Player carrier = held.player(10, 10, 1000);

    FlagInHandTest() {
        held.weapon(FLAG, "bodypart", "rhand");
    }

    @AfterEach
    void close() {
        held.close();
    }

    @Test
    void giveBack_shouldDestroyTheFlag_whichWasNeverInTheBag() {
        WorldLoopExtension.runInPass(() -> {
            assertThat(FlagInHand.take(carrier, FLAG)).isTrue();
            assertThat(inHand().getId()).isEqualTo(FLAG);
            assertThat(carrier.getInventory().getItemByItemId(FLAG)).isNull();

            FlagInHand.giveBack(carrier);

            assertThat(inHand()).isNull();
            assertThat(LiveItems.of(FLAG)).isEmpty();
        });
    }

    @Test
    void giveBack_shouldDestroyTheFlag_whenItIsInTheHandNoLonger() {
        WorldLoopExtension.runInPass(() -> {
            FlagInHand.take(carrier, FLAG);
            carrier.getInventory().unEquipItemInSlot(Inventory.PAPERDOLL_RHAND);

            FlagInHand.giveBack(carrier);

            assertThat(LiveItems.of(FLAG)).isEmpty();
        });
    }

    @Test
    void take_shouldLeaveNoFlag_whenThePlayerWearsWhatGoesWithNoWeapon() {
        final Armor dress = held.known(
                new Armor(new StatSet(Map.of("item_id", DRESS, "name", "Formal Wear", "bodypart", "alldress"))));
        when(carrier.getTemplate()).thenReturn(mock(PlayerTemplate.class));
        WorldLoopExtension.runInPass(() -> {
            carrier.getInventory().equipItem(held.hold(carrier.getInventory(), dress, 1));

            assertThat(FlagInHand.take(carrier, FLAG)).isFalse();

            assertThat(inHand()).isNull();
            assertThat(LiveItems.of(FLAG)).isEmpty();
        });
    }

    @Test
    void giveBack_shouldLeaveAWeaponAlone_whenTheCarrierHasNoFlagAnyMore() {
        WorldLoopExtension.runInPass(() -> {
            final Item own = held.hold(carrier.getInventory(), sword, 1);
            carrier.getInventory().equipItem(own);

            FlagInHand.giveBack(carrier);

            assertThat(inHand()).isSameAs(own);
            assertThat(LiveItems.of(SWORD)).containsExactly(own);
        });
    }

    @ParameterizedTest(name = "a sword: {0}, a shield: {1}")
    @CsvSource({"true, true", "true, false", "false, true", "false, false"})
    void giveBack_shouldPutWhatWasInTheHandsBack(boolean armed, boolean shielded) {
        WorldLoopExtension.runInPass(() -> {
            final Item own = armed ? wear(sword) : null;
            final Item shield = shielded ? wear(shield()) : null;
            FlagInHand.take(carrier, FLAG);
            assertThat(inHand().getId()).isEqualTo(FLAG);

            FlagInHand.giveBack(carrier);

            assertThat(inHand()).isSameAs(own);
            assertThat(carrier.getInventory().getPaperdollItem(Inventory.PAPERDOLL_LHAND))
                    .isSameAs(shield);
        });
    }

    @Test
    void giveBack_shouldLeaveTheHandEmpty_whenTheWeaponIsGone() {
        WorldLoopExtension.runInPass(() -> {
            wear(sword);
            FlagInHand.take(carrier, FLAG);
            assertThat(ItemTransfers.take(ItemProcessType.DESTROY, carrier, SWORD, 1, null))
                    .isTrue();

            FlagInHand.giveBack(carrier);

            assertThat(inHand()).isNull();
        });
    }

    @Test
    void bag_shouldBeLocked_whileTheFlagIsInTheHand() {
        WorldLoopExtension.runInPass(() -> {
            assertThat(FlagInHand.isIn(carrier)).isFalse();

            FlagInHand.take(carrier, FLAG);
            assertThat(carrier.getInventory().hasInventoryBlock()).isTrue();
            assertThat(FlagInHand.isIn(carrier)).isTrue();

            FlagInHand.giveBack(carrier);
            assertThat(carrier.getInventory().hasInventoryBlock()).isFalse();
            assertThat(FlagInHand.isIn(carrier)).isFalse();
        });
    }

    private Armor shield() {
        return held.known(new Armor(new StatSet(Map.of("item_id", SHIELD, "name", "Shield", "bodypart", "lhand"))));
    }

    private Item wear(ItemTemplate template) {
        final Item item = held.hold(carrier.getInventory(), template, 1);
        carrier.getInventory().equipItem(item);
        return item;
    }

    private Item inHand() {
        return carrier.getInventory().getPaperdollItem(Inventory.PAPERDOLL_RHAND);
    }
}
