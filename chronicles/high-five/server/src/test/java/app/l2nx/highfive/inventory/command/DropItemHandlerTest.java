/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.inventory.command;

import static org.junit.jupiter.api.Named.named;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.AdminSettings;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.EtcItemType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.item.KeptPetItems;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.loot.GroundItems;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.npcservice.ImpossibleRequest;
import app.l2nx.highfive.npcservice.RefusalLog;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.punishment.JailSettings;
import app.l2nx.highfive.skill.Casts;
import app.l2nx.highfive.teleport.TeleportSettings;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("GeneralConfig")
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.TELEPORT")
@ResourceLock("GameSettings.ADMIN")
@ResourceLock("GameSettings.JAIL")
class DropItemHandlerTest {
    private static final int HANDLE = 7;
    private static final int ARROW_ID = 17;
    private static final int PLACE_Z = 3;

    private final MockedStatic<Exchanges> exchanges = mockStatic(Exchanges.class);
    private final MockedStatic<PrivateStores> stores = mockStatic(PrivateStores.class);
    private final MockedStatic<Angling> angling = mockStatic(Angling.class);
    private final MockedStatic<RefusalLog> refusalLog = mockStatic(RefusalLog.class);
    private final MockedStatic<GroundItems> ground = mockStatic(GroundItems.class);
    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private final Player player = mock(Player.class);
    private final Item arrows = mock(Item.class);
    private final EtcItem template = mock(EtcItem.class);
    private final FloodProtectors limits = mock(FloodProtectors.class);
    private final AccessLevel access = mock(AccessLevel.class);
    private final boolean discarding = GeneralConfig.ALLOW_DISCARDITEM;
    private final ChangedSetting<JailSettings> jailed = ChangedSetting.of(GameSettings.JAIL);
    private final ChangedSetting<AdminSettings> restricted = ChangedSetting.of(GameSettings.ADMIN);
    private final ChangedSetting<TeleportSettings> protection =
            ChangedSetting.of(GameSettings.TELEPORT, "protection.after-entry=0s");

    @BeforeEach
    void setUp() {
        GeneralConfig.ALLOW_DISCARDITEM = true;
        final GameClient client = mock(GameClient.class);
        when(limits.admits(PacketLimit.DROP_ITEM)).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(access.allowTransaction()).thenReturn(true);
        when(player.getAccessLevel()).thenReturn(access);
        when(player.getClient()).thenReturn(client);
        when(player.getInventory()).thenReturn(inventory);
        when(player.validateItemManipulation(HANDLE, ItemProcessType.DROP)).thenReturn(true);
        when(player.isInsideRadius2D(anyInt(), anyInt(), anyInt(), anyInt())).thenReturn(true);
        when(arrows.getId()).thenReturn(ARROW_ID);
        when(arrows.getCount()).thenReturn(10L);
        when(arrows.isStackable()).thenReturn(true);
        when(arrows.isDropable()).thenReturn(true);
        when(arrows.getTemplate()).thenReturn(template);
        when(inventory.getItemByObjectId(HANDLE)).thenReturn(arrows);
        when(inventory.getInventoryItemCount(ARROW_ID, -1)).thenReturn(10L);
        when(inventory.canManipulateWithItemId(ARROW_ID)).thenReturn(true);
    }

    @AfterEach
    void releaseStatics() {
        GeneralConfig.ALLOW_DISCARDITEM = discarding;
        jailed.close();
        restricted.close();
        protection.close();
        List.of(exchanges, stores, angling, refusalLog, ground).forEach(MockedStatic::close);
    }

    @Test
    void handle_shouldDropTheItemWhereThePlayerPutsIt() {
        drop(4);

        ground.verify(() -> GroundItems.put(player, arrows, 4, 1, 2, PLACE_Z));
    }

