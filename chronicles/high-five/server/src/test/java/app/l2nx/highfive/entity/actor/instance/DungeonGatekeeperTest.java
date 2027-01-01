/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.TeleporterData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportType;
import app.l2nx.highfive.entity.teleporter.TeleportHolder;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.sevensigns.SevenSignsDungeon;
import app.l2nx.highfive.sevensigns.SevenSignsSettings;
import app.l2nx.highfive.util.StatSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.SEVEN_SIGNS")
class DungeonGatekeeperTest {
    private final HeldItems items = new HeldItems();
    private final Player player = items.player(80, 80, 1_000);
    private final TeleporterData teleporters = mock(TeleporterData.class);
    private final TeleportHolder list = new TeleportHolder("OTHER", TeleportType.OTHER);
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private final ChangedSetting<SevenSignsSettings> openToAll =
            ChangedSetting.of(GameSettings.SEVEN_SIGNS, "necropolises-always-open=true", "catacombs-always-open=true");
    private DungeonGatekeeper gatekeeper;

    @BeforeEach
    void comeToTheGatekeeper() {
        final SevenSigns signs = mock(SevenSigns.class);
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
