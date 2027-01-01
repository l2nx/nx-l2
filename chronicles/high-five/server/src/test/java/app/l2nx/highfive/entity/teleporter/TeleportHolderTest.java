/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.teleporter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Named.named;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportType;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.karma.KarmaSettings;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayedClasses;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.rank.Ranks;
import app.l2nx.highfive.siege.CombatFlags;
import app.l2nx.highfive.teleport.TeleportSettings;
import app.l2nx.highfive.util.StatSet;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;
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
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.TELEPORT")
@ResourceLock("GameSettings.KARMA")
class TeleportHolderTest {
    private static final int TOKEN = 13_722;
    private static final int GIRAN = 3;
    private static final int PRICE = 7_600;

    private final HeldItems items = new HeldItems();
    private final Player player = items.player(80, 80, 1_000_000);
    private final PlayedClasses classes = mock(PlayedClasses.class);
    private final Npc gatekeeper = mock(Npc.class, RETURNS_DEEP_STUBS);
    private final CastleManager castles = mock(CastleManager.class, RETURNS_DEEP_STUBS);
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private final MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
    private final ChangedSetting<TeleportSettings> configured =
            ChangedSetting.of(GameSettings.TELEPORT, "free-up-to-level=40", "during-sieges=false");
    private final ChangedSetting<KarmaSettings> withKarma =
            ChangedSetting.of(GameSettings.KARMA, "uses-gatekeepers=false");

    @BeforeEach
    void comeToTheGatekeeper() {
        statics.add(clock);
        itIs(Calendar.WEDNESDAY, 12);
        final MockedStatic<PlayerClasses> bridge = mockStatic(PlayerClasses.class);
        statics.add(bridge);
        bridge.when(() -> PlayerClasses.of(player)).thenReturn(classes);
        final MockedStatic<CastleManager> managers = mockStatic(CastleManager.class);
        statics.add(managers);
        managers.when(CastleManager::getInstance).thenReturn(castles);
        final MockedStatic<HtmCache> pages = mockStatic(HtmCache.class);
        statics.add(pages);
        pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
        when(player.getLevel()).thenReturn(60);
        WorldLoopExtension.runInPass(() -> {
            items.hold(player.getInventory(), items.adena(), 10_000);
            items.hold(player.getInventory(), items.template(TOKEN, "is_stackable", true), 1);
        });
    }

    @AfterEach
    void close() {
        statics.forEach(MockedStatic::close);
        items.close();
        configured.close();
        withKarma.close();
    }

    private void itIs(int dayOfWeek, int hour) {
        final Calendar now = new GregorianCalendar(TimeZone.getTimeZone("UTC"));
        now.set(2_026, Calendar.DECEMBER, 20 + dayOfWeek - Calendar.SUNDAY, hour, 0);
        clock.when(ClockBridge::calendar).thenReturn(now);
    }

    private static TeleportHolder listOf(TeleportType type, int feeId, long feeCount) {
        final TeleportHolder list = new TeleportHolder("test", type);
        list.registerLocation(new StatSet(Map.of(
                "x",
                1,
                "y",
                2,
                "z",
                3,
                "name",
                "Giran",
                "feeId",
                feeId,
                "feeCount",
                feeCount,
                "castleId",
                "" + GIRAN)));
        return list;
    }

    /** @return whether the player has arrived */
    private boolean teleports(TeleportHolder list) {
        return teleports(list, 0);
    }

    private boolean teleports(TeleportHolder list, int place) {
        final boolean answer = WorldLoopExtension.<Boolean>callInPass(() -> list.doTeleport(player, gatekeeper, place));
        final boolean arrived = mockingDetails(player).getInvocations().stream()
                .anyMatch(call -> call.getMethod().getName().equals("teleToLocation"));
        assertThat(answer).as("what the list answers").isEqualTo(arrived);
        return arrived;
    }

    private long count(int itemId) {
        return WorldLoopExtension.<Long>callInPass(() -> player.getInventory().getInventoryItemCount(itemId, -1));
    }

