/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.ManorManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.manor.CastleManorManager;
import app.l2nx.highfive.manor.ManorSettings;
import app.l2nx.highfive.manor.view.CropBuyersShown;
import app.l2nx.highfive.manor.view.CropProcurementShown;
import app.l2nx.highfive.manor.view.CropsToSellShown;
import app.l2nx.highfive.manor.view.ManorBasicsShown;
import app.l2nx.highfive.manor.view.SeedProductionShown;
import app.l2nx.highfive.manor.view.SeedsForSaleShown;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcManorBypass;
import app.l2nx.highfive.mechanics.siege.manor.CropProcure;
import app.l2nx.highfive.mechanics.siege.manor.Seed;
import app.l2nx.highfive.mechanics.siege.manor.SeedProduction;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.shop.ShopTerms;
import app.l2nx.highfive.shop.Shops;
import app.l2nx.highfive.util.StatSet;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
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
@ResourceLock("GameSettings.MANOR")
class ManorManagerTest {
    private static final int MANAGER_OF_GIRAN = 35187;
    private static final int GIRAN = 3;
    private static final int OREN = 4;
    private static final int OF_THE_NPC = -1;
    private static final int CROP = 5_073;

    private final CastleManorManager manor = mock(CastleManorManager.class);
    private final Shops shops = mock(Shops.class);
    private final Merchant manager = mock(Merchant.class);
    private final Clan clan = mock(Clan.class);
    private final ChangedSetting<ManorSettings> settings = ChangedSetting.of(GameSettings.MANOR, new String[0]);
    private final MockedStatic<CastleManorManager> manors = mockStatic(CastleManorManager.class);
    private final MockedStatic<CastleManager> castles = mockStatic(CastleManager.class);
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void visitTheManagerOfGiran() {
        manors.when(CastleManorManager::getInstance).thenReturn(manor);
        castles.when(CastleManager::getInstance).thenReturn(mock(CastleManager.class));
        plantDifferentlyInEachCastleAndPeriod();

        play = new ScriptPlay(new ManorManager(manor, shops));
        player = play.player();
        when(player.getClan()).thenReturn(clan);
        final NpcTemplate template = play.npc(MANAGER_OF_GIRAN).getTemplate();
        template.setParameters(new StatSet(Map.of("manor_id", GIRAN)));
        when(manager.getId()).thenReturn(MANAGER_OF_GIRAN);
        when(manager.getTemplate()).thenReturn(template);
    }

    private void plantDifferentlyInEachCastleAndPeriod() {
        final Seed seed = mock(Seed.class);
        when(manor.getSeed(anyInt())).thenReturn(seed);
        when(manor.getSeedByCrop(anyInt())).thenReturn(seed);
        when(manor.getCrops()).thenReturn(List.of(seed));
        when(manor.isManorApproved()).thenReturn(true);
        when(manor.getSeedProduction(anyInt(), anyBoolean()))
                .thenAnswer(call -> List.of(
                        new SeedProduction(1, amountFor(call.getArgument(0), call.getArgument(1)), 100, 1_000)));
        when(manor.getCropProcure(anyInt(), anyBoolean()))
                .thenAnswer(call -> List.of(
                        new CropProcure(CROP, amountFor(call.getArgument(0), call.getArgument(1)), 1, 1_000, 100)));
    }

    private static long amountFor(int castle, boolean nextPeriod) {
        return castle * 10L + (nextPeriod ? 1 : 0);
    }

    @AfterEach
    void close() {
        play.close();
        castles.close();
        manors.close();
        settings.close();
    }

