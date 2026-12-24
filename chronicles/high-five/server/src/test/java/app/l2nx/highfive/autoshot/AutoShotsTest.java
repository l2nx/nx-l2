/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.autoshot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.autoshot.view.AutoShotsSwitched;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.ActionType;
import app.l2nx.highfive.handler.IItemHandler;
import app.l2nx.highfive.handler.ItemHandler;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;

// A real Player needs the static data and the database; a mock running the real methods has its constructor and field
// initializers skipped, so each test installs the collections it reads.
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AutoShotsTest {
    private final Player player = mock(Player.class);

    @Nested
    class Switched {
        /** The client keeps a shot in use until it is told. */
        @Test
        void turnOff_shouldTellTheClient_onlyOfAShotInUse() {
            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                AutoShots.turnOn(player, 1835);
                return List.of(AutoShots.turnOff(player, 1835), AutoShots.turnOff(player, 1835));
            });

            assertThat(actual).containsExactly(true, false);
            assertThat(told()).containsExactly(new AutoShotsSwitched(1835, false));
        }

        @Test
        void show_shouldTellTheClientOfEachShotInUse() {
            WorldLoopExtension.runInPass(() -> {
                AutoShots.turnOn(player, 1835);
                AutoShots.turnOn(player, 2509);
                AutoShots.show(player);
            });

            assertThat(told()).containsExactly(new AutoShotsSwitched(1835, true), new AutoShotsSwitched(2509, true));
        }

        private List<ViewEvent> told() {
            final ArgumentCaptor<ViewEvent> events = ArgumentCaptor.forClass(ViewEvent.class);
            verify(player, atLeast(0)).tell(events.capture());
            return events.getAllValues();
        }

        @Test
        void turnOn_shouldWorkAgain_afterTheLastHasBeenTurnedOff() {
            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                AutoShots.turnOn(player, 1835);
                AutoShots.turnOff(player, 1835);
                final boolean between = AutoShots.isOn(player, 1835);
                AutoShots.turnOn(player, 2509);
                return List.of(between, AutoShots.isOn(player, 1835), AutoShots.isOn(player, 2509));
            });

            assertThat(actual).containsExactly(false, false, true);
        }

        @Test
        void isOn_shouldAnswerFromTheLiveSet() {
            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                final boolean before = AutoShots.isOn(player, 1835);
                AutoShots.turnOn(player, 1835);
                return List.of(before, AutoShots.isOn(player, 1835));
            });

            assertThat(actual).containsExactly(false, true);
        }
    }

    @Nested
    class Charge {
        @Test
        void charge_shouldUseOnlyTheShotsOfTheGivenActions() {
            final PlayerInventory inventory = mock(PlayerInventory.class);
            when(player.getInventory()).thenReturn(inventory);
            final Item soulshot = shot(ActionType.SOULSHOT);
            final Item spiritshot = shot(ActionType.SPIRITSHOT);
            final Item summonSoulshot = shot(ActionType.SUMMON_SOULSHOT);
            when(inventory.getItemByItemId(1835)).thenReturn(soulshot);
            when(inventory.getItemByItemId(2509)).thenReturn(spiritshot);
            when(inventory.getItemByItemId(6645)).thenReturn(summonSoulshot);
            final RecordingShotHandler handler = new RecordingShotHandler();
            WorldLoopExtension.runInPass(() -> ItemHandler.getInstance().registerHandler(handler));

            try {
                WorldLoopExtension.runInPass(() -> {
                    AutoShots.turnOn(player, 1835);
                    AutoShots.turnOn(player, 2509);
                    AutoShots.turnOn(player, 6645);
                    AutoShots.charge(player, ActionType.SOULSHOT, null);
                });
            } finally {
                WorldLoopExtension.runInPass(() -> ItemHandler.getInstance().removeHandler(handler));
            }

            assertThat(handler.used).containsExactly(soulshot);
        }

        @Test
        void charge_shouldUseNoShot_whenTheKindOfItsActionIsNotCharged() {
            final PlayerInventory inventory = mock(PlayerInventory.class);
            when(player.getInventory()).thenReturn(inventory);
            // No default action stubbed, so a null kind would match it if null were compared as a kind.
            final Item withoutAction = shot(null);
            when(inventory.getItemByItemId(1835)).thenReturn(withoutAction);
            final RecordingShotHandler handler = new RecordingShotHandler();
            WorldLoopExtension.runInPass(() -> ItemHandler.getInstance().registerHandler(handler));

            try {
                WorldLoopExtension.runInPass(() -> {
                    AutoShots.turnOn(player, 1835);
                    AutoShots.charge(player, null, null);
                });
            } finally {
                WorldLoopExtension.runInPass(() -> ItemHandler.getInstance().removeHandler(handler));
            }

            assertThat(handler.used).isEmpty();
        }

        @Test
        void charge_shouldDropAShot_whenItIsNoLongerInTheInventory() {
            when(player.getInventory()).thenReturn(mock(PlayerInventory.class));

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                AutoShots.turnOn(player, 1835);
                AutoShots.charge(player, ActionType.SOULSHOT, ActionType.SPIRITSHOT);
                return AutoShots.isOn(player, 1835);
            });

            assertThat(actual).isFalse();
        }

        @Test
        void charge_shouldKeepAShotAndUseNone_whenItsStackIsPending() {
            final PlayerInventory inventory = mock(PlayerInventory.class);
            when(player.getInventory()).thenReturn(inventory);
            final Item soulshot = shot(ActionType.SOULSHOT);
            when(inventory.getItemByItemIdIncludingPending(1835)).thenReturn(soulshot);
            final RecordingShotHandler handler = new RecordingShotHandler();
            WorldLoopExtension.runInPass(() -> ItemHandler.getInstance().registerHandler(handler));

            final boolean actual;
            try {
                actual = WorldLoopExtension.callInPass(() -> {
                    AutoShots.turnOn(player, 1835);
                    AutoShots.charge(player, ActionType.SOULSHOT, null);
                    return AutoShots.isOn(player, 1835);
                });
            } finally {
                WorldLoopExtension.runInPass(() -> ItemHandler.getInstance().removeHandler(handler));
            }

            assertThat(actual).isTrue();
            assertThat(handler.used).isEmpty();
        }

        private static Item shot(ActionType action) {
            final EtcItem template = mock(EtcItem.class);
            when(template.getDefaultAction()).thenReturn(action);
            when(template.getHandlerName()).thenReturn(RecordingShotHandler.class.getSimpleName());
            final Item item = mock(Item.class);
            when(item.getTemplate()).thenReturn(template);
            when(item.getEtcItem()).thenReturn(template);
            return item;
        }
    }

    @Nested
    class GiveUp {
        @Test
        void giveUp_shouldOfferEveryShotInAddingOrder() {
            final List<Integer> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                AutoShots.turnOn(player, 2509);
                AutoShots.turnOn(player, 1835);
                AutoShots.giveUp(player, itemId -> {
                    actual.add(itemId);
                    return false;
                });
            });

            assertThat(actual).containsExactly(2509, 1835);
        }

        @Test
        void giveUp_shouldKeepTheShots_whenTheFilterRejectsThem() {
            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                AutoShots.turnOn(player, 2509);
                AutoShots.turnOn(player, 1835);
                AutoShots.giveUp(player, itemId -> false);
                return List.of(AutoShots.isOn(player, 2509), AutoShots.isOn(player, 1835));
            });

            assertThat(actual).containsExactly(true, true);
        }
    }

    private static final class RecordingShotHandler implements IItemHandler {
        private final List<Item> used = new ArrayList<>();

        @Override
        public boolean onItemUse(Playable playable, Item item, boolean forceUse) {
            used.add(item);
            return true;
        }
    }
}
