/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.item.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.KeptPetItems;
import app.l2nx.highfive.item.PlayerFreight;
import app.l2nx.highfive.item.PlayerWarehouse;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.item.model.ItemRow;
import app.l2nx.highfive.taskmanagers.ItemLifeTimeTaskManager;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.MockedStatic;

/** An item with a limited time that was stored: its template gives it a week, its row the rest of that. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
class ItemEndOfLifeTest {
    private static final int MINUTES_OF_A_WEEK = 7 * 24 * 60;
    private static final Duration LEFT = Duration.ofMinutes(10);

    private final HeldItems held = new HeldItems();
    private final EtcItem template = held.template(20_000_040, "time", MINUTES_OF_A_WEEK);
    private final Player player = held.player(80, 20, 1_000);
    private final PlayerWarehouse warehouse = new PlayerWarehouse(player);
    private final PlayerFreight freight = new PlayerFreight(player);
    private final Clan clan = mock(Clan.class);
    private final int clanId = held.registry().handleOf(EntityIds.next());
    private MockedStatic<World> world;
    private MockedStatic<ClanTable> clanTable;

    private enum Place {
        BAG(ItemLocation.INVENTORY),
        WAREHOUSE(ItemLocation.WAREHOUSE),
        FREIGHT(ItemLocation.FREIGHT),
        WAREHOUSE_OF_THE_CLAN(ItemLocation.CLANWH),
        BAG_OF_A_PET_THAT_IS_NOT_CALLED(ItemLocation.PET),
        GROUND(ItemLocation.VOID);

        private final ItemLocation location;

        Place(ItemLocation location) {
            this.location = location;
        }
    }

    @BeforeEach
    void bindBridges() {
        world = mockStatic(World.class, CALLS_REAL_METHODS);
        world.when(() -> World.getPet(anyInt())).thenReturn(null);
        entered(true);
        when(player.getWarehouse()).thenReturn(warehouse);
        when(player.getFreight()).thenReturn(freight);
        when(clan.getId()).thenReturn(clanId);
        held.warehouse(clan);
        final ClanTable clans = mock(ClanTable.class);
        when(clans.getClan(clanId)).thenReturn(clan);
        clanTable = mockStatic(ClanTable.class);
        clanTable.when(ClanTable::getInstance).thenReturn(clans);
    }

    @AfterEach
    void releaseBridges() {
        held.close();
        clanTable.close();
        world.close();
    }

    private void entered(boolean inTheGame) {
        world.when(() -> World.getPlayer(anyInt()))
                .thenAnswer(
                        call -> inTheGame && (call.<Integer>getArgument(0) == player.getObjectId()) ? player : null);
    }

    private int ownerOfWhatLiesIn(Place place) {
        return switch (place) {
            case WAREHOUSE_OF_THE_CLAN -> clanId;
            case GROUND -> 0;
            default -> player.getObjectId();
        };
    }

    private Item loaded(Place place, Duration left) {
        return WorldLoopExtension.callInPass(() -> {
            final Item item = Item.restore(
                    held.registry().handleOf(EntityIds.next()),
                    ItemRow.builder()
                            .itemTemplateId(template.getId())
                            .ownerId(ownerOfWhatLiesIn(place))
                            .count(1)
                            .location(place.location)
                            .mana(-1)
                            .expiresAt(Instant.ofEpochMilli(ClockBridge.wallMillis())
                                    .plus(left))
                            .build(),
                    1);
            LiveItems.add(item);
            switch (place) {
                case BAG -> player.getInventory().addItem(ItemProcessType.NONE, item, null, null);
                case WAREHOUSE -> warehouse.addItem(ItemProcessType.NONE, item, null, null);
                case FREIGHT -> freight.addItem(ItemProcessType.NONE, item, null, null);
                case WAREHOUSE_OF_THE_CLAN -> clan.getWarehouse().addItem(ItemProcessType.NONE, item, null, null);
                case BAG_OF_A_PET_THAT_IS_NOT_CALLED -> KeptPetItems.keep(player, List.of(item));
                case GROUND -> {
                    World.init();
                    GroundItem.lay(item, null, 0, 0, 0);
                }
            }
            return item;
        });
    }

    private void passes(Duration time) {
        WorldLoopExtension.passAfter(time);
        WorldLoopExtension.runInPass(() -> ItemLifeTimeTaskManager.getInstance().run());
    }

    private static boolean isThere(Item item) {
        return WorldLoopExtension.callInPass(() -> LiveItems.find(item.getObjectId()) == item);
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Place.class)
    void item_shouldGo_whenTheTimeInItsRowIsOver(Place place) {
        final Item item = loaded(place, LEFT);

        passes(LEFT.minusSeconds(1));
        assertThat(isThere(item)).as("before its end").isTrue();
        passes(Duration.ofSeconds(2));

        assertThat(isThere(item)).isFalse();
        passes(Duration.ofSeconds(1));
        verify(player, times(ownerOfWhatLiesIn(place) == player.getObjectId() ? 1 : 0))
                .tell(MessageKey.THE_LIMITED_TIME_ITEM_HAS_DISAPPEARED_BECAUSE_THE_REMAINING_TIME_RAN_OUT);
    }

    /** While the server was down, or its owner away. The character is loaded before it enters. */
    @ParameterizedTest(name = "{0}")
    @EnumSource(
            value = Place.class,
            mode = EnumSource.Mode.EXCLUDE,
            names = {"WAREHOUSE_OF_THE_CLAN", "GROUND"})
    void item_shouldGo_whenItsOwnerEnters_andItsTimeWasOverBefore(Place place) {
        entered(false);
        final Item item = loaded(place, LEFT.negated());

        passes(Duration.ofSeconds(1));
        assertThat(isThere(item)).as("nobody can take it yet").isTrue();
        entered(true);
        passes(Duration.ofSeconds(1));

        assertThat(isThere(item)).isFalse();
    }

    @Test
    void item_shouldHaveNoEndPlanned_onceItIsOutOfTheMemory() {
        final Item item = loaded(Place.BAG, LEFT);
        WorldLoopExtension.runInPass(() -> player.getInventory().discard());

        passes(LEFT.plusSeconds(1));

        verify(player, never())
                .tell(MessageKey.THE_LIMITED_TIME_ITEM_HAS_DISAPPEARED_BECAUSE_THE_REMAINING_TIME_RAN_OUT);
        assertThat(isThere(item)).isFalse();
    }
}
