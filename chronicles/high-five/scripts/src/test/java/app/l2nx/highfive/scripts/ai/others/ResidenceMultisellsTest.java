/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.others.CastleBlacksmith.CastleBlacksmith;
import app.l2nx.highfive.scripts.ai.others.CastleCourtMagician.CastleCourtMagician;
import app.l2nx.highfive.scripts.ai.others.SupportUnitCaptain.SupportUnitCaptain;
import app.l2nx.highfive.shop.Multisells;
import app.l2nx.highfive.shop.ShopTerms;
import app.l2nx.highfive.skill.SkillLearning;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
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
    private static final int COURT_MAGICIAN_OF_GLUDIO = 35648;

    static Stream<Arguments> castles() {
        return Stream.of(
                Arguments.of(CastleBlacksmith.class, ShopTerms.CASTLE_BLACKSMITH, 9),
                Arguments.of(CastleCourtMagician.class, ShopTerms.COURT_MAGICIAN, 4));
    }

    @ParameterizedTest(name = "{1}")
    @MethodSource("castles")
    void everyListOfAPage_shouldBeOpenedByTheScript_withItsTerms(Class<?> type, ShopTerms terms, int links)
            throws IOException {
        final List<ListLink> found = linksOf(type.getSimpleName());
        assertThat(found).hasSize(links);
        final Multisells multisells = mock(Multisells.class);
        when(multisells.open(any(), any(), anyInt(), anyBoolean(), any())).thenReturn(true);

        try (ScriptPlay play = new ScriptPlay(scriptOf(type, multisells))) {
            final Player member = play.player();
            belongTo(member, CLAN_ID);
            final Player stranger = play.player();
            belongTo(stranger, CLAN_ID + 1);

            for (ListLink link : found) {
                final Npc npc = play.npc(npcOf(link.page()));
                ownByTheClan(npc);

                play.click(member, npc, link.event());

                verify(multisells).open(npc, member, link.list(), link.onlyOwnItems(), terms);
            }

            final Npc npc = play.npc(npcOf(found.getFirst().page()));
            ownByTheClan(npc);
            play.firstTalk(member, npc);
            play.firstTalk(stranger, npc);
            assertThat(play.pagesOf(stranger)).hasSize(1).isNotEqualTo(play.pagesOf(member));
        }
    }

    private static Script scriptOf(Class<?> type, Multisells multisells) {
        return type == CastleBlacksmith.class
                ? new CastleBlacksmith(multisells)
                : new CastleCourtMagician(
                        mock(Items.class),
                        multisells,
                        mock(SkillLearning.class),
                        mock(Casting.class),
                        mock(Movements.class));
    }

    /** The pages of the blacksmiths begin with their id, the court magicians share theirs. */
    private static int npcOf(String page) {
        return page.startsWith("courtmagician") ? COURT_MAGICIAN_OF_GLUDIO : Integer.parseInt(page.split("-")[0]);
    }

    @Test
    void everyListOfTheSupportUnitCaptain_shouldBeOpenedByTheScript_withItsTerms() throws IOException {
        final SupportUnitCaptain script = mock(SupportUnitCaptain.class, CALLS_REAL_METHODS);
        final Npc npc = mock(Npc.class);
        ownByTheClan(npc);
        final Player member = mock(Player.class);
        belongTo(member, CLAN_ID);
        final Player stranger = mock(Player.class);
        belongTo(stranger, CLAN_ID + 1);
        final List<ListLink> found = linksOf("SupportUnitCaptain");
        assertThat(found).hasSize(4);

        for (ListLink link : found) {
            final Multisells multisells = mock(Multisells.class);
            try (MockedStatic<Multisells> statics = mockStatic(Multisells.class)) {
                statics.when(Multisells::getInstance).thenReturn(multisells);
                WorldLoopExtension.runInPass(() -> script.onEvent(link.event(), npc, member));
            }

            verify(multisells).open(npc, member, link.list(), link.onlyOwnItems(), ShopTerms.SUPPORT_UNIT_CAPTAIN);
        }
        assertThat(WorldLoopExtension.<String>callInPass(() -> script.onFirstTalk(npc, stranger)))
                .isNotEqualTo(WorldLoopExtension.<String>callInPass(() -> script.onFirstTalk(npc, member)));
    }

    /** @param event the text of the link after the name of the script */
    private record ListLink(String page, String event) {
        private boolean onlyOwnItems() {
            return event.startsWith("exc");
        }

        private int list() {
            return Integer.parseInt(event.split(" ")[1]);
        }
    }

    private static List<ListLink> linksOf(String script) throws IOException {
        try (Stream<Path> pages = Files.list(PAGES.resolve(script))) {
            return pages.filter(page -> page.toString().endsWith(".html"))
                    .flatMap(page -> LINK.matcher(read(page)).results().map(link -> {
                        assertThat(link.group(1)).isEqualTo("Script");
                        assertThat(link.group(2).trim()).isEqualTo(script);
                        return new ListLink(page.getFileName().toString(), link.group(3) + " " + link.group(4));
                    }))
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

    private static void ownByTheClan(Npc npc) {
        final Castle castle = mock(Castle.class);
        when(castle.getOwnerId()).thenReturn(CLAN_ID);
        when(npc.getCastle()).thenReturn(castle);
        final Clan owners = mock(Clan.class);
        when(owners.getId()).thenReturn(CLAN_ID);
        final Fort fort = mock(Fort.class);
        when(fort.getOwnerClan()).thenReturn(owners);
        when(npc.getFort()).thenReturn(fort);
    }

    private static void belongTo(Player player, int clanId) {
        when(player.getClan()).thenReturn(mock(Clan.class));
        when(player.getClanId()).thenReturn(clanId);
        when(player.hasAccess(any())).thenReturn(true);
    }
}