    @Test
    void handle_shouldKeepTheItemAndSayWhy_whenNoMoreMayLieThere() {
        ground.when(() -> GroundItems.refusalOf(player, 1, 2, PLACE_Z)).thenReturn(ServerText.TOO_MUCH_IN_THIS_PLACE);

        drop(4);

        ground.verify(() -> GroundItems.put(any(), any(), anyLong(), anyInt(), anyInt(), anyInt()), never());
        verify(player).tell(ServerText.TOO_MUCH_IN_THIS_PLACE);
        refusalLog.verify(() -> RefusalLog.write(eq(player), eq(ServerText.TOO_MUCH_IN_THIS_PLACE), any()));
    }

    @Test
    void handle_shouldRefuse_whenThePlaceIsTooFar() {
        when(player.isInsideRadius2D(anyInt(), anyInt(), anyInt(), anyInt())).thenReturn(false);

        drop(4);

        assertKept(MessageKey.YOU_CANNOT_DISCARD_SOMETHING_THAT_FAR_AWAY_FROM_YOU);
    }

    /** The difference to the first does not fit into an int, and has no absolute value there. */
    @ParameterizedTest(name = "z {0}")
    @ValueSource(ints = {Integer.MIN_VALUE, -51, 51, Integer.MAX_VALUE})
    void handle_shouldRefuse_whenThePlaceIsTooHighOrTooDeep(int z) {
        drop(4, z);

        assertKept(MessageKey.YOU_CANNOT_DISCARD_SOMETHING_THAT_FAR_AWAY_FROM_YOU);
    }

    @Test
    void handle_shouldRefuse_whenThereIsLess() {
        drop(11);

        assertKept(MessageKey.THIS_ITEM_CANNOT_BE_DISCARDED);
    }

    @Test
    void handle_shouldRefuse_whenACastNeedsThem() {
        final Skill skill = mock(Skill.class);
        when(skill.getItemConsumeId()).thenReturn(ARROW_ID);
        when(skill.getItemConsumeCount()).thenReturn(7);
        WorldLoopExtension.runInPass(() -> Casts.waitFor(player, skill, 1_000, () -> {}));

        drop(4);

        assertKept(MessageKey.THIS_ITEM_CANNOT_BE_DISCARDED);
    }

    @Test
    void handle_shouldRefuseACountTheClientNeverSends() {
        drop(-1);

        refusalLog.verify(() -> RefusalLog.write(eq(player), eq(ImpossibleRequest.DROP_COUNT), any()));
        assertNothingDropped();
    }

