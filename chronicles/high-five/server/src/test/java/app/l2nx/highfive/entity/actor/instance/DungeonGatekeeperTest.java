/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.TeleporterData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportType;
import app.l2nx.highfive.entity.teleporter.TeleportHolder;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.sevensigns.SevenSignsDungeon;
import app.l2nx.highfive.sevensigns.SevenSignsSettings;
import app.l2nx.highfive.util.StatSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.SEVEN_SIGNS")
class DungeonGatekeeperTest {
    private final HeldItems items = new HeldItems();
    private final Player player = items.player(80, 80, 1_000);
    private final SevenSigns signs = mock(SevenSigns.class);
    private final TeleporterData teleporters = mock(TeleporterData.class);
    private final TeleportHolder list = new TeleportHolder("OTHER", TeleportType.OTHER);
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private final ChangedSetting<SevenSignsSettings> openToAll =
            ChangedSetting.of(GameSettings.SEVEN_SIGNS, "necropolises-always-open=true", "catacombs-always-open=true");
    private DungeonGatekeeper gatekeeper;

    @BeforeEach
    void comeToTheGatekeeper() {
        final MockedStatic<SevenSigns> event = mockStatic(SevenSigns.class, CALLS_REAL_METHODS);
        statics.add(event);
        event.when(SevenSigns::getInstance).thenReturn(signs);
        final MockedStatic<TeleporterData> data = mockStatic(TeleporterData.class);
        statics.add(data);
        data.when(TeleporterData::getInstance).thenReturn(teleporters);
        list.registerLocation(new StatSet(Map.of("name", "Necropolis", "x", 1, "y", 2, "z", 3)));
        when(teleporters.getHolder(TestNpcs.NPC_ID, "OTHER")).thenReturn(list);
        gatekeeper = TestNpcs.builtOnTheLoop(() -> new DungeonGatekeeper(TestNpcs.template()));
    }

    @AfterEach
    void close() {
        statics.forEach(MockedStatic::close);
        items.close();
        openToAll.close();
    }

    @Nested
    class Rule {
        private static final int CABAL_OF_THE_OTHER_SEAL = -1;

        private final HtmCache pages = mock(HtmCache.class);

        @BeforeEach
        void showTheNameOfAPage() {
            when(pages.getHtm(any(), anyString())).thenAnswer(call -> page(call.getArgument(1)));
            final MockedStatic<HtmCache> cache = mockStatic(HtmCache.class);
            statics.add(cache);
            cache.when(HtmCache::getInstance).thenReturn(pages);
            openToAll.to();
        }

        /** The sides are 0 for none, 1 for Dusk and 2 for Dawn. */
        @ParameterizedTest(name = "validation {0}, winner {1}, player {2}, seal of {3}: {4}")
        @CsvSource({
            "true, 2, 2, 2, IN",
            "true, 2, 2, 1, ONLY_A_LORD_OF_DAWN_MAY_USE_THIS",
            "true, 2, 2, 0, ONLY_A_LORD_OF_DAWN_MAY_USE_THIS",
            "true, 2, 1, 2, ONLY_A_LORD_OF_DAWN_MAY_USE_THIS",
            "true, 2, 1, 1, ONLY_A_LORD_OF_DAWN_MAY_USE_THIS",
            "true, 2, 0, 2, ONLY_A_LORD_OF_DAWN_MAY_USE_THIS",
            "true, 1, 1, 1, IN",
            "true, 1, 1, 2, ONLY_A_REVOLUTIONARY_OF_DUSK_MAY_USE_THIS",
            "true, 1, 1, 0, ONLY_A_REVOLUTIONARY_OF_DUSK_MAY_USE_THIS",
            "true, 1, 2, 1, ONLY_A_REVOLUTIONARY_OF_DUSK_MAY_USE_THIS",
            "true, 1, 2, 2, ONLY_A_REVOLUTIONARY_OF_DUSK_MAY_USE_THIS",
            "true, 1, 0, 1, ONLY_A_REVOLUTIONARY_OF_DUSK_MAY_USE_THIS",
            "true, 0, 1, 2, IN",
            "true, 0, 2, 0, IN",
            "true, 0, 0, 0, ",
            "true, 0, 0, 2, ",
            "false, 2, 1, 2, IN",
            "false, 1, 2, 0, IN",
            "false, 0, 1, 0, IN",
            "false, 2, 0, 2, ",
            "false, 1, 0, 0, ",
            "false, 0, 0, 0, "
        })
        void gate_shouldGoByTheSealOfItsDungeon(
                boolean validation, int winner, int side, int sealOwner, String answer) {
            when(signs.isSealValidationPeriod()).thenReturn(validation);
            when(signs.isCompResultsPeriod()).thenReturn(!validation);
            when(signs.getCabalHighestScore()).thenReturn(winner);
            when(signs.getPlayerCabal(player.getObjectId())).thenReturn(side);
            final boolean letsIn = "IN".equals(answer);

            for (String way : List.of("necro", "cata")) {
                when(signs.getSealOwner(anyInt())).thenReturn(CABAL_OF_THE_OTHER_SEAL);
                when(signs.getSealOwner(way.equals("necro") ? SevenSigns.SEAL_AVARICE : SevenSigns.SEAL_GNOSIS))
                        .thenReturn(sealOwner);
                clearInvocations(player);

                assertThat(ask(way, false)).as(way).isEqualTo(letsIn);

                assertThat(refusalsSaid()).as(way).isEqualTo(letsIn || (answer == null) ? List.of() : List.of(answer));
                assertThat(pagesShown())
                        .as(way)
                        .isEqualTo(letsIn ? List.of() : List.of(page("data/html/seven_signs/" + way + "_no.htm")));
            }
        }

