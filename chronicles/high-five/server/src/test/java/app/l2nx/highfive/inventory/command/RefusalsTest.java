/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.autoshot.AutoShots;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.enchant.EnchantWindows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.entity.item.enums.BodyPart;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.ActionType;
import app.l2nx.highfive.entity.item.type.EtcItemType;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.loot.GroundItems;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.mount.Riders;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.npcservice.RefusalLog;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.siege.CombatFlags;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

/** The client waits for an answer to what it sent: a refusal without one leaves the player standing. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("GeneralConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class RefusalsTest {
    private static final int HANDLE = 7;
    private static final int ITEM_ID = 17;
    private static final Set<String> ANSWERS = Set.of("tell", "sendMessage");

    private final Player player = mock(Player.class);
    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private final FloodProtectors limits = mock(FloodProtectors.class);
    private final Item item = mock(Item.class);
    private final EtcItem template = mock(EtcItem.class);
    private final MockedStatic<Exchanges> exchanges = mockStatic(Exchanges.class);
    private final MockedStatic<PrivateStores> stores = mockStatic(PrivateStores.class);
    private final MockedStatic<EnchantWindows> windows = mockStatic(EnchantWindows.class);
    private final MockedStatic<Angling> angling = mockStatic(Angling.class);
    private final MockedStatic<Cooldowns> cooldowns = mockStatic(Cooldowns.class);
    private final MockedStatic<RefusalLog> refusalLog = mockStatic(RefusalLog.class);
    // Lays nothing down, as when the item is gone at the last moment.
    private final MockedStatic<GroundItems> ground = mockStatic(GroundItems.class);
    private final MockedStatic<CursedWeaponsManager> cursed = mockStatic(CursedWeaponsManager.class);
    private final MockedStatic<FortSiegeManager> fortSieges = mockStatic(FortSiegeManager.class);
    private final FortSiegeManager forts = mock(FortSiegeManager.class);
    private final boolean discarding = GeneralConfig.ALLOW_DISCARDITEM;

    /** Everything is allowed, so that the one refusal of a case is what stops the command. */
    @BeforeEach
    void setUp() {
        GeneralConfig.ALLOW_DISCARDITEM = true;
        cursed.when(CursedWeaponsManager::getInstance).thenReturn(mock(CursedWeaponsManager.class));
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(limits.admits(any())).thenReturn(true);
        when(limits.admits(PacketLimit.DROP_ITEM)).thenReturn(true);
        when(limits.admits(PacketLimit.USE_ITEM)).thenReturn(true);
        when(limits.admits(PacketLimit.TRANSACTION)).thenReturn(true);
        final AccessLevel access = mock(AccessLevel.class);
        when(access.allowTransaction()).thenReturn(true);
        when(player.getClient()).thenReturn(client);
        when(player.getAccessLevel()).thenReturn(access);
        when(player.getInventory()).thenReturn(inventory);
        when(player.validateItemManipulation(HANDLE, ItemProcessType.DROP)).thenReturn(true);
        when(player.isInsideRadius2D(anyInt(), anyInt(), anyInt(), anyInt())).thenReturn(true);
        when(inventory.getItemByObjectId(HANDLE)).thenReturn(item);
        when(inventory.getItemByItemId(ITEM_ID)).thenReturn(item);
        when(inventory.getPaperdollItemByBodyPart(any())).thenReturn(item);
        when(inventory.canManipulateWithItemId(ITEM_ID)).thenReturn(true);
        when(item.getId()).thenReturn(ITEM_ID);
        when(item.getObjectId()).thenReturn(HANDLE);
        when(item.getCount()).thenReturn(10L);
        when(item.isStackable()).thenReturn(true);
        when(item.isDropable()).thenReturn(true);
        when(item.isDestroyable()).thenReturn(true);
        when(item.getTemplate()).thenReturn(template);
        when(item.getWeaponItem()).thenReturn(mock(Weapon.class));
        when(template.getDefaultAction()).thenReturn(ActionType.SOULSHOT);
        when(template.checkCondition(any(), any(), anyBoolean())).thenReturn(true);
        fortSieges.when(FortSiegeManager::getInstance).thenReturn(forts);
    }

    @AfterEach
    void releaseStatics() {
        GeneralConfig.ALLOW_DISCARDITEM = discarding;
        List.of(exchanges, stores, windows, angling, cooldowns, refusalLog, ground, cursed, fortSieges)
                .forEach(MockedStatic::close);
    }

    static Stream<Named<Consumer<RefusalsTest>>> list() {
        return Stream.of(
                refusal(
                        "the inventory is disabled",
                        it -> when(it.player.isInventoryDisabled()).thenReturn(true)),
                refusal(
                        "too often",
                        it -> when(it.limits.admits(PacketLimit.INVENTORY)).thenReturn(false)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("list")
    void list_shouldAnswer(Consumer<RefusalsTest> refusal) {
        assertAnswered(refusal, () -> new ShowInventoryHandler().handle(player, new ShowInventory()));
    }

    static Stream<Named<Consumer<RefusalsTest>>> takeOff() {
        return Stream.of(
                refusal(
                        "nothing worn",
                        it -> when(it.inventory.getPaperdollItemByBodyPart(any()))
                                .thenReturn(null)),
                refusal("in a cast", it -> when(it.player.isCastingNow()).thenReturn(true)),
                refusal("arrows", _ -> {}),
                refusal("a combat flag", it -> {
                    when(it.item.isWeapon()).thenReturn(true);
                    WorldLoopExtension.runInPass(() -> CombatFlags.take(it.player));
                }),
                refusal("paralysed", it -> when(it.player.isParalyzed()).thenReturn(true)),
                refusal(
                        "blocked",
                        it -> when(it.inventory.canManipulateWithItemId(ITEM_ID))
                                .thenReturn(false)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("takeOff")
    void takeOff_shouldAnswer(Consumer<RefusalsTest> refusal) {
        assertAnswered(refusal, () -> new TakeOffItemHandler().handle(player, new TakeOffItem(BodyPart.L_HAND)));
    }

    static Stream<Named<Consumer<RefusalsTest>>> either() {
        return Stream.of(
                refusal(
                        "no such item",
                        it -> when(it.inventory.getItemByObjectId(HANDLE)).thenReturn(null)),
                refusal(
                        "in an exchange",
                        it -> it.exchanges
                                .when(() -> Exchanges.isOpen(it.player))
                                .thenReturn(true)),
                refusal(
                        "in a store",
                        it -> it.stores
                                .when(() -> PrivateStores.isOpen(it.player))
                                .thenReturn(true)),
                refusal("not a stack", it -> when(it.item.isStackable()).thenReturn(false)),
                refusal(
                        "blocked",
                        it -> when(it.inventory.canManipulateWithItemId(ITEM_ID))
                                .thenReturn(false)),
                refusal(
                        "gone at the last moment",
                        it -> when(it.inventory.getItemByObjectId(HANDLE))
                                .thenReturn(it.item)
                                .thenReturn(null)));
    }

    static Stream<Named<Consumer<RefusalsTest>>> destroy() {
        return Stream.concat(
                either(),
                Stream.of(
                        refusal(
                                "too fast",
                                it -> when(it.limits.admits(PacketLimit.TRANSACTION))
                                        .thenReturn(false)),
                        refusal(
                                "in an enchant window",
                                it -> it.windows
                                        .when(() -> EnchantWindows.holds(it.player, HANDLE))
                                        .thenReturn(true)),
                        refusal(
                                "indestructible",
                                it -> when(it.item.isDestroyable()).thenReturn(false)),
                        refusal("its pet is out", it -> {
                            when(it.template.isPetItem()).thenReturn(true);
                            WorldLoopExtension.runInPass(() -> Riders.onAStrider(it.player, 12_526, HANDLE));
                        })));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("destroy")
    void destroy_shouldAnswer(Consumer<RefusalsTest> refusal) {
        assertAnswered(refusal, () -> new DestroyItemHandler().handle(player, new DestroyItem(HANDLE, 2)));
    }

    static Stream<Named<Consumer<RefusalsTest>>> drop() {
        return Stream.concat(
                either(),
                Stream.of(
                        refusal("dead", it -> when(it.player.isDead()).thenReturn(true)),
                        refusal(
                                "too fast",
                                it -> when(it.limits.admits(PacketLimit.DROP_ITEM))
                                        .thenReturn(false)),
                        refusal(
                                "a quest item",
                                it -> when(it.item.isQuestItem()).thenReturn(true)),
                        refusal(
                                "of the quest type",
                                it -> when(it.template.getType2()).thenReturn(ItemTemplate.TYPE2_QUEST)),
                        refusal("fewer there", it -> when(it.item.getCount()).thenReturn(1L)),
                        refusal(
                                "fishing",
                                it -> it.angling
                                        .when(() -> Angling.isFishing(it.player))
                                        .thenReturn(true)),
                        refusal("flying", it -> when(it.player.isFlying()).thenReturn(true)),
                        refusal("too far", it -> when(it.player.getZ()).thenReturn(1_000))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("drop")
    void drop_shouldAnswer(Consumer<RefusalsTest> refusal) {
        final DropItem command = DropItem.builder().itemHandle(HANDLE).count(2).build();
        assertAnswered(refusal, () -> new DropItemHandler().handle(player, command));
    }

    static Stream<Named<Consumer<RefusalsTest>>> autoShots() {
        return Stream.of(
                refusal("dead", it -> when(it.player.isDead()).thenReturn(true)),
                refusal(
                        "in a store",
                        it -> it.stores
                                .when(() -> PrivateStores.isOpen(it.player))
                                .thenReturn(true)),
                refusal(
                        "none left",
                        it -> when(it.inventory.getItemByItemId(ITEM_ID)).thenReturn(null)),
                refusal(
                        "blocked",
                        it -> when(it.inventory.canManipulateWithItemId(ITEM_ID))
                                .thenReturn(false)),
                refusal("no shot", it -> when(it.template.getDefaultAction()).thenReturn(ActionType.NONE)),
                refusal(
                        "no summon",
                        it -> when(it.template.getDefaultAction()).thenReturn(ActionType.SUMMON_SOULSHOT)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("autoShots")
    void autoShots_shouldAnswer(Consumer<RefusalsTest> refusal) {
        assertAnswered(refusal, () -> new SwitchAutoShotsHandler().handle(player, new SwitchAutoShots(ITEM_ID, true)));
    }

    static Stream<Named<Consumer<RefusalsTest>>> use() {
        return Stream.of(
                refusal(
                        "too fast",
                        it -> when(it.limits.admits(PacketLimit.USE_ITEM)).thenReturn(false)),
                refusal(
                        "in jail",
                        it -> when(it.player.isInsideZone(ZoneId.JAIL)).thenReturn(true)),
                refusal(
                        "no such item",
                        it -> when(it.inventory.getItemByObjectId(HANDLE)).thenReturn(null)),
                refusal(
                        "in an exchange",
                        it -> it.exchanges
                                .when(() -> Exchanges.isOpen(it.player))
                                .thenReturn(true)),
                refusal(
                        "in a store",
                        it -> it.stores
                                .when(() -> PrivateStores.isOpen(it.player))
                                .thenReturn(true)),
                refusal("a quest item", it -> when(it.template.getType2()).thenReturn(ItemTemplate.TYPE2_QUEST)),
                refusal("paralysed", it -> when(it.player.isParalyzed()).thenReturn(true)),
                refusal(
                        "blocked",
                        it -> when(it.inventory.canManipulateWithItemId(ITEM_ID))
                                .thenReturn(false)),
                refusal(
                        "a condition without a message",
                        it -> when(it.template.checkCondition(any(), any(), anyBoolean()))
                                .thenReturn(false)),
                refusal(
                        "fishing",
                        it -> it.angling
                                .when(() -> Angling.isFishing(it.player))
                                .thenReturn(true)),
                refusal("not ready again", it -> {
                    when(it.item.getReuseDelay()).thenReturn(5_000);
                    it.cooldowns
                            .when(() -> Cooldowns.leftMillis(it.player, it.item))
                            .thenReturn(4_000L);
                }),
                refusal("nothing it is for", _ -> {}),
                refusal("to put on in a cast", it -> {
                    when(it.item.isEquipable()).thenReturn(true);
                    when(it.player.isCastingNow()).thenReturn(true);
                }),
                refusal("a combat flag to put on", it -> {
                    when(it.item.isEquipable()).thenReturn(true);
                    when(it.forts.isCombat(ITEM_ID)).thenReturn(true);
                }),
                refusal("to put on while holding a combat flag", it -> {
                    when(it.item.isEquipable()).thenReturn(true);
                    WorldLoopExtension.runInPass(() -> CombatFlags.take(it.player));
                }),
                refusal("a weapon while riding", it -> {
                    when(it.item.isEquipable()).thenReturn(true);
                    when(it.template.getBodyPart()).thenReturn(BodyPart.R_HAND);
                    when(it.player.isMounted()).thenReturn(true);
                }),
                refusal("a lure on the hook already", it -> {
                    final Weapon rod = mock(Weapon.class);
                    when(rod.getItemType()).thenReturn(WeaponType.FISHINGROD);
                    when(it.player.getActiveWeaponItem()).thenReturn(rod);
                    when(it.item.getItemType()).thenReturn(EtcItemType.LURE);
                    when(it.item.isEquipped()).thenReturn(true);
                }));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("use")
    void use_shouldAnswer(Consumer<RefusalsTest> refusal) {
        assertAnswered(refusal, () -> new UseItemHandler().handle(player, new UseItem(HANDLE, false)));
        verify(player, never()).useEquippableItem(any(), anyBoolean());
    }

    private static Named<Consumer<RefusalsTest>> refusal(String name, Consumer<RefusalsTest> setUp) {
        return Named.of(name, setUp);
    }

    private void assertAnswered(Consumer<RefusalsTest> refusal, Runnable command) {
        refusal.accept(this);
        Mockito.clearInvocations(player);

        WorldLoopExtension.runInPass(command);

        assertThat(mockingDetails(player).getInvocations())
                .extracting(call -> call.getMethod().getName())
                .containsAnyElementsOf(ANSWERS);
        assertThat(WorldLoopExtension.<Integer>callInPass(
                        () -> AutoShots.of(player).size()))
                .isZero();
    }
}