    static Stream<Arguments> refusals() {
        return Stream.of(
                refusal("the player is dead", test -> when(test.player.isDead()).thenReturn(true)),
                refusal(
                        "another drop was a moment ago",
                        test -> when(test.limits.admits(PacketLimit.DROP_ITEM)).thenReturn(false)),
                refusal(
                        "the place is 51 below",
                        test -> when(test.player.getZ()).thenReturn(PLACE_Z + 51)),
                refusal("the server lets nobody discard", _ -> GeneralConfig.ALLOW_DISCARDITEM = false),
                refusal(
                        "the item is bound to its owner",
                        test -> when(test.arrows.isDropable()).thenReturn(false)),
                refusal(
                        "it is a quest item",
                        test -> when(test.arrows.isQuestItem()).thenReturn(true)),
                refusal(
                        "it is a quest item by its second type",
                        test -> when(test.template.getType2()).thenReturn(ItemTemplate.TYPE2_QUEST)),
                refusal(
                        "it is in another transaction",
                        test -> when(test.player.validateItemManipulation(HANDLE, ItemProcessType.DROP))
                                .thenReturn(false)),
                refusal("it is the collar of a pet that carries something", test -> {
                    when(test.arrows.getItemType()).thenReturn(EtcItemType.PET_COLLAR);
                    WorldLoopExtension.runInPass(() -> KeptPetItems.holdControlItems(test.player, true));
                }),
                refusal(
                        "nothing may be dropped in the zone",
                        test -> when(test.player.isInsideZone(ZoneId.NO_ITEM_DROP))
                                .thenReturn(true)),
                refusal("the player is still protected after a teleport", test -> {
                    test.protection.to("protection.after-entry=5s");
                    when(test.player.isInvul()).thenReturn(true);
                }),
                refusal("the player is in jail", test -> {
                    test.jailed.to("closes-trade=true");
                    when(test.player.isJailed()).thenReturn(true);
                }),
                refusal(
                        "the access level allows no transaction",
                        test -> when(test.access.allowTransaction()).thenReturn(false)),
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
                        test -> test.angling
                                .when(() -> Angling.isFishing(test.player))
                                .thenReturn(true)),
                refusal("the player flies", test -> when(test.player.isFlying()).thenReturn(true)),
                refusal(
                        "the bag is locked for the item",
                        test -> when(test.inventory.canManipulateWithItemId(ARROW_ID))
                                .thenReturn(false)));
    }

    private static Arguments refusal(String name, Consumer<DropItemHandlerTest> given) {
        return arguments(named(name, given));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusals")
    void handle_shouldKeepTheItem(Consumer<DropItemHandlerTest> given) {
        given.accept(this);

        drop(4);

        assertNothingDropped();
        verify(inventory, never()).unEquipItemInSlotAndRecord(anyInt());
    }

    /** Without the last ones the skill would be cast for nothing. */
    @Test
    void handle_shouldRefuse_whileASkillOfThePlayerIsCast() {
        final Skill skill = mock(Skill.class);
        when(skill.getId()).thenReturn(1_177);
        when(player.getKnownSkill(1_177)).thenReturn(skill);
        WorldLoopExtension.runInPass(() -> Casts.waitFor(player, skill, 1_000, () -> {}));

        drop(4);

        assertNothingDropped();
    }

    @Test
    void handle_shouldRefuseTwoOfAnItemThatDoesNotStack() {
        when(arrows.isStackable()).thenReturn(false);

        drop(2);

        refusalLog.verify(() -> RefusalLog.write(eq(player), eq(ImpossibleRequest.DROP_COUNT), any()));
        assertNothingDropped();
    }

    @Test
    void handle_shouldTakeTheItemOffFirst_whenItIsWorn() {
        final Item shield = mock(Item.class);
        when(arrows.isEquipped()).thenReturn(true);
        when(arrows.getLocationSlot()).thenReturn(5);
        when(inventory.unEquipItemInSlotAndRecord(5)).thenReturn(List.of(arrows, shield));

        drop(10);

        verify(arrows).unChargeAllShots();
        verify(shield).unChargeAllShots();
        ground.verify(() -> GroundItems.put(player, arrows, 10, 1, 2, PLACE_Z));
    }

    /** With the setting on; a player never may. */
    @ParameterizedTest(name = "a game master: {0}, the setting: {1}")
    @CsvSource({"true,true,true", "true,false,false", "false,true,false"})
    void handle_shouldLetAGameMasterDropABoundItem(boolean gameMaster, boolean lifted, boolean dropped) {
        restricted.to("bound-items=" + lifted);
        when(player.isGM()).thenReturn(gameMaster);
        when(arrows.isDropable()).thenReturn(false);

        drop(4);

        ground.verify(() -> GroundItems.put(player, arrows, 4, 1, 2, PLACE_Z), times(dropped ? 1 : 0));
    }

    private void assertKept(MessageKey expected) {
        verify(player).tell(expected);
        assertNothingDropped();
    }

    private void assertNothingDropped() {
        ground.verifyNoInteractions();
    }

    private void drop(long count) {
        drop(count, PLACE_Z);
    }

    private void drop(long count, int z) {
        final DropItem command = DropItem.builder()
                .itemHandle(HANDLE)
                .count(count)
                .x(1)
                .y(2)
                .z(z)
                .build();
        WorldLoopExtension.runInPass(() -> new DropItemHandler().handle(player, command));
    }
}
