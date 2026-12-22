/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.ai.others.CastleBlacksmith.CastleBlacksmith;
import app.l2nx.highfive.scripts.ai.others.CastleCourtMagician.CastleCourtMagician;
import app.l2nx.highfive.scripts.ai.others.SupportUnitCaptain.SupportUnitCaptain;
import app.l2nx.highfive.shop.Multisells;
import app.l2nx.highfive.shop.ShopTerms;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

/** A link that opened a list by itself would ask nobody whether the player still belongs to the castle or the fortress. */
@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class ResidenceMultisellsTest {
    private static final Path PAGES = Path.of("../datapack/data/scripts/ai/others");
    private static final Pattern LINK = Pattern.compile("bypass (?:-h )?(\\S+) (\\S+ )?((?:exc_)?multisell) (\\d+)");
    private static final int CLAN_ID = 268_439_090;

    static Stream<Arguments> pages() {
        return Stream.of(
                Arguments.of(CastleBlacksmith.class, ShopTerms.CASTLE_BLACKSMITH, 9),
                Arguments.of(CastleCourtMagician.class, ShopTerms.COURT_MAGICIAN, 4),
                Arguments.of(SupportUnitCaptain.class, ShopTerms.SUPPORT_UNIT_CAPTAIN, 4));
    }

    @ParameterizedTest(name = "{1}")
    @MethodSource("pages")
    void everyListOfAPage_shouldBeOpenedByTheScript_withItsTerms(
            Class<? extends Script> type, ShopTerms terms, int links) throws IOException {
        final Script script = mock(type, CALLS_REAL_METHODS);
        final Npc npc = npcOfTheClan();
        final Player member = memberOf(CLAN_ID);
        final Player stranger = memberOf(CLAN_ID + 1);
        final List<MatchResult> found = linksOf(type.getSimpleName());
        assertThat(found).hasSize(links);

        for (MatchResult link : found) {
            assertThat(link.group(1)).isEqualTo("Script");
            assertThat(link.group(2).trim()).isEqualTo(type.getSimpleName());
            final String event = link.group(3) + " " + link.group(4);
            final int list = Integer.parseInt(link.group(4));
            final Multisells multisells = mock(Multisells.class);
            try (MockedStatic<Multisells> statics = mockStatic(Multisells.class)) {
                statics.when(Multisells::getInstance).thenReturn(multisells);
                WorldLoopExtension.runInPass(() -> script.onEvent(event, npc, member));
            }

            verify(multisells).open(npc, member, list, link.group(3).startsWith("exc"), terms);
        }
        assertThat(WorldLoopExtension.<String>callInPass(() -> script.onFirstTalk(npc, stranger)))
                .isNotEqualTo(WorldLoopExtension.<String>callInPass(() -> script.onFirstTalk(npc, member)));
    }

    private static List<MatchResult> linksOf(String script) throws IOException {
        try (Stream<Path> pages = Files.list(PAGES.resolve(script))) {
            return pages.filter(page -> page.toString().endsWith(".html"))
                    .flatMap(page -> LINK.matcher(read(page)).results())
                    .toList();
        }
    }

    private static String read(Path page) {
        try {
            return Files.readString(page);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Npc npcOfTheClan() {
        final Castle castle = mock(Castle.class);
        when(castle.getOwnerId()).thenReturn(CLAN_ID);
        final Npc npc = mock(Npc.class);
        when(npc.getCastle()).thenReturn(castle);
        final Clan owners = mock(Clan.class);
        when(owners.getId()).thenReturn(CLAN_ID);
        final Fort fort = mock(Fort.class);
        when(fort.getOwnerClan()).thenReturn(owners);
        when(npc.getFort()).thenReturn(fort);
        return npc;
    }

    private static Player memberOf(int clanId) {
        final Player player = mock(Player.class);
        when(player.getClan()).thenReturn(mock(Clan.class));
        when(player.getClanId()).thenReturn(clanId);
        when(player.hasAccess(any())).thenReturn(true);
        return player;
    }
}
