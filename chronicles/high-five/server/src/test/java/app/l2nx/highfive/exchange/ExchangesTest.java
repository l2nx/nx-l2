/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.exchange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.data.xml.EnchantItemOptionsData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.exchange.view.ExchangeClosed;
import app.l2nx.highfive.exchange.view.ExchangeConfirmed;
import app.l2nx.highfive.exchange.view.ExchangeOpened;
import app.l2nx.highfive.exchange.view.ItemOffered;
import app.l2nx.highfive.exchange.view.PartnerConfirmed;
import app.l2nx.highfive.exchange.view.PartnerOfferedItem;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.StatSet;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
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
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class ExchangesTest {
    private static final int SWORD_ID = 20_000_060;
    private static final int ARROW_ID = 20_000_061;
    private static final int LEVEL = 85;
    private static final Duration UNTIL_THE_CHECK = Duration.ofMillis(1_001);

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final EtcItem sword = new EtcItem(new StatSet(Map.of("item_id", SWORD_ID, "name", "Sword", "weight", 10)));
    private final EtcItem arrows =
            new EtcItem(new StatSet(Map.of("item_id", ARROW_ID, "name", "Arrow", "is_stackable", true)));
    private final EtcItem adena =
            new EtcItem(new StatSet(Map.of("item_id", Inventory.ADENA_ID, "name", "Adena", "is_stackable", true)));
    private final Trader seller = new Trader(268_435_600, "Seller");
    private final Trader buyer = new Trader(268_435_601, "Buyer");
    private final List<Item> items = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private long maxAdena;

    /** A player with a real inventory, and what its client was shown. */
    private static final class Trader {
        final Player player = mock(Player.class);
        final PlayerInventory inventory = new PlayerInventory(player);
        final List<ViewEvent> shown = new ArrayList<>();

        Trader(int handle, String name) {
            when(player.getObjectId()).thenReturn(handle);
            when(player.getName()).thenReturn(name);
            when(player.isPlayer()).thenReturn(true);
            when(player.getLevel()).thenReturn(LEVEL);
            when(player.isOnline()).thenReturn(true);
            when(player.asPlayer()).thenReturn(player);
            when(player.controller()).thenReturn(player);
            when(player.getInventory()).thenReturn(inventory);
            when(player.getInventoryLimit()).thenReturn(80);
            when(player.getAppearance()).thenReturn(mock(PlayerAppearance.class));
            when(player.getAppearance().getVisibleName()).thenReturn(name);
            when(player.getMaxLoad()).thenReturn(1_000);
            when(player.getEffectList()).thenReturn(mock(EffectList.class));
            when(player.checkItemManipulation(anyInt(), anyLong(), anyString())).thenCallRealMethod();
            final AccessLevel level = mock(AccessLevel.class);
            when(level.allowTransaction()).thenReturn(true);
            when(player.getAccessLevel()).thenReturn(level);
            final ClientPort port = mock(ClientPort.class);
            doAnswer(call -> shown.add(call.getArgument(0))).when(port).emit(any());
            when(player.getPort()).thenReturn(port);
            try {
                final Field field = Player.class.getDeclaredField("inventory");
                field.setAccessible(true);
                field.set(player, inventory);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        /** Adena, arrows and swords. */
        long[] stock() {
            return new long[] {
                inventory.getAdena(),
                inventory.getInventoryItemCount(ARROW_ID, -1),
                inventory.getInventoryItemCount(SWORD_ID, -1)
            };
        }

        List<Boolean> closings() {
            return shown.stream()
                    .filter(ExchangeClosed.class::isInstance)
                    .map(event -> ((ExchangeClosed) event).done())
                    .toList();
        }
    }

    @BeforeEach
    void bothInTheWorldWithAnExchangeOpen() {
        new IdManager(registry);
        new ItemManager(mock(ItemRepository.class), registry, mock(WorldMail.class), mock(BackgroundQueries.class));
        final ItemData data = mock(ItemData.class);
        when(data.getTemplate(SWORD_ID)).thenReturn(sword);
        when(data.getTemplate(ARROW_ID)).thenReturn(arrows);
        when(data.getTemplate(Inventory.ADENA_ID)).thenReturn(adena);
        bind(ItemData.class, ItemData::getInstance, data);
        bind(EnchantItemOptionsData.class, EnchantItemOptionsData::getInstance, mock(EnchantItemOptionsData.class));
        maxAdena = PlayerConfig.MAX_ADENA;
        PlayerConfig.MAX_ADENA = 1_000_000;
        WorldLoopExtension.runInPass(() -> {
            World.addObject(seller.player);
            World.addObject(buyer.player);
            Exchanges.open(seller.player, buyer.player);
        });
    }

    @AfterEach
    void tearDown() {
        WorldLoopExtension.runInPass(() -> {
            Exchanges.cancel(seller.player);
            // The world keeps a player who teleports.
            when(seller.player.isTeleporting()).thenReturn(false);
            items.forEach(World::removeObject);
            World.removeObject(seller.player);
            World.removeObject(buyer.player);
        });
        statics.forEach(MockedStatic::close);
        PlayerConfig.MAX_ADENA = maxAdena;
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification accessor, T instance) {
        final MockedStatic<T> mocked = mockStatic(type);
        statics.add(mocked);
        mocked.when(accessor).thenReturn(instance);
    }

    private Item held(Trader trader, EtcItem template, long count) {
        final Item item = new Item(registry.allocateTransient(), template);
        World.addObject(item);
        items.add(item);
        item.setCount(count);
        trader.inventory.addItem(ItemProcessType.NONE, item, null, null);
        return item;
    }

    private static long[] stockOf(Trader trader) {
        return WorldLoopExtension.callInPass(trader::stock);
    }

    private static MessageShown about(MessageKey message, Trader other) {
        return MessageShown.of(
                message,
                new MessageParam.PlayerName(other.player.getAppearance().getVisibleName()));
    }

    private static ExchangeOpened.Partner stranger(Trader trader) {
        return ExchangeOpened.Partner.builder()
                .handle(trader.player.getObjectId())
                .level(LEVEL)
                .build();
    }

    @Nested
    class Open {
        @Test
        void open_shouldTellWhatThePartnerIsToTheViewer() {
            when(seller.player.isFriend(buyer.player.getObjectId())).thenReturn(true);
            for (Trader trader : List.of(seller, buyer)) {
                when(trader.player.getClanId()).thenReturn(5);
                when(trader.player.getAllyId()).thenReturn(6);
            }
            WorldLoopExtension.runInPass(() -> {
                Exchanges.cancel(seller.player);
                Exchanges.open(seller.player, buyer.player);
            });

            final ExchangeOpened.Partner ofTheClan =
                    stranger(buyer).toBuilder().clanMate(true).ally(true).build();
            assertThat(seller.shown)
                    .endsWith(new ExchangeOpened(
                            ofTheClan.toBuilder().friend(true).build(), List.of()));
            assertThat(buyer.shown)
                    .endsWith(new ExchangeOpened(
                            ofTheClan.toBuilder()
                                    .handle(seller.player.getObjectId())
                                    .build(),
                            List.of()));
        }

        @Test
        void open_shouldShowEachTheOtherOne() {
            assertThat(seller.shown)
                    .containsExactly(
                            about(MessageKey.YOU_BEGIN_TRADING_WITH_C1, buyer),
                            new ExchangeOpened(stranger(buyer), List.of()));
            assertThat(buyer.shown)
                    .containsExactly(
                            about(MessageKey.YOU_BEGIN_TRADING_WITH_C1, seller),
                            new ExchangeOpened(stranger(seller), List.of()));
        }
    }

    @Nested
    class Busy {
        private static boolean isBusy(Trader trader) {
            return WorldLoopExtension.callInPass(() -> Exchanges.isBusy(trader.player));
        }

        @Test
        void isBusy_shouldHoldForAnOpenExchangeAndForARequest() {
            assertThat(isBusy(seller)).isTrue();

            WorldLoopExtension.runInPass(() -> Exchanges.cancel(seller.player));
            assertThat(isBusy(seller)).isFalse();

            when(seller.player.isRequestRunning()).thenReturn(true);
            assertThat(isBusy(seller)).isTrue();
        }

        // Or anybody could keep a player from their own items by inviting them.
        @Test
        void isBusy_shouldNotHoldForAnInvitation() {
            WorldLoopExtension.runInPass(() -> Exchanges.cancel(seller.player));
            when(seller.player.isProcessingRequest()).thenReturn(true);

            assertThat(isBusy(seller)).isFalse();
        }
    }

    @Nested
    class Refuse {
        @Test
        void refuse_shouldHoldUntilItIsTakenBack() {
            final List<Boolean> refusing = WorldLoopExtension.callInPass(() -> {
                final List<Boolean> states = new ArrayList<>();
                for (boolean refuses : new boolean[] {true, true, false, false}) {
                    Exchanges.refuse(seller.player, refuses);
                    states.add(Exchanges.isRefusing(seller.player));
                }
                return states;
            });

            assertThat(refusing).containsExactly(true, true, false, false);
        }
    }

    @Nested
    class Offer {
        @Test
        void offer_shouldShowTheAmountToBoth() {
            WorldLoopExtension.runInPass(() ->
                    Exchanges.offer(seller.player, held(seller, arrows, 10).getObjectId(), 3));

            assertThat(seller.shown.getLast()).isInstanceOfSatisfying(ItemOffered.class, offered -> {
                assertThat(offered.item().count()).isEqualTo(3);
                assertThat(offered.left()).isEqualTo(7);
            });
            assertThat(buyer.shown.getLast())
                    .isInstanceOfSatisfying(
                            PartnerOfferedItem.class,
                            offered -> assertThat(offered.item().count()).isEqualTo(3));
        }

        @ParameterizedTest(name = "{0} of 10 arrows")
        @ValueSource(longs = {-1, 0, 11})
        void offer_shouldRefuseAnAmountThePlayerHasNot(long count) {
            WorldLoopExtension.runInPass(() ->
                    Exchanges.offer(seller.player, held(seller, arrows, 10).getObjectId(), count));

            assertThat(seller.shown.getLast()).isEqualTo(MessageShown.of(MessageKey.NOTHING_HAPPENED));
        }

        @Test
        void offer_shouldRefuseTheSameItemTwice() {
            WorldLoopExtension.runInPass(() -> {
                final int handle = held(seller, arrows, 10).getObjectId();
                Exchanges.offer(seller.player, handle, 6);
                Exchanges.offer(seller.player, handle, 6);
            });

            assertThat(seller.shown.getLast()).isEqualTo(MessageShown.of(MessageKey.NOTHING_HAPPENED));
        }

        @Test
        void offer_shouldRefuseAnItemOfThePartner() {
            WorldLoopExtension.runInPass(
                    () -> Exchanges.offer(seller.player, held(buyer, sword, 1).getObjectId(), 1));

            assertThat(seller.shown.getLast()).isEqualTo(MessageShown.of(MessageKey.NOTHING_HAPPENED));
        }

        // The window does not list it, only a changed client offers it.
        @Test
        void offer_shouldRefuseAWornItem() {
            WorldLoopExtension.runInPass(() -> {
                final Item worn = held(seller, sword, 1);
                worn.setItemLocation(ItemLocation.PAPERDOLL);
                Exchanges.offer(seller.player, worn.getObjectId(), 1);
            });

            assertThat(seller.shown.getLast()).isEqualTo(MessageShown.of(MessageKey.NOTHING_HAPPENED));
        }

        @Test
        void offer_shouldChangeNothing_onceOneOfThemHasConfirmed() {
            WorldLoopExtension.runInPass(() -> {
                final int late = held(seller, sword, 1).getObjectId();
                Exchanges.confirm(buyer.player);
                Exchanges.offer(seller.player, late, 1);
                Exchanges.confirm(seller.player);
            });

            assertThat(seller.shown)
                    .contains(MessageShown.of(
                            MessageKey
                                    .YOU_MAY_NO_LONGER_ADJUST_ITEMS_IN_THE_TRADE_BECAUSE_THE_TRADE_HAS_BEEN_CONFIRMED));
            assertThat(stockOf(seller)).containsExactly(0, 0, 1);
            assertThat(buyer.closings()).containsExactly(true);
        }
    }

    @Nested
    class Confirm {
        @Test
        void confirm_shouldTellThePartner_andWait() {
            WorldLoopExtension.runInPass(() -> Exchanges.confirm(seller.player));

            assertThat(buyer.shown)
                    .endsWith(about(MessageKey.C1_HAS_CONFIRMED_THE_TRADE, seller), new PartnerConfirmed());
            assertThat(seller.shown).endsWith(new ExchangeConfirmed());
            assertThat(seller.closings()).isEmpty();
        }

        @Test
        void confirm_shouldBeAnnouncedOnce_andWait_whenOneConfirmsTwice() {
            WorldLoopExtension.runInPass(() -> {
                Exchanges.confirm(seller.player);
                Exchanges.confirm(seller.player);
            });

            assertThat(buyer.shown).containsOnlyOnce(new PartnerConfirmed());
            assertThat(seller.shown).containsOnlyOnce(new ExchangeConfirmed());
            assertThat(seller.closings()).isEmpty();
        }

        @Test
        void confirm_shouldSwapWhatBothOffer() {
            WorldLoopExtension.runInPass(() -> {
                Exchanges.offer(seller.player, held(seller, sword, 1).getObjectId(), 1);
                Exchanges.offer(buyer.player, held(buyer, adena, 500).getObjectId(), 200);
                Exchanges.confirm(seller.player);
                Exchanges.confirm(buyer.player);
            });

            assertThat(stockOf(seller)).containsExactly(200, 0, 0);
            assertThat(stockOf(buyer)).containsExactly(300, 0, 1);
            assertThat(seller.shown)
                    .endsWith(new ExchangeClosed(true), MessageShown.of(MessageKey.YOUR_TRADE_WAS_SUCCESSFUL));
            assertThat(WorldLoopExtension.callInPass(() -> Exchanges.isOpen(seller.player)))
                    .isFalse();
        }

        static Stream<Arguments> lacks() {
            return Stream.of(
                    Arguments.of(MessageKey.YOU_HAVE_EXCEEDED_THE_WEIGHT_LIMIT, (Consumer<Player>)
                            player -> when(player.getMaxLoad()).thenReturn(9)),
                    Arguments.of(MessageKey.YOUR_INVENTORY_IS_FULL, (Consumer<Player>)
                            player -> when(player.getInventoryLimit()).thenReturn(1)));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("lacks")
        void confirm_shouldMoveNothing_whenOneHasNoRoom(MessageKey reason, Consumer<Player> lack) {
            WorldLoopExtension.runInPass(() -> {
                Exchanges.offer(seller.player, held(seller, sword, 1).getObjectId(), 1);
                Exchanges.offer(buyer.player, held(buyer, adena, 500).getObjectId(), 200);
                lack.accept(buyer.player);
                Exchanges.confirm(seller.player);
                Exchanges.confirm(buyer.player);
            });

            assertThat(stockOf(seller)).containsExactly(0, 0, 1);
            assertThat(stockOf(buyer)).containsExactly(500, 0, 0);
            assertThat(seller.shown).endsWith(new ExchangeClosed(false), MessageShown.of(reason));
            assertThat(buyer.shown).endsWith(new ExchangeClosed(false), MessageShown.of(reason));
        }

        @Test
        void confirm_shouldMoveNothing_whenOneWouldHoldTooMuchAdena() {
            WorldLoopExtension.runInPass(() -> {
                held(seller, adena, PlayerConfig.MAX_ADENA - 100);
                Exchanges.offer(buyer.player, held(buyer, adena, 500).getObjectId(), 101);
                Exchanges.confirm(seller.player);
                Exchanges.confirm(buyer.player);
            });

            assertThat(stockOf(buyer)).containsExactly(500, 0, 0);
            assertThat(buyer.shown.getLast())
                    .isEqualTo(MessageShown.of(MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT));
        }
    }

    @Nested
    class End {
        /** What makes an open exchange impossible, done to the seller. */
        private void befall(Obstacle obstacle) {
            final Player player = seller.player;
            switch (obstacle) {
                case NOT_AUTHORIZED ->
                    when(player.getAccessLevel().allowTransaction()).thenReturn(false);
                case REPORTED -> {
                    final AbstractEffect effect = mock(AbstractEffect.class);
                    final BuffInfo penalty = mock(BuffInfo.class);
                    when(penalty.getEffects()).thenReturn(List.of(effect));
                    when(player.getEffectList().getBuffInfoByAbnormalType(AbnormalType.BOT_PENALTY))
                            .thenReturn(penalty);
                }
                case OFFLINE -> when(player.isInOfflineMode()).thenReturn(true);
                case DEAD -> when(player.isAlikeDead()).thenReturn(true);
                case TELEPORTING -> when(player.isTeleporting()).thenReturn(true);
                case IN_OLYMPIAD -> when(player.isInOlympiadMode()).thenReturn(true);
                case CHAOTIC -> when(player.getKarma()).thenReturn(1);
                case JAILED -> when(player.isJailed()).thenReturn(true);
                case STORE_OPEN ->
                    WorldLoopExtension.runInPass(() -> PrivateStores.open(player, PrivateStoreType.SELL));
            }
        }

        private void assertCancelledBySeller() {
            assertThat(seller.closings()).containsExactly(false);
            assertThat(buyer.shown)
                    .endsWith(new ExchangeClosed(false), about(MessageKey.C1_HAS_CANCELLED_THE_TRADE, seller));
            assertThat(WorldLoopExtension.callInPass(
                            () -> Exchanges.isOpen(seller.player) || Exchanges.isOpen(buyer.player)))
                    .isFalse();
        }

        /** Nobody is named: either of them may have gone. */
        private void assertEndedApart() {
            for (Trader trader : List.of(seller, buyer)) {
                assertThat(trader.shown)
                        .endsWith(new ExchangeClosed(false), MessageShown.of(MessageKey.YOUR_TARGET_IS_OUT_OF_RANGE));
            }
        }

        @ParameterizedTest
        @EnumSource
        void exchange_shouldEndWithinASecond_whenOneOfThemMayNotExchangeAnyMore(Obstacle obstacle) {
            withKarmaAndJailForbidden(() -> {
                befall(obstacle);
                WorldLoopExtension.passAfter(UNTIL_THE_CHECK);
            });

            assertCancelledBySeller();
        }

        @ParameterizedTest
        @EnumSource
        void exchange_shouldAcceptNoConfirmation_beforeTheCheckHasRun(Obstacle obstacle) {
            withKarmaAndJailForbidden(() -> {
                WorldLoopExtension.runInPass(() -> {
                    Exchanges.offer(seller.player, held(seller, sword, 1).getObjectId(), 1);
                    Exchanges.confirm(buyer.player);
                });
                befall(obstacle);
                WorldLoopExtension.runInPass(() -> Exchanges.confirm(seller.player));
            });

            assertThat(stockOf(seller)).containsExactly(0, 0, 1);
            assertCancelledBySeller();
        }

        @Test
        void exchange_shouldEnd_whenTheyWalkApart() {
            when(seller.player.calculateDistance3D(buyer.player)).thenReturn(151.0);

            WorldLoopExtension.passAfter(UNTIL_THE_CHECK);

            assertEndedApart();
        }

        @Test
        void exchange_shouldEnd_whenOneEntersAnotherInstance() {
            when(buyer.player.getInstanceId()).thenReturn(7);

            WorldLoopExtension.passAfter(UNTIL_THE_CHECK);

            assertEndedApart();
        }

        static Stream<Arguments> lossesOfAnOffer() {
            return Stream.of(
                    Arguments.of("used up in part", (Consumer<Item>) item -> item.setCount(4)),
                    Arguments.of("enchanted", (Consumer<Item>) item -> item.setEnchantLevel(1)),
                    Arguments.of("gone from the world", (Consumer<Item>) World::removeObject));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("lossesOfAnOffer")
        void exchange_shouldEnd_whenAnOfferedItemIsNotWhatWasShown(String name, Consumer<Item> loss) {
            WorldLoopExtension.runInPass(() -> {
                final Item offered = held(seller, arrows, 10);
                Exchanges.offer(seller.player, offered.getObjectId(), 5);
                loss.accept(offered);
            });

            WorldLoopExtension.passAfter(UNTIL_THE_CHECK);

            assertCancelledBySeller();
        }

        @Test
        void exchange_shouldGoOn_whileNothingStandsAgainstIt() {
            when(seller.player.isInCombat()).thenReturn(true);

            WorldLoopExtension.passAfter(UNTIL_THE_CHECK);
            WorldLoopExtension.passAfter(UNTIL_THE_CHECK);

            assertThat(seller.closings()).isEmpty();
        }

        @Test
        void leaving_shouldEndItAtOnce() {
            WorldLoopExtension.runInPass(() -> new Exchanges().leaving(seller.player));

            assertCancelledBySeller();
        }

        @Test
        void duel_shouldEndItAtOnce() {
            WorldLoopExtension.runInPass(() -> Duels.begin(seller.player, 1));

            assertCancelledBySeller();
        }

        @Test
        void cancel_shouldEndItAtOnce_alsoAfterTheConfirmationOfThePartner() {
            WorldLoopExtension.runInPass(() -> {
                Exchanges.confirm(buyer.player);
                Exchanges.cancel(seller.player);
            });

            assertCancelledBySeller();
        }

        private static void withKarmaAndJailForbidden(Runnable body) {
            final boolean karma = PlayerConfig.ALT_GAME_KARMA_PLAYER_CAN_TRADE;
            final boolean jail = GeneralConfig.JAIL_DISABLE_TRANSACTION;
            PlayerConfig.ALT_GAME_KARMA_PLAYER_CAN_TRADE = false;
            GeneralConfig.JAIL_DISABLE_TRANSACTION = true;
            try {
                body.run();
            } finally {
                PlayerConfig.ALT_GAME_KARMA_PLAYER_CAN_TRADE = karma;
                GeneralConfig.JAIL_DISABLE_TRANSACTION = jail;
            }
        }
    }

    /** Both do anything at any time: nothing is lost or made, and each gets exactly what the other's window has shown. */
    @Nested
    class AnyOrder {
        static LongStream seeds() {
            return LongStream.range(0, 200);
        }

        @ParameterizedTest(name = "seed {0}")
        @MethodSource("seeds")
        void exchange_shouldGiveWhatWasShownOrNothing(long seed) {
            final Random random = new Random(seed);
            WorldLoopExtension.runInPass(() -> {
                final List<Item> stock = new ArrayList<>();
                for (Trader trader : List.of(seller, buyer)) {
                    stock.add(held(trader, adena, 1_000));
                    stock.add(held(trader, arrows, 1 + random.nextInt(50)));
                    stock.add(held(trader, sword, 1));
                }
                long[] all = sum(seller.stock(), buyer.stock());
                long[] before = buyer.stock();
                for (int step = 0; (step < 12) && Exchanges.isOpen(seller.player); step++) {
                    final Player player = (random.nextBoolean() ? seller : buyer).player;
                    final Item item = stock.get(random.nextInt(stock.size()));
                    switch (random.nextInt(20)) {
                        case 0, 1, 2, 3 -> Exchanges.confirm(player);
                        case 4 -> Exchanges.cancel(player);
                        case 5 -> item.setEnchantLevel(item.getEnchantLevel() + 1);
                        case 6, 7 -> {
                            item.setCount(1 + random.nextLong(item.getCount()));
                            before = buyer.stock();
                            all = sum(seller.stock(), buyer.stock());
                        }
                        default -> Exchanges.offer(player, item.getObjectId(), 1 + random.nextInt(60));
                    }
                }
                final boolean done = buyer.closings().contains(true);
                final long[] expected = done ? plusShown(before) : before;

                assertThat(buyer.stock()).containsExactly(expected);
                assertThat(sum(seller.stock(), buyer.stock())).containsExactly(all);
            });
        }

        private static long[] sum(long[] one, long[] other) {
            return IntStream.range(0, one.length)
                    .mapToLong(i -> one[i] + other[i])
                    .toArray();
        }

        private long[] plusShown(long[] before) {
            final long[] worth = before.clone();
            for (ViewEvent event : buyer.shown) {
                if (event instanceof PartnerOfferedItem received) {
                    worth[indexOf(received.item().itemTemplateId())] +=
                            received.item().count();
                } else if (event instanceof ItemOffered given) {
                    worth[indexOf(given.item().itemTemplateId())] -=
                            given.item().count();
                }
            }
            return worth;
        }

        private static int indexOf(int template) {
            return switch (template) {
                case Inventory.ADENA_ID -> 0;
                case ARROW_ID -> 1;
                default -> 2;
            };
        }
    }
}
