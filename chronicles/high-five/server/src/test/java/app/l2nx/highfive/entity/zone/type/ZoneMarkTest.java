/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.zone.type;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.ZoneTestObjects;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.punishment.JailSettings;
import app.l2nx.highfive.siege.SiegeSides;
import app.l2nx.highfive.world.view.StandingView.SiegeSide;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.IntFunction;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

/** The player stands in another zone as well, which gives it one of each. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GeneralConfig")
@ResourceLock("GameSettings.JAIL")
class ZoneMarkTest {
    private static final int EVERYWHERE = 0;
    private static final int NOT_FOR_SIEGE_SIDES = 1;

    private final Map<ZoneId, Integer> held = new EnumMap<>(ZoneId.class);
    private final Player player = mock(Player.class);
    private final ChangedSetting<JailSettings> jail = ChangedSetting.of(GameSettings.JAIL);
    private final int peaceZoneMode = GeneralConfig.PEACE_ZONE_MODE;

    ZoneMarkTest() {
        for (ZoneId id : ZoneId.values()) {
            held.put(id, 1);
        }
        when(player.getObjectId()).thenReturn(268_600_011);
        when(player.isPlayer()).thenReturn(true);
        when(player.isInstanceTypes(InstanceType.Creature)).thenReturn(true);
        doAnswer(call -> held.merge(call.getArgument(0), call.<Boolean>getArgument(1) ? 1 : -1, Integer::sum) > 0)
                .when(player)
                .setInsideZone(any(), anyBoolean());
    }

    @AfterEach
    void restoreTheSettings() {
        jail.close();
        GeneralConfig.PEACE_ZONE_MODE = peaceZoneMode;
    }

    @ParameterizedTest(name = "closed {0} at the entry, {1} at the exit")
    @CsvSource({"true, false", "false, true", "true, true", "false, false"})
    void jail_shouldTakeBackWhatItGave_whenTheSettingsChangeMeanwhile(boolean before, boolean after) {
        final ZoneType zone = zone(JailZone::new);
        jail.to("pvp=" + before, "closes-trade=" + before);

        enter(zone);
        assertThat(held).containsEntry(ZoneId.PVP, before ? 2 : 1).containsEntry(ZoneId.NO_STORE, before ? 2 : 1);
        jail.to("pvp=" + after, "closes-trade=" + after);
        leave(zone);

        assertThat(held.values()).containsOnly(1);
    }

    @ParameterizedTest(name = "mode {0} at the entry, {1} at the exit")
    @CsvSource({"0, 2", "2, 0", "0, 0", "2, 2"})
    void peaceZones_shouldTakeBackWhatTheyGave_whenTheModeChangesMeanwhile(int before, int after) {
        final ZoneType peace = zone(PeaceZone::new);
        final ZoneType noPvp = zone(NoPvPZone::new);
        GeneralConfig.PEACE_ZONE_MODE = before;

        enter(peace);
        enter(noPvp);
        final int given = before == EVERYWHERE ? 2 : 1;
        assertThat(held).containsEntry(ZoneId.PEACE, given).containsEntry(ZoneId.NO_PVP, given);
        GeneralConfig.PEACE_ZONE_MODE = after;
        leave(peace);
        leave(noPvp);

        assertThat(held.values()).containsOnly(1);
    }

    @Test
    void peaceZones_shouldTakeNothing_fromASiegeSideTheyGaveNothing() {
        final ZoneType peace = zone(PeaceZone::new);
        final ZoneType noPvp = zone(NoPvPZone::new);
        GeneralConfig.PEACE_ZONE_MODE = NOT_FOR_SIEGE_SIDES;

        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<SiegeSides> sides = mockStatic(SiegeSides.class)) {
                sides.when(() -> SiegeSides.shown(player)).thenReturn(SiegeSide.ATTACKER);
                peace.revalidateInZone(player);
                noPvp.revalidateInZone(player);
            }
            assertThat(peace.isCharacterInZone(player)).isTrue();
            assertThat(noPvp.isCharacterInZone(player)).isTrue();
        });
        leave(peace);
        leave(noPvp);

        assertThat(held.values()).containsOnly(1);
    }

    private static ZoneType zone(IntFunction<ZoneType> type) {
        return WorldLoopExtension.callInPass(() -> {
            final ZoneType zone = type.apply(70_601);
            zone.setZone(ZoneTestObjects.boxAroundOrigin());
            zone.setParameter("allowStore", "false");
            return zone;
        });
    }

    private void enter(ZoneType zone) {
        WorldLoopExtension.runInPass(() -> {
            zone.revalidateInZone(player);
            assertThat(zone.isCharacterInZone(player)).isTrue();
        });
    }

    private void leave(ZoneType zone) {
        WorldLoopExtension.runInPass(() -> zone.removeCharacter(player));
    }
}