    @ParameterizedTest(name = "leads a clan: {0}, its castle: {1}, game master: {2}")
    @CsvSource({
        "true, 3, false, manager-lord.htm",
        "false, 3, false, manager.htm",
        "true, 4, false, manager.htm",
        "true, 3, true, manager.htm"
    })
    void firstTalk_shouldKnowTheLordOfTheCastle(boolean leads, int castle, boolean gameMaster, String page) {
        when(player.isClanLeader()).thenReturn(leads);
        when(clan.getCastleId()).thenReturn(castle);
        when(player.isGM()).thenReturn(gameMaster);

        play.firstTalk(player, manager);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void firstTalk_shouldHaveNothingToSay_whileTheManorIsOff() {
        settings.to("enabled=false");

        play.firstTalk(player, play.npc(MANAGER_OF_GIRAN));

        assertThat(play.pagesOf(player)).containsExactly("npcdefault.htm");
    }

    @ParameterizedTest
    @ValueSource(strings = {"manager-help-01.htm", "manager-help-02.htm", "manager-help-03.htm"})
    void help_shouldOpenItsPage(String page) {
        play.click(player, manager, page);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    static Stream<Arguments> windows() {
        return Stream.of(
                window("seeds of its own", 1, OF_THE_NPC, false, player -> SeedsForSaleShown.of(player, GIRAN)),
                window("seeds of its own by name", 1, GIRAN, false, player -> SeedsForSaleShown.of(player, GIRAN)),
                window("crops to sell", 2, OF_THE_NPC, false, player -> CropsToSellShown.of(player, GIRAN)),
                window("crops to sell elsewhere", 2, OREN, false, player -> CropsToSellShown.of(player, OREN)),
                window("seeds now", 3, OF_THE_NPC, false, _ -> SeedProductionShown.of(GIRAN, false, false)),
                window("seeds next elsewhere", 3, OREN, true, _ -> SeedProductionShown.of(OREN, true, false)),
                window("crops now", 4, OF_THE_NPC, false, _ -> CropProcurementShown.of(GIRAN, false, false)),
                window("crops next elsewhere", 4, OREN, true, _ -> CropProcurementShown.of(OREN, true, false)),
                window("basics", 5, OF_THE_NPC, false, _ -> ManorBasicsShown.of(false)),
                window("buyers of a crop", 9, CROP, false, _ -> CropBuyersShown.of(CROP)));
    }

    private static Arguments window(
            String name, int number, int target, boolean nextPeriod, Function<Player, ViewEvent> expected) {
        return argumentSet(name, number, target, nextPeriod, expected);
    }

    @ParameterizedTest
    @MethodSource("windows")
    void menu_shouldShowTheChosenWindow(
            int number, int target, boolean nextPeriod, Function<Player, ViewEvent> expected) {
        choose(number, target, nextPeriod);

        final ViewEvent window = WorldLoopExtension.callInPass(() -> expected.apply(player));
        verify(player).tell(window);
    }

    @Test
    void menu_shouldNameItsOwnManor_whenAskedForTheSeedsOfAnother() {
        choose(1, OREN, false);

        verify(player)
                .tell(MessageShown.builder(MessageKey.HERE_YOU_CAN_BUY_ONLY_SEEDS_OF_S1_MANOR)
                        .residence(GIRAN)
                        .build());
        verify(player, never()).tell(any(SeedsForSaleShown.class));
    }

    @Test
    void menu_shouldOpenTheShopWithHarvesters() {
        choose(6, OF_THE_NPC, false);

        verify(shops).open(manager, player, 335_187, ShopTerms.MERCHANT);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 7, 8, 10})
    void menu_shouldDoNothing_forANumberItDoesNotKnow(int number) {
        choose(number, OF_THE_NPC, false);

        assertNothingShown();
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5, 6, 9})
    void menu_shouldOnlyTellOfTheMaintenance_whileItLasts(int number) {
        when(manor.isUnderMaintenance()).thenReturn(true);

        choose(number, OF_THE_NPC, false);

        verify(player).tell(MessageKey.THE_MANOR_SYSTEM_IS_CURRENTLY_UNDER_MAINTENANCE);
        assertNothingShown();
    }

    private void assertNothingShown() {
        verify(player, never()).tell(any(ViewEvent.class));
        verifyNoInteractions(shops);
    }

    private void choose(int number, int target, boolean nextPeriod) {
        final OnNpcManorBypass chosen = OnNpcManorBypass.builder()
                .player(player)
                .target(manager)
                .request(number)
                .manorId(target)
                .nextPeriod(nextPeriod)
                .build();
        WorldLoopExtension.runInPass(() -> manager.getTemplate()
                .getListeners(EventType.ON_NPC_MANOR_BYPASS)
                .forEach(listener -> listener.executeEvent(chosen, null)));
        // Fails when the handler has failed.
        play.pass(Duration.ZERO);
    }
}