        @ParameterizedTest(name = "{0} open to all: {1} lets in {2}")
        @CsvSource({
            "necropolises, necro, true",
            "necropolises, cata, false",
            "catacombs, necro, false",
            "catacombs, cata, true"
        })
        void gate_shouldLetEverybodyIn_whenItsDungeonIsAlwaysOpen(String open, String way, boolean letsIn) {
            openToAll.to(open + "-always-open=true");
            when(signs.isSealValidationPeriod()).thenReturn(true);
            when(signs.getCabalHighestScore()).thenReturn(SevenSigns.CABAL_DAWN);

            assertThat(ask(way, false)).isEqualTo(letsIn);
            assertThat(refusalsSaid()).hasSize(letsIn ? 0 : 1);
        }

        private static String page(String path) {
            return "<html><body>" + path + "</body></html>";
        }

        private List<String> refusalsSaid() {
            final ArgumentCaptor<MessageKey> said = ArgumentCaptor.forClass(MessageKey.class);
            verify(player, atLeast(0)).tell(said.capture());
            return said.getAllValues().stream().map(MessageKey::name).toList();
        }

        private List<String> pagesShown() {
            final ArgumentCaptor<HtmlDialog> shown = ArgumentCaptor.forClass(HtmlDialog.class);
            verify(player, atLeast(0)).showHtml(shown.capture());
            return shown.getAllValues().stream().map(HtmlDialog::getHtml).toList();
        }
    }

    /** @return whether the player counts as inside after the request */
    private boolean ask(String way, boolean insideBefore) {
        return WorldLoopExtension.<Boolean>callInPass(() -> {
            SevenSignsDungeon.setInside(player, insideBefore);
            gatekeeper.onBypassFeedback(player, way + " 0");
            return SevenSignsDungeon.holds(player);
        });
    }

    @ParameterizedTest(name = "{0}: inside {1}")
    @CsvSource({"necro, true", "cata, true", "exit, false"})
    void way_shouldMarkWhoIsTeleported(String way, boolean leadsInside) {
        assertThat(ask(way, !leadsInside)).isEqualTo(leadsInside);

        verify(player).teleToLocation(list.getLocation(0));
    }

    @ParameterizedTest(name = "{0}: inside {1}")
    @CsvSource({"necro, false", "cata, false", "exit, true"})
    void way_shouldLeaveTheMark_whenTheTeleportIsRefused(String way, boolean insideBefore) {
        when(player.isAlikeDead()).thenReturn(true);

        assertThat(ask(way, insideBefore)).isEqualTo(insideBefore);
    }

    @ParameterizedTest(name = "{0}: inside {1}")
    @CsvSource({"necro, false", "cata, false", "exit, true"})
    void way_shouldLeaveTheMark_whenTheGatekeeperHasNoList(String way, boolean insideBefore) {
        when(teleporters.getHolder(TestNpcs.NPC_ID, "OTHER")).thenReturn(null);

        assertThat(ask(way, insideBefore)).isEqualTo(insideBefore);
    }
}