    @ParameterizedTest(name = "level {0}, as a subclass: {1}: {2} adena")
    @CsvSource({"40, false, 0", "41, false, 7600", "40, true, 7600"})
    void teleport_shouldBeFreeForBeginners_butNotForASubclass(int level, boolean subclass, long price) {
        when(player.getLevel()).thenReturn(level);
        when(classes.isSubclassInPlay()).thenReturn(subclass);

        assertThat(teleports(listOf(TeleportType.NORMAL, Inventory.ADENA_ID, PRICE)))
                .isTrue();

        assertThat(count(Inventory.ADENA_ID)).isEqualTo(10_000 - price);
    }

    /** Sunday is 1: from eight in the evening on Monday and on Tuesday the way costs half. */
    @ParameterizedTest(name = "day {0} at {1}: {2} adena")
    @CsvSource({"2, 19, 7600", "2, 20, 3800", "3, 23, 3800", "3, 0, 7600", "4, 20, 7600", "1, 20, 7600"})
    void teleport_shouldCostHalf_onTwoEvenings(int dayOfWeek, int hour, long price) {
        itIs(dayOfWeek, hour);

        assertThat(teleports(listOf(TeleportType.NORMAL, Inventory.ADENA_ID, PRICE)))
                .isTrue();

        assertThat(count(Inventory.ADENA_ID)).isEqualTo(10_000 - price);
    }

    @ParameterizedTest(name = "{0}: item {1}")
    @CsvSource({"NOBLES_ADENA, 57, 10000", "NOBLES_TOKEN, 13722, 1"})
    void teleport_shouldCostANobleTheWholePrice_inTheEveningToo(TeleportType type, int feeId, long fee) {
        WorldLoopExtension.runInPass(() -> Ranks.keep(player, true, false));
        itIs(Calendar.MONDAY, 20);

        assertThat(teleports(listOf(type, feeId, fee))).isTrue();

        assertThat(count(feeId)).isZero();
    }

    @ParameterizedTest(name = "item {0}")
    @CsvSource({"57, 10001", "13722, 2"})
    void teleport_shouldLeaveThePlayerWhereItIs_whenItCannotPay(int feeId, long fee) {
        final long held = count(feeId);

        assertThat(teleports(listOf(TeleportType.OTHER, feeId, fee))).isFalse();

        assertThat(count(feeId)).isEqualTo(held);
    }

    static Stream<Arguments> refusals() {
        return Stream.of(
                refusal(
                        "the player is dead",
                        test -> when(test.player.isAlikeDead()).thenReturn(true)),
                refusal(
                        "the town of the goal is under siege",
                        test -> when(test.castles
                                        .getCastleById(GIRAN)
                                        .getSiege()
                                        .isInProgress())
                                .thenReturn(true)),
                refusal(
                        "the town of the gatekeeper is under siege",
                        test -> when(test.gatekeeper.getCastle().getSiege().isInProgress())
                                .thenReturn(true)),
                refusal(
                        "the player has killed players",
                        test -> WorldLoopExtension.runInPass(() -> Karma.set(test.player, 1))),
                refusal(
                        "the player carries a flag",
                        test -> WorldLoopExtension.runInPass(() -> CombatFlags.take(test.player))));
    }

    private static Arguments refusal(String name, Consumer<TeleportHolderTest> given) {
        return arguments(named(name, given));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusals")
    void teleport_shouldTakeNothing_whenItIsRefused(Consumer<TeleportHolderTest> given) {
        given.accept(this);

        assertThat(teleports(listOf(TeleportType.NORMAL, Inventory.ADENA_ID, PRICE)))
                .isFalse();

        assertThat(count(Inventory.ADENA_ID)).isEqualTo(10_000);
    }

    @ParameterizedTest(name = "place {0}")
    @ValueSource(ints = {-1, 1})
    void teleport_shouldTakeNothing_whenTheListDoesNotHaveThePlace(int place) {
        assertThat(teleports(listOf(TeleportType.NORMAL, Inventory.ADENA_ID, PRICE), place))
                .isFalse();

        assertThat(count(Inventory.ADENA_ID)).isEqualTo(10_000);
    }

    @Test
    void teleport_shouldRefuseTheWaysOfNobles_toEverybodyElse() {
        assertThat(teleports(listOf(TeleportType.NOBLES_ADENA, Inventory.ADENA_ID, 1_000)))
                .isFalse();

        assertThat(count(Inventory.ADENA_ID)).isEqualTo(10_000);
        verify(player, never()).tell(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
        verify(castles, never()).getCastleById(anyInt());
    }
}
