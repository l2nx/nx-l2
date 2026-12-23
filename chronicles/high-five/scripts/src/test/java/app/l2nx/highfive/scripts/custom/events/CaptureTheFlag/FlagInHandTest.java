/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.events.CaptureTheFlag;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.PlayerTemplate;
import app.l2nx.highfive.entity.item.Armor;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.item.HeldItems;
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

@ExtendWith({WorldLoopExtension.class, PlayerInventoryHooksExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FlagInHandTest {
    private static final int FLAG = 20_000_201;
    private static final int SWORD = 20_000_202;
    private static final int DRESS = 20_000_203;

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

    private Item inHand() {
        return carrier.getInventory().getPaperdollItem(Inventory.PAPERDOLL_RHAND);
    }
}
