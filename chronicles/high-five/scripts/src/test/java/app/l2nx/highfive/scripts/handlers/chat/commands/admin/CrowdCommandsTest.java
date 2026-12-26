/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.character.view.PcCafePointsShown;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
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
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.mockito.verification.VerificationMode;

/** Thousands may be meant by one command: while the world is busy nobody is touched, and then each in their turn. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class CrowdCommandsTest {
    private static final int POTION = 1_060;

    private final Player admin = mock(Player.class);
    private final List<Player> crowd = List.of(player("Ann"), player("Bob"));
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private final MockedStatic<World> world = bridge(World.class);
    private final MockedStatic<ItemTransfers> gifts = bridge(ItemTransfers.class);
    private final MockedStatic<Doors> doors = bridge(Doors.class);

    @BeforeEach
    void everybodyStandsAroundTheAdmin() {
        world.when(World::getPlayers).thenReturn(crowd);
        world.when(() -> World.getPlayer("Ann")).thenReturn(crowd.getFirst());
        world.when(() -> World.getVisibleObjectsInRange(any(), any(), anyInt())).thenReturn(crowd);
        world.when(() -> World.forEachVisibleObject(any(), any(), any())).then(call -> {
            crowd.forEach(call.<Consumer<Player>>getArgument(2));
            return null;
        });
        final Clan clan = mock(Clan.class);
        when(clan.getOnlineMembers(0)).thenReturn(crowd);
        when(crowd.getFirst().getClan()).thenReturn(clan);
        when(admin.getTarget()).thenReturn(crowd.getFirst());
        final HtmCache pages = mock(HtmCache.class);
        when(pages.getHtm(any(), anyString())).thenReturn("");
        bridge(HtmCache.class).when(HtmCache::getInstance).thenReturn(pages);
        final ItemTemplate potion = mock(ItemTemplate.class);
        when(potion.getId()).thenReturn(POTION);
        when(potion.isStackable()).thenReturn(true);
        final ItemData items = mock(ItemData.class);
        when(items.getTemplate(POTION)).thenReturn(potion);
        bridge(ItemData.class).when(ItemData::getInstance).thenReturn(items);
        bridge(Health.class);
    }

    @AfterEach
    void unbind() {
        bridges.forEach(MockedStatic::close);
    }

    private <T> MockedStatic<T> bridge(Class<T> type) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridges.add(bridge);
        return bridge;
    }

    private static Player player(String name) {
        final Player player = mock(Player.class);
        when(player.getName()).thenReturn(name);
        when(player.isPlayer()).thenReturn(true);
        when(player.asPlayer()).thenReturn(player);
        when(player.asCreature()).thenReturn(player);
        when(player.isOnline()).thenReturn(true);
        when(player.isOnlineInt()).thenReturn(1);
        when(player.getClient()).thenReturn(mock(GameClient.class));
        when(player.getInventory()).thenReturn(mock(PlayerInventory.class));
        return player;
    }

    static Stream<Arguments> commands() {
        return Stream.of(
                command(
                        new AdminPcCafePoints(),
                        "admin_pccafepoints rewardOnline 5",
                        (player, times) -> verify(player, times).tell(any(PcCafePointsShown.class))),
                command(
                        new AdminPcCafePoints(),
                        "admin_pccafepoints rewardOnline 5 500",
                        (player, times) -> verify(player, times).tell(any(PcCafePointsShown.class))),
                command(
                        new AdminBuffs(),
                        "admin_areacancel 500",
                        (player, times) -> verify(player, times).stopAllEffects()),
                command(
                        new AdminEffects(),
                        "admin_para_all",
                        (player, times) -> verify(player, times).setParalyzed(true)),
                command(
                        new AdminEffects(),
                        "admin_unpara_all",
                        (player, times) -> verify(player, times).setParalyzed(false)),
                command(
                        new AdminEffects(),
                        "admin_clearteams",
                        (player, times) -> verify(player, times).broadcastUserInfo()),
                command(
                        new AdminEffects(),
                        "admin_setteam_close blue 500",
                        (player, times) -> verify(player, times).broadcastUserInfo()),
                command(
                        new AdminHeal(),
                        "admin_heal 500",
                        (player, times) -> verify(player, times).updateUserInfo()),
                command(
                        new AdminKill(),
                        "admin_kill 500",
                        (player, times) -> verify(player, times).reduceCurrentHp(anyDouble(), any(), any())),
                command(
                        new AdminMenu(),
                        "admin_recall_clan_menu Ann",
                        (player, times) -> verify(player, times).teleToLocation(any(), eq(true))));
    }

    private static Arguments command(
            IAdminCommandHandler handler, String command, BiConsumer<Player, VerificationMode> touched) {
        return Arguments.of(command, handler, touched);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("commands")
    void command_shouldTouchEachInTheirTurn(
            String command, IAdminCommandHandler handler, BiConsumer<Player, VerificationMode> touched) {
        try (BusyMassWork busy = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> handler.onCommand(command, admin));
            crowd.forEach(player -> touched.accept(player, never()));
            busy.end();
        }

        crowd.forEach(player -> touched.accept(player, atLeastOnce()));
    }

    @Test
    void resurrection_shouldRaiseEachInTheirTurn() {
        crowd.forEach(player -> when(player.isDead()).thenReturn(true));

        try (BusyMassWork busy = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> new AdminRes().onCommand("admin_res 500", admin));
            crowd.forEach(player -> verify(player, never()).doRevive());
            busy.end();
        }

        crowd.forEach(player -> verify(player).doRevive());
    }

    /** Who has left by their turn gets nothing, and the game master hears the number at the end. */
    @Test
    void gift_shouldGoToThoseWhoAreStillThere() {
        try (BusyMassWork busy = new BusyMassWork()) {
            WorldLoopExtension.runInPass(
                    () -> new AdminCreateItem().onCommand("admin_give_item_to_all " + POTION + " 5", admin));
            gifts.verifyNoInteractions();
            when(crowd.getLast().isOnline()).thenReturn(false);
            busy.end();
        }

        gifts.verify(() -> ItemTransfers.give(any(), eq(crowd.getFirst()), eq(POTION), eq(5L), eq(admin)));
        gifts.verify(() -> ItemTransfers.give(any(), eq(crowd.getLast()), anyInt(), anyLong(), any()), never());
    }

    @Test
    void doors_shouldOpenOneByOne() {
        final Door gate = mock(Door.class);
        final DoorData all = mock(DoorData.class);
        when(all.getDoors()).thenReturn(List.of(gate));
        bridge(DoorData.class).when(DoorData::getInstance).thenReturn(all);
        bridge(CastleManager.class).when(CastleManager::getInstance).thenReturn(mock(CastleManager.class));

        try (BusyMassWork busy = new BusyMassWork()) {
            WorldLoopExtension.runInPass(() -> new AdminDoorControl().onCommand("admin_openall", admin));
            doors.verifyNoInteractions();
            busy.end();
        }

        doors.verify(() -> Doors.open(gate));
    }
}
