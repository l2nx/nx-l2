/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.bypass.communityboard;

import static app.l2nx.highfive.scripts.handlers.bypass.communityboard.BoardPackets.page;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.data.holders.CastleTemplate;
import app.l2nx.highfive.data.holders.ClanHallTemplate;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.CastleData;
import app.l2nx.highfive.data.xml.ClanHallData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.residences.AuctionableHall;
import app.l2nx.highfive.handler.CommunityBoardHandler;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.io.File;
import java.io.IOException;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("ServerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class RegionBoardTest {
    private static final int GLUDIO = 0;
    private static final int ADEN = 4;
    private static final int REGIONS = 9;

    private final Player player = mock(Player.class);
    private final MockedStatic<CastleManager> castleManager = mockStatic(CastleManager.class);
    private final MockedStatic<ClanHallTable> hallTable = mockStatic(ClanHallTable.class);
    private final MockedStatic<ClanTable> clanTable = mockStatic(ClanTable.class);
    private File datapackRoot;
    private List<Castle> castles;
    private List<AuctionableHall> halls;

    @BeforeEach
    void readTheDatapack() throws IOException {
        datapackRoot = ServerConfig.DATAPACK_ROOT;
        // The tests run in the datapack folder, the way the server reads its html.
        ServerConfig.DATAPACK_ROOT = new File(".").getCanonicalFile();
        castles = new CastleData() {}.getCastles().stream()
                .map(RegionBoardTest::castle)
                .toList();
        halls = new ClanHallData() {}.getClanHalls().stream()
                .map(RegionBoardTest::hall)
                .toList();

        final CastleManager manager = mock(CastleManager.class);
        when(manager.getCastles()).thenReturn(castles);
        castleManager.when(CastleManager::getInstance).thenReturn(manager);
        final ClanHallTable table = mock(ClanHallTable.class);
        when(table.getAllAuctionableClanHalls()).thenReturn(halls);
        hallTable.when(ClanHallTable::getInstance).thenReturn(table);
        final ClanTable clans = mock(ClanTable.class);
        clanTable.when(ClanTable::getInstance).thenReturn(clans);
    }

    private static Castle castle(CastleTemplate template) {
        final Castle castle = mock(Castle.class);
        when(castle.getName()).thenReturn(template.name());
        when(castle.getSiegeDate()).thenReturn(new GregorianCalendar());
        return castle;
    }

    /** Several towns have a hall of the same name. */
    private static AuctionableHall hall(ClanHallTemplate template) {
        final AuctionableHall hall = mock(AuctionableHall.class);
        when(hall.getId()).thenReturn(template.id());
        when(hall.getName()).thenReturn(template.name() + " " + template.id());
        when(hall.getLocation()).thenReturn(template.location());
        return hall;
    }

    @AfterEach
    void close() {
        clanTable.close();
        hallTable.close();
        castleManager.close();
        ServerConfig.DATAPACK_ROOT = datapackRoot;
    }

    private String open(String command) {
        WorldLoopExtension.runInPass(() -> new RegionBoard().onCommand(command, player));
        return page(player);
    }

    private String remembered() {
        return WorldLoopExtension.callInPass(
                () -> CommunityBoardHandler.getInstance().removeBypass(player));
    }

    @Test
    void onCommand_shouldShowEachClanHallInOneRegion() {
        final List<String> pages = IntStream.range(0, REGIONS)
                .mapToObj(region -> open("_bbsloc;" + region))
                .toList();

        assertThat(halls)
                .isNotEmpty()
                .extracting(AuctionableHall::getName)
                .allSatisfy(hall -> assertThat(pages)
                        .filteredOn(page -> page.contains(">" + hall + "<"))
                        .hasSize(1));
        assertThat(pages.get(GLUDIO)).contains("Gludio", "Crystal Hall 26");
    }

    @ParameterizedTest
    @ValueSource(ints = {7, 15})
    void onCommand_shouldShowTheTaxAsAWholeNumber(int percent) {
        final Castle aden = castles.get(ADEN);
        when(aden.getTaxPercent()).thenReturn(percent);
        when(aden.getTaxRate()).thenReturn(percent / 100.0);

        assertThat(open("_bbsloc")).contains(">" + percent + "%<");
        assertThat(open("_bbsloc;" + ADEN)).contains(">" + percent + "%<");
    }

    @Test
    void onCommand_shouldRememberTheRegionByItsName() {
        open("_bbsloc;" + ADEN);
        WorldLoopExtension.runInPass(() -> new RegionBoard().onCommand("_bbsloc;" + REGIONS, player));

        assertThat(remembered()).isEqualTo("Region> Aden&_bbsloc;" + ADEN);
    }
}
