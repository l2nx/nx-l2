/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Named.named;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.EnchantItemGroupsData;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.IllegalActionPunishmentType;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.handler.IItemHandler;
import app.l2nx.highfive.handler.ItemHandler;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.item.PlayerInventoryHooksExtension;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import app.l2nx.highfive.util.StatSet;
import it.unimi.dsi.fastutil.ints.IntList;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith({WorldLoopExtension.class, PlayerInventoryHooksExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class UseItemHandlerTest {
    private static final int POTION_ID = 20_000_052;
    private static final int LURE_ID = 20_000_077;
    private static final int SWORD_ID = 20_000_078;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final EtcItem potions = new EtcItem(new StatSet(Map.of(
            "item_id",
            POTION_ID,
            "name",
            "Potion",
            "is_stackable",
            true,
            "handler",
            RecordingHandler.class.getSimpleName())));
    private final Player player = mock(Player.class);
    private final PlayerInventory inventory = new PlayerInventory(player);
    private final GameClient client = mock(GameClient.class);
    private final RecordingHandler handler = new RecordingHandler();
    private final FloodProtectors limits = mock(FloodProtectors.class);
    private final MockedStatic<Exchanges> exchanges = mockStatic(Exchanges.class);
    private final MockedStatic<PrivateStores> stores = mockStatic(PrivateStores.class);
    private final MockedStatic<Angling> fishing = mockStatic(Angling.class);

    @BeforeEach
    void setUp() {
        new IdManager(registry);
        new ItemManager(mock(ItemRepository.class), registry, mock(WorldMail.class), mock(BackgroundQueries.class));
        when(player.getInventory()).thenReturn(inventory);
        when(player.isGM()).thenReturn(true);
        when(limits.admits(PacketLimit.USE_ITEM)).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(player.getClient()).thenReturn(client);
        WorldLoopExtension.runInPass(() -> ItemHandler.getInstance().registerHandler(handler));
    }

    @AfterEach
    void tearDown() {
        fishing.close();
        stores.close();
        exchanges.close();
        WorldLoopExtension.runInPass(() -> ItemHandler.getInstance().removeHandler(handler));
    }

    @Nested
    class Use {
        @ParameterizedTest(name = "pending={0}")
        @ValueSource(booleans = {false, true})
        void use_shouldReachTheItemHandler_onlyWhenTheItemIsFree(boolean pending) {
            final Item[] stack = new Item[1];
            WorldLoopExtension.runInPass(() -> {
                stack[0] = new Item(registry.allocateTransient(), potions);
                stack[0].setCount(5);
                inventory.addItem(ItemProcessType.NONE, stack[0], null, null);
                final IntList handle = IntList.of(stack[0].getObjectId());
                if (pending) {
                    WorldPartition.pendingItems().reserve(handle);
                }
                try {
                    use(stack[0]);
                } finally {
                    if (pending) {
                        WorldPartition.pendingItems().release(handle);
                    }
                }
            });

            assertThat(handler.used).isEqualTo(pending ? List.of() : List.of(stack[0]));
        }
    }

    static Stream<Arguments> refusals() {
        return Stream.of(
                refusal(
                        "the clicks come too fast",
                        test -> when(test.limits.admits(PacketLimit.USE_ITEM)).thenReturn(false)),
                refusal(
                        "the player is in jail",
                        test -> when(test.player.isInsideZone(ZoneId.JAIL)).thenReturn(true)),
                refusal(
                        "an exchange is open",
                        test -> test.exchanges
                                .when(() -> Exchanges.isOpen(test.player))
                                .thenReturn(true)),
                refusal(
                        "a store is open",
                        test -> test.stores
                                .when(() -> PrivateStores.isOpen(test.player))
                                .thenReturn(true)),
                refusal(
                        "the player fishes",
                        test -> test.fishing
                                .when(() -> Angling.isFishing(test.player))
                                .thenReturn(true)),
                refusal(
                        "the player is stunned",
                        test -> when(test.player.isStunned()).thenReturn(true)),
                refusal(
                        "the player is paralyzed",
                        test -> when(test.player.isParalyzed()).thenReturn(true)),
                refusal(
                        "the player sleeps",
                        test -> when(test.player.isSleeping()).thenReturn(true)),
                refusal(
                        "the player has no control",
                        test -> when(test.player.isControlBlocked()).thenReturn(true)),
                refusal(
                        "the player is dead",
                        test -> when(test.player.isAlikeDead()).thenReturn(true)));
    }

    private static Arguments refusal(String name, Consumer<UseItemHandlerTest> given) {
        return arguments(named(name, given));
    }

    @Nested
    class Refuse {
        @ParameterizedTest(name = "{0}")
        @MethodSource("app.l2nx.highfive.inventory.command.UseItemHandlerTest#refusals")
        void use_shouldNotReachTheItemHandler(Consumer<UseItemHandlerTest> given) {
            given.accept(UseItemHandlerTest.this);

            useOneOf(potions);

            assertThat(handler.used).isEmpty();
        }

        @Test
        void use_shouldNotReachTheItemHandler_whenTheItemIsOfAQuest() {
            useOneOf(potion("is_questitem", true));

            assertThat(handler.used).isEmpty();
            verify(player).tell(MessageKey.YOU_CANNOT_USE_QUEST_ITEMS);
        }

        @Test
        void use_shouldNotReachTheItemHandler_whenAnotherHasTheItem() {
            WorldLoopExtension.runInPass(() -> use(new Item(registry.allocateTransient(), potions)));

            assertThat(handler.used).isEmpty();
        }
    }

    @Nested
    class Reuse {
        private static final int AN_HOUR_AND_MORE = 3_723_000;

        @Test
        void use_shouldTellHowLongToWait_andWorkAgainAfterwards() {
            final Item potion = useOneOf(potion("reuse_delay", AN_HOUR_AND_MORE));

            WorldLoopExtension.runInPass(() -> use(potion));

            assertThat(handler.used).hasSize(1);
            verify(player)
                    .tell(MessageShown.builder(
                                    MessageKey
                                            .THERE_ARE_S2_HOUR_S_S3_MINUTE_S_AND_S4_SECOND_S_REMAINING_IN_S1_S_RE_USE_TIME)
                            .item(POTION_ID)
                            .number(1)
                            .number(2)
                            .number(3)
                            .build());

            WorldLoopExtension.passAfter(Duration.ofMillis(AN_HOUR_AND_MORE));
            WorldLoopExtension.runInPass(() -> use(potion));

            assertThat(handler.used).hasSize(2);
        }

        /** A potion that was not drunk costs no time. */
        @Test
        void use_shouldNotMakeThePlayerWait_whenTheHandlerRefuses() {
            handler.refuses = true;
            final Item potion = useOneOf(potion("reuse_delay", AN_HOUR_AND_MORE));
            handler.refuses = false;

            WorldLoopExtension.runInPass(() -> use(potion));

            assertThat(handler.used).hasSize(2);
        }
    }

    @Nested
    class DestroyOverEnchanted {
        private final Weapon sword = new Weapon(
                new StatSet(Map.of("item_id", SWORD_ID, "name", "Sword", "bodypart", "rhand", "is_destroyable", true)));
        private final boolean protection = PlayerConfig.OVER_ENCHANT_PROTECTION;
        private final IllegalActionPunishmentType punishment = PlayerConfig.OVER_ENCHANT_PUNISHMENT;

        @AfterEach
        void restoreTheSettings() {
            PlayerConfig.OVER_ENCHANT_PROTECTION = protection;
            PlayerConfig.OVER_ENCHANT_PUNISHMENT = punishment;
        }

        @ParameterizedTest(name = "above the limit: {0}, a game master: {1}, kept: {2}")
        @CsvSource({"true, false, false", "false, false, true", "true, true, true"})
        void use_shouldTakeAwayWhatNoScrollCanMake(boolean above, boolean gameMaster, boolean kept) {
            PlayerConfig.OVER_ENCHANT_PROTECTION = true;
            PlayerConfig.OVER_ENCHANT_PUNISHMENT = IllegalActionPunishmentType.NONE;
            when(player.isGM()).thenReturn(gameMaster);
            final EnchantItemGroupsData limits = mock(EnchantItemGroupsData.class);
            when(limits.isOverEnchanted(any())).thenReturn(above);

            try (MockedStatic<EnchantItemGroupsData> data = mockStatic(EnchantItemGroupsData.class);
                    MockedStatic<FortSiegeManager> forts = mockStatic(FortSiegeManager.class)) {
                data.when(EnchantItemGroupsData::getInstance).thenReturn(limits);
                forts.when(FortSiegeManager::getInstance).thenReturn(mock(FortSiegeManager.class));
                final Item item = useOneOf(sword);

                verify(player, times(kept ? 1 : 0)).useEquippableItem(item, true);
            }
            assertThat(WorldLoopExtension.<Long>callInPass(() -> inventory.getInventoryItemCount(SWORD_ID, -1)))
                    .isEqualTo(kept ? 1 : 0);
        }
    }

    /** A weapon chosen during a hit goes into the hand when the hit has landed. */
    @Nested
    class EquipAfterTheHit {
        private final Weapon sword =
                new Weapon(new StatSet(Map.of("item_id", SWORD_ID, "name", "Sword", "bodypart", "rhand")));

        @ParameterizedTest(name = "flag taken meanwhile: {0}")
        @ValueSource(booleans = {false, true})
        void use_shouldLeaveTheHandAlone_whenThePlayerHasTakenAFlagMeanwhile(boolean flag) {
            when(player.getAttackEndTime()).thenAnswer(_ -> ClockBridge.gameMillis() + 100);
            final FortSiegeManager forts = mock(FortSiegeManager.class);
            final Item weapon;
            try (MockedStatic<FortSiegeManager> bridge = mockStatic(FortSiegeManager.class)) {
                bridge.when(FortSiegeManager::getInstance).thenReturn(forts);
                weapon = WorldLoopExtension.callInPass(() -> {
                    final Item item = new Item(registry.allocateTransient(), sword);
                    inventory.addItem(ItemProcessType.NONE, item, null, null);
                    use(item);
                    return item;
                });
            }
            verify(player, never()).useEquippableItem(any(), anyBoolean());
            when(player.isCombatFlagEquipped()).thenReturn(flag);

            WorldLoopExtension.passAfter(Duration.ofMillis(100));

            verify(player, times(flag ? 0 : 1)).useEquippableItem(weapon, false);
        }
    }

    @Nested
    class PutLureOnHook {
        @ParameterizedTest(name = "{0} with {1}: {2}")
        @CsvSource({"LURE, FISHINGROD, true", "LURE, BOW, false", "LURE, , false", "ARROW, FISHINGROD, false"})
        void use_shouldPutOnlyALureInTheLeftHand_andOnlyWithAFishingRod(
                String type, WeaponType weaponType, boolean expected) {
            if (weaponType != null) {
                final Weapon weapon = mock(Weapon.class);
                when(weapon.getItemType()).thenReturn(weaponType);
                when(player.getActiveWeaponItem()).thenReturn(weapon);
            }
            final EtcItem template = new EtcItem(new StatSet(Map.of(
                    "item_id",
                    LURE_ID,
                    "name",
                    "Lure",
                    "etcitem_type",
                    type,
                    "bodypart",
                    "lhand",
                    "is_stackable",
                    true)));

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                final Item item = new Item(registry.allocateTransient(), template);
                inventory.addItem(ItemProcessType.NONE, item, null, null);
                use(item);
                return inventory.getPaperdollItem(Inventory.PAPERDOLL_LHAND) == item;
            });

            assertThat(actual).isEqualTo(expected);
        }
    }

    private Item useOneOf(ItemTemplate template) {
        return WorldLoopExtension.callInPass(() -> {
            final Item item = new Item(registry.allocateTransient(), template);
            inventory.addItem(ItemProcessType.NONE, item, null, null);
            use(item);
            return item;
        });
    }

    private static EtcItem potion(String property, Object value) {
        return new EtcItem(new StatSet(Map.of(
                "item_id",
                POTION_ID,
                "name",
                "Potion",
                "is_stackable",
                true,
                "handler",
                RecordingHandler.class.getSimpleName(),
                property,
                value)));
    }

    private void use(Item item) {
        new UseItemHandler().handle(player, new UseItem(item.getObjectId(), false));
    }

    private static final class RecordingHandler implements IItemHandler {
        private final List<Item> used = new ArrayList<>();
        private boolean refuses;

        @Override
        public boolean onItemUse(Playable playable, Item item, boolean forceUse) {
            used.add(item);
            return !refuses;
        }
    }
}
