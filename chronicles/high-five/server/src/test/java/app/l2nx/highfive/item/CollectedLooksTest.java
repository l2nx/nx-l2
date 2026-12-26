/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.item;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.PlayerTemplate;
import app.l2nx.highfive.entity.item.Armor;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.EtcItemType;
import app.l2nx.highfive.item.CollectedLooks.Look;
import app.l2nx.highfive.item.CollectedLooks.Outcome;
import app.l2nx.highfive.item.CollectedLooks.Result;
import app.l2nx.highfive.managers.TransmogManager;
import app.l2nx.highfive.managers.Transmogs;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.StatSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith({WorldLoopExtension.class, PlayerInventoryHooksExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.TRANSMOG")
class CollectedLooksTest {
    private static final int SWORD = 20_000_301;
    private static final int BLADE = 20_000_302;
    private static final int DAGGER = 20_000_303;
    private static final int MAIL = 20_000_304;
    private static final int NEVER = 20_000_305;
    private static final int PIECE = 20_000_306;
    private static final int GONE = 20_000_307;
    private static final int GIVE_PRICE = 300;
    private static final int REMOVE_PRICE = 100;
    private static final Look BLADE_LOOK =
            Look.builder().id(BLADE).name("Item " + BLADE).icon("icon.blade").build();

    private final ChangedSetting<TransmogSettings> setting = ChangedSetting.of(
            GameSettings.TRANSMOG,
            "enabled=true",
            "give-price=" + GIVE_PRICE,
            "remove-price=" + REMOVE_PRICE,
            "never-items=" + NEVER);
    private final HeldItems items = new HeldItems();
    private final TransmogManager accounts = mock(TransmogManager.class);
    private final CollectedLooks looks = new CollectedLooks(accounts);
    private final ItemTemplate sword = items.weapon(SWORD, "bodypart", "rhand", "icon", "icon.sword");
    private final ItemTemplate blade = items.weapon(BLADE, "bodypart", "rhand", "icon", "icon.blade");
    private final ItemTemplate mail = armor(MAIL, "chest");
    private Player player;

    @BeforeEach
    void enter() {
        items.adena();
        player = WorldLoopExtension.callInPass(() -> items.player(80, 100, 1_000_000));
    }

    @AfterEach
    void release() {
        items.close();
        setting.close();
    }

    private ItemTemplate armor(int id, String bodyPart) {
        return items.known(new Armor(new StatSet(Map.of("item_id", id, "name", "Item " + id, "bodypart", bodyPart))));
    }

    private boolean collect(ItemTemplate template) {
        return WorldLoopExtension.callInPass(
                () -> looks.collect(player, items.hold(player.getInventory(), template, 1)));
    }

    private List<Integer> looksFor(BodyPart part) {
        return WorldLoopExtension.callInPass(
                () -> looks.of(player, part).stream().map(Look::id).toList());
    }

    private Item wear(ItemTemplate template) {
        return WorldLoopExtension.callInPass(() -> {
            final Item item = items.hold(player.getInventory(), template, 1);
            player.getInventory().equipItem(item);
            clearInvocations(player);
            return item;
        });
    }

    private Item wearRod() {
        return wear(items.weapon(SWORD, "bodypart", "lrhand", "weapon_type", "FISHINGROD"));
    }

    private Item wearLure() {
        return wear(items.template(MAIL, "bodypart", "lhand", "etcitem_type", EtcItemType.LURE));
    }

    private void holdAdena(long count) {
        WorldLoopExtension.runInPass(() -> items.hold(player.getInventory(), items.adena(), count));
    }

    private long adena() {
        return WorldLoopExtension.callInPass(() -> player.getInventory().getAdena());
    }

    private void assertWornWithLook(Item item, int look) {
        WorldLoopExtension.runInPass(() -> {
            assertThat(player.getInventory()
                            .getPaperdollItemByBodyPart(item.getTemplate().getBodyPart()))
                    .isSameAs(item);
            assertThat(item.getTransmogId()).isEqualTo(look);
        });
    }

    @Nested
    class Collect {
        @ParameterizedTest
        @CsvSource({
            "head, false",
            "rhand, true",
            "chest, true",
            "hair, true",
            "hairall, true",
            "rbracelet, false",
            "none, false",
            "wolf, false"
        })
        void collect_shouldKeepOnlyWhatIsWornBetweenHandAndHair(String bodyPart, boolean expected) {
            final boolean actual = collect(armor(PIECE, bodyPart));

            assertThat(actual).isEqualTo(expected);
            assertThat(looksFor(BodyPart.fromName(bodyPart))).isEqualTo(expected ? List.of(PIECE) : List.of());
        }

        @Test
        void collect_shouldRefuse_whatIsNoWeaponAndNoArmor() {
            assertThat(collect(items.template(PIECE, "bodypart", "lhand"))).isFalse();
        }

        @Test
        void collect_shouldRefuse_whatIsOnlyForNpcs() {
            assertThat(collect(items.weapon(PIECE, "bodypart", "rhand", "for_npc", true)))
                    .isFalse();
        }

        @Test
        void collect_shouldRefuse_anItemOfTheSetting() {
            assertThat(collect(items.weapon(NEVER, "bodypart", "rhand"))).isFalse();
        }

        @Test
        void collect_shouldKeepTheLookTheClientDraws_once() {
            assertThat(collect(items.weapon(PIECE, "bodypart", "rhand", "displayId", BLADE)))
                    .isTrue();

            assertThat(collect(blade)).isFalse();
            assertThat(looksFor(BodyPart.R_HAND)).containsExactly(BLADE);
        }
    }

    @Nested
    class Of {
        @Test
        void of_shouldTellTheLooksOfThePart_inTheOrderTheyWereCollected() {
            collect(items.weapon(DAGGER, "bodypart", "rhand", "icon", "icon.dagger"));
            collect(mail);
            collect(blade);

            assertThat(WorldLoopExtension.callInPass(() -> looks.of(player, BodyPart.R_HAND)))
                    .containsExactly(
                            Look.builder()
                                    .id(DAGGER)
                                    .name("Item " + DAGGER)
                                    .icon("icon.dagger")
                                    .build(),
                            BLADE_LOOK);
        }

        @Test
        void of_shouldTellTheLooksTheCharacterCameWith() {
            WorldLoopExtension.runInPass(() -> Transmogs.load(player, List.of(BLADE)));

            assertThat(looksFor(BodyPart.R_HAND)).containsExactly(BLADE);
        }

        @Test
        void of_shouldTellNothing_whenTheSettingIsOff() {
            collect(blade);
            setting.to("enabled=false");

            assertThat(looksFor(BodyPart.R_HAND)).isEmpty();
        }
    }

    @Nested
    class Give {
        private Outcome give(int look) {
            return WorldLoopExtension.callInPass(() -> looks.give(player, BodyPart.R_HAND, look));
        }

        @Test
        void give_shouldChangeTheLook_forThePrice() {
            collect(blade);
            holdAdena(GIVE_PRICE);
            final Item worn = wear(sword);

            assertThat(give(BLADE)).isEqualTo(new Outcome(Result.GIVEN, BLADE_LOOK));

            assertWornWithLook(worn, BLADE);
            assertThat(adena()).isZero();
            verify(player).broadcastUserInfo();
        }

        @Test
        void give_shouldLeaveTheItemAsItWas_whenThePriceIsNotPaid() {
            collect(blade);
            holdAdena(GIVE_PRICE - 1);
            final Item worn = wear(sword);

            assertThat(give(BLADE).result()).isEqualTo(Result.NOT_PAID);

            assertWornWithLook(worn, 0);
            assertThat(adena()).isEqualTo(GIVE_PRICE - 1);
            verify(player, never()).broadcastUserInfo();
        }

        @Test
        void give_shouldTakeNothing_whenNothingIsWorn() {
            collect(blade);
            holdAdena(GIVE_PRICE);

            assertThat(give(BLADE).result()).isEqualTo(Result.NOTHING_WORN);

            assertThat(adena()).isEqualTo(GIVE_PRICE);
            verify(player, never()).broadcastUserInfo();
        }

        @ParameterizedTest
        @ValueSource(ints = {DAGGER, MAIL})
        void give_shouldTakeNothing_forALookThePlayerHasNotForThisPart(int look) {
            items.weapon(DAGGER, "bodypart", "rhand");
            collect(mail);
            holdAdena(GIVE_PRICE);
            final Item worn = wear(sword);

            assertThat(give(look).result()).isEqualTo(Result.UNCHANGED);

            assertWornWithLook(worn, 0);
            assertThat(adena()).isEqualTo(GIVE_PRICE);
            verify(player, never()).broadcastUserInfo();
        }

        @ParameterizedTest
        @CsvSource({GIVE_PRICE + ", GIVEN, " + PIECE, (GIVE_PRICE - 1) + ", NOT_PAID, 0"})
        void give_shouldLeaveTheRodAndItsLureOn(long adena, Result expected, int look) {
            collect(items.weapon(PIECE, "bodypart", "lrhand"));
            holdAdena(adena);
            final Item rod = wearRod();
            final Item lure = wearLure();

            final Outcome actual = WorldLoopExtension.callInPass(() -> looks.give(player, BodyPart.LR_HAND, PIECE));

            assertThat(actual.result()).isEqualTo(expected);
            assertWornWithLook(rod, look);
            assertWornWithLook(lure, 0);
        }

        @ParameterizedTest
        @CsvSource({
            "lrhand, rhand",
            "rhand, lrhand",
            "fullarmor, chest",
            "chest, fullarmor",
            "alldress, fullarmor",
            "fullarmor, alldress",
            "hairall, hair",
            "hair, hairall"
        })
        void give_shouldTakeNothing_whenWhatIsWornInTheSlotIsOfAnotherPart(String lookPart, String wornPart) {
            when(player.getTemplate()).thenReturn(mock(PlayerTemplate.class));
            collect(armor(PIECE, lookPart));
            holdAdena(GIVE_PRICE);
            final Item worn = wear(armor(MAIL, wornPart));

            final Outcome actual =
                    WorldLoopExtension.callInPass(() -> looks.give(player, BodyPart.fromName(lookPart), PIECE));

            assertThat(actual.result()).isEqualTo(Result.NOTHING_WORN);
            assertWornWithLook(worn, 0);
            assertThat(adena()).isEqualTo(GIVE_PRICE);
            verify(player, never()).broadcastUserInfo();
        }

        @Test
        void give_shouldChangeTheLookOfAShield() {
            collect(armor(PIECE, "lhand"));
            holdAdena(GIVE_PRICE);
            final Item worn = wear(armor(MAIL, "lhand"));

            assertThat(giveToLeftHand().result()).isEqualTo(Result.GIVEN);

            assertWornWithLook(worn, PIECE);
            assertThat(adena()).isZero();
        }

        @ParameterizedTest
        @EnumSource(names = {"ARROW", "BOLT", "LURE"})
        void give_shouldTakeNothing_whenTheLeftHandHoldsNoShield(EtcItemType type) {
            collect(armor(PIECE, "lhand"));
            holdAdena(GIVE_PRICE);
            final Item worn = wear(items.template(MAIL, "bodypart", "lhand", "etcitem_type", type));

            assertThat(giveToLeftHand().result()).isEqualTo(Result.NOTHING_WORN);

            assertWornWithLook(worn, 0);
            assertThat(adena()).isEqualTo(GIVE_PRICE);
            verify(player, never()).broadcastUserInfo();
        }

        private Outcome giveToLeftHand() {
            return WorldLoopExtension.callInPass(() -> looks.give(player, BodyPart.L_HAND, PIECE));
        }
    }

    @Nested
    class Remove {
        private Item wearWithLook() {
            return wearWithLook(BLADE);
        }

        private Item wearWithLook(int look) {
            final Item item = wear(sword);
            WorldLoopExtension.runInPass(() -> item.setTransmogId(look));
            return item;
        }

        private Outcome remove() {
            return WorldLoopExtension.callInPass(() -> looks.remove(player, BodyPart.R_HAND));
        }

        @Test
        void remove_shouldGiveTheItemItsOwnLookAgain_forThePrice() {
            holdAdena(REMOVE_PRICE);
            final Item worn = wearWithLook();

            assertThat(remove()).isEqualTo(new Outcome(Result.REMOVED, BLADE_LOOK));

            assertWornWithLook(worn, 0);
            assertThat(adena()).isZero();
            verify(player).broadcastUserInfo();
        }

        @Test
        void remove_shouldNameTheLookByItsNumber_whenItsItemIsGoneFromTheDatapack() {
            holdAdena(REMOVE_PRICE);
            final Item worn = wearWithLook(GONE);

            assertThat(remove())
                    .isEqualTo(new Outcome(
                            Result.REMOVED,
                            Look.builder().id(GONE).name(String.valueOf(GONE)).build()));

            assertWornWithLook(worn, 0);
            assertThat(adena()).isZero();
            verify(player).broadcastUserInfo();
        }

        @Test
        void remove_shouldTakeALookForTwoHandsOffAnItemForOne() {
            items.weapon(DAGGER, "bodypart", "lrhand");
            holdAdena(REMOVE_PRICE);
            final Item worn = wearWithLook(DAGGER);

            final Outcome actual = WorldLoopExtension.callInPass(() -> looks.remove(player, BodyPart.LR_HAND));

            assertThat(actual.result()).isEqualTo(Result.REMOVED);
            assertWornWithLook(worn, 0);
            assertThat(adena()).isZero();
        }

        @Test
        void remove_shouldTakeALookOffArrows() {
            holdAdena(REMOVE_PRICE);
            final Item worn = wear(items.template(MAIL, "bodypart", "lhand", "etcitem_type", EtcItemType.ARROW));
            WorldLoopExtension.runInPass(() -> worn.setTransmogId(BLADE));

            final Outcome actual = WorldLoopExtension.callInPass(() -> looks.remove(player, BodyPart.L_HAND));

            assertThat(actual.result()).isEqualTo(Result.REMOVED);
            assertWornWithLook(worn, 0);
        }

        @Test
        void remove_shouldLeaveTheLook_whenThePriceIsNotPaid() {
            holdAdena(REMOVE_PRICE - 1);
            final Item worn = wearWithLook();

            assertThat(remove().result()).isEqualTo(Result.NOT_PAID);

            assertWornWithLook(worn, BLADE);
            assertThat(adena()).isEqualTo(REMOVE_PRICE - 1);
            verify(player, never()).broadcastUserInfo();
        }

        @Test
        void remove_shouldTakeNothing_whenTheItemHasItsOwnLook() {
            holdAdena(REMOVE_PRICE);
            final Item worn = wear(sword);

            assertThat(remove().result()).isEqualTo(Result.UNCHANGED);

            assertWornWithLook(worn, 0);
            assertThat(adena()).isEqualTo(REMOVE_PRICE);
            verify(player, never()).broadcastUserInfo();
        }

        @ParameterizedTest
        @CsvSource({REMOVE_PRICE + ", REMOVED, 0", (REMOVE_PRICE - 1) + ", NOT_PAID, " + BLADE})
        void remove_shouldLeaveTheRodAndItsLureOn(long adena, Result expected, int look) {
            holdAdena(adena);
            final Item rod = wearRod();
            final Item lure = wearLure();
            WorldLoopExtension.runInPass(() -> rod.setTransmogId(BLADE));

            final Outcome actual = WorldLoopExtension.callInPass(() -> looks.remove(player, BodyPart.LR_HAND));

            assertThat(actual.result()).isEqualTo(expected);
            assertWornWithLook(rod, look);
            assertWornWithLook(lure, 0);
        }

        @Test
        void remove_shouldTakeNothing_whenNothingIsWorn() {
            holdAdena(REMOVE_PRICE);

            assertThat(remove().result()).isEqualTo(Result.NOTHING_WORN);

            assertThat(adena()).isEqualTo(REMOVE_PRICE);
        }
    }

    @Nested
    class Leaving {
        private final UUID accountId = EntityIds.next();

        @BeforeEach
        void collectForTheAccount() {
            when(player.getAccountId()).thenReturn(accountId);
            collect(blade);
            collect(mail);
        }

        private void leave() {
            WorldLoopExtension.runInPass(() -> looks.leaving(player));
            runNextPass();
        }

        private void runNextPass() {
            WorldLoopExtension.runInPass(() -> {});
        }

        @Test
        void leaving_shouldStoreTheLooksForTheAccount_whenTheyAreShared() {
            setting.to("enabled=true", "shared-in-account=true");

            leave();

            verify(accounts).addForAccount(accountId, Set.of(BLADE, MAIL));
        }

        @Test
        void leaving_shouldStoreTheLookOfAnItemReceivedInTheSamePass_whenTheyAreShared() {
            setting.to("enabled=true", "shared-in-account=true");
            // The manager copies them at the call, and what it is given may be a live view.
            final Set<Integer> stored = new HashSet<>();
            doAnswer(call -> stored.addAll(call.getArgument(1))).when(accounts).addForAccount(any(), any());

            WorldLoopExtension.runInPass(() -> {
                final Item received = items.hold(player.getInventory(), armor(PIECE, "legs"), 1);
                WorldPartition.loop().execute(() -> looks.collect(player, received));
                looks.leaving(player);
            });
            runNextPass();

            assertThat(stored).containsExactlyInAnyOrder(BLADE, MAIL, PIECE);
        }

        @ParameterizedTest
        @CsvSource({"true, false", "false, true"})
        void leaving_shouldStoreNothing_whenTheSettingOrTheSharingIsOff(boolean enabled, boolean shared) {
            setting.to("enabled=" + enabled, "shared-in-account=" + shared);

            leave();

            verify(accounts, never()).addForAccount(any(), any());
        }
    }
}
