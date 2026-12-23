/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.itemcontainer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.ItemTransfers.Transfer;
import app.l2nx.highfive.item.ItemViews;
import app.l2nx.highfive.item.view.InventoryChanged.Change;
import app.l2nx.highfive.item.view.InventoryChanged.Kind;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.pet.view.PetBagChanged;
import app.l2nx.highfive.pet.view.PetBagShown;
import app.l2nx.highfive.replication.ChangedState;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PetInventoryEventsTest {
    private final HeldItems items = new HeldItems();
    private final EtcItem food = items.template(20_000_031, "is_stackable", true, "weight", 5);
    private final EtcItem ring = items.template(20_000_032);
    private final Player master = items.player(10, 10, 1_000);
    private final Pet pet = mock(Pet.class);
    private final PetInventory bag = new PetInventory(pet);
    private final List<ViewEvent> told = new ArrayList<>();
    // As the item is when the pass ends.
    private ItemView shown;

    @BeforeEach
    void setUp() {
        final UUID characterId = EntityIds.next();
        when(master.getItemHolding()).thenReturn(new ItemHolding(() -> characterId, bag::willDiffer));
        when(pet.getOwner()).thenReturn(master);
        when(pet.isSpawned()).thenReturn(true);
        when(pet.getInventoryLimit()).thenReturn(10);
        when(pet.getMaxLoad()).thenReturn(1_000);
        when(pet.changedState(any())).thenReturn(new ChangedState());
        doAnswer(call -> told.add(call.getArgument(0))).when(pet).tell(any(ViewEvent.class));
    }

    @AfterEach
    void tearDown() {
        items.close();
    }

    private void change(Runnable change) {
        WorldLoopExtension.runInPass(() -> {
            change.run();
            bag.tellClient();
        });
    }

    private void change(Item item, Runnable change) {
        change(() -> {
            change.run();
            shown = ItemViews.of(item);
        });
    }

    private Item carried(EtcItem template, long count) {
        final Item[] item = new Item[1];
        change(() -> item[0] = items.hold(bag, template, count));
        change(bag::show);
        told.clear();
        return item[0];
    }

    @Test
    void tellClient_shouldTellNothing_beforeTheClientIsShownThePet() {
        change(() -> items.hold(bag, ring, 1));

        assertThat(told).isEmpty();
    }

    @Test
    void show_shouldTellAllItemsOnce() {
        change(() -> shown = ItemViews.of(items.hold(bag, ring, 1)));

        change(bag::show);
        change(() -> {});

        assertThat(told).containsExactly(new PetBagShown(List.of(shown)));
    }

    @Test
    void tellClient_shouldTellTheNewCount_whenThePetEatsOfAStack() {
        final Item meals = carried(food, 5);

        change(meals, () -> {
            bag.destroyItem(ItemProcessType.NONE, meals, 1, master, pet);
            bag.destroyItem(ItemProcessType.NONE, meals, 1, master, pet);
        });

        assertThat(told).containsExactly(new PetBagChanged(List.of(new Change(Kind.MODIFIED, shown))));
        assertThat(shown.count()).isEqualTo(3);
    }

    @Test
    void tellClient_shouldTellWhatCameAndWhatWent() {
        final Item old = carried(ring, 1);
        final int[] handles = new int[2];

        change(() -> {
            final Item given = items.hold(master.getInventory(), ring, 1);
            handles[0] = given.getObjectId();
            handles[1] = old.getObjectId();
            assertThat(ItemTransfers.transfer(
                            ItemProcessType.TRANSFER,
                            List.of(
                                    Transfer.of(given, 1, master.getInventory(), bag),
                                    Transfer.of(old, 1, bag, master.getInventory())),
                            master,
                            pet))
                    .isNull();
        });

        assertThat(told).hasSize(1);
        assertThat(((PetBagChanged) told.getFirst()).changes())
                .extracting(Change::kind, change -> change.item().handle())
                .containsExactlyInAnyOrder(tuple(Kind.ADDED, handles[0]), tuple(Kind.REMOVED, handles[1]));
    }

    @Test
    void tellClient_shouldTellNothing_whenThePetHasLeft() {
        final Item item = carried(ring, 1);
        when(pet.isSpawned()).thenReturn(false);

        change(() -> bag.destroyItem(ItemProcessType.NONE, item, master, pet));

        assertThat(told).isEmpty();
    }

    @Test
    void show_shouldTellAnItemOnce_whenItCameJustBefore() {
        carried(ring, 1);

        change(() -> {
            items.hold(bag, ring, 1);
            bag.show();
        });

        assertThat(told).hasSize(1).first().isInstanceOf(PetBagShown.class);
    }

    @Test
    void hide_shouldTellNothing_untilTheNextClientIsShownThePet() {
        final Item item = carried(ring, 1);

        change(() -> {
            bag.hide();
            bag.destroyItem(ItemProcessType.NONE, item, master, pet);
        });
        assertThat(told).isEmpty();
        change(bag::show);

        assertThat(told).containsExactly(new PetBagShown(List.of()));
    }
}
