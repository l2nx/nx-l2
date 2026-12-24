/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.ai.areas.CrumaTower.Alarm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00184_ArtOfPersuasion.MetallographErrand;
import app.l2nx.highfive.scripts.quests.Q00184_ArtOfPersuasion.Q00184_ArtOfPersuasion;
import app.l2nx.highfive.scripts.quests.Q00185_NikolasCooperation.Q00185_NikolasCooperation;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AlarmTest {
    private static final int DEVICE = 32366;

    private final Quests quests = new Quests();
    private final Spawns spawns = mock(Spawns.class);
    private MockedStatic<World> world;
    private ScriptPlay play;
    private Player player;
    private Npc device;
    private Npc alarm;

    @BeforeEach
    void ring() {
        world = mockStatic(World.class);
        play = new ScriptPlay(new Alarm(quests, spawns, mock(Speech.class), ScriptPlay.timers()));
        WorldLoopExtension.runInPass(() -> {
            final MetallographErrand errand = new MetallographErrand(quests, new Bag(), spawns);
            ScriptPlay.register(new Q00184_ArtOfPersuasion(errand));
            ScriptPlay.register(new Q00185_NikolasCooperation(errand));
        });
        device = play.npc(DEVICE);
        player = visitor(11);
        alarm = play.npc(DeviceAlarm.ALARM);
        when(spawns.spawn(anyInt(), any())).thenReturn(alarm);
        WorldLoopExtension.runInPass(() -> DeviceAlarm.ring(spawns, device, player, Q00185_NikolasCooperation.class));
        play.spawn(alarm);
    }

    @AfterEach
    void close() {
        play.close();
        world.close();
    }

    @Test
    void alarm_shouldOpenTheDevice_afterThreeRightDigits() {
        play.firstTalk(player, alarm);
        List.of("2", "3", "4", "5", "6").forEach(link -> play.click(player, alarm, link));

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32367-01.html",
                        "32367-185_02.html",
                        "32367-185_04.html",
                        "32367-185_06.html",
                        "32367-185_08.html",
                        "32367-185_09.html");
        assertThat(outcome(player)).isEqualTo(DeviceAlarm.OPENED);
        verify(spawns).despawn(alarm);
    }

    @Test
    void alarm_shouldAskAgain_afterAWrongDigit() {
        List.of("2", "3", "32367-184_06.html", "5", "6").forEach(link -> play.click(player, alarm, link));

        assertThat(play.pagesOf(player)).last().isEqualTo("32367-185_10.html");
        assertThat(outcome(player)).isZero();
        verify(spawns, never()).despawn(alarm);
    }

    @Test
    void alarm_shouldListenOnlyToWhoRangIt() {
        final Player other = visitor(12);

        play.firstTalk(other, alarm);
        List.of("2", "3", "4", "5", "6").forEach(link -> play.click(other, alarm, link));

        assertThat(play.pagesOf(other)).containsExactly("32367-02.html");
        assertThat(outcome(other)).isZero();
    }

    @Test
    void alarm_shouldCrushTheRecorder_afterTwoMinutes() {
        play.pass(Duration.ofSeconds(119));
        assertThat(outcome(player)).isZero();

        play.pass(Duration.ofSeconds(1));

        assertThat(outcome(player)).isEqualTo(DeviceAlarm.CRUSHED);
        verify(spawns).despawn(alarm);
    }

    @Test
    void device_shouldBeFree_whenItsAlarmIsGone() {
        assertThat(isRinging()).isTrue();

        when(alarm.isDecayed()).thenReturn(true);

        assertThat(isRinging()).isFalse();
    }

    private Player visitor(int id) {
        final Player visitor = play.player();
        when(visitor.getObjectId()).thenReturn(id);
        world.when(() -> World.getPlayer(id)).thenReturn(visitor);
        play.startQuest(visitor, "Q00185_NikolasCooperation", DeviceAlarm.STEP);
        return visitor;
    }

    private int outcome(Player visitor) {
        return WorldLoopExtension.callInPass(
                () -> quests.of(visitor, Q00185_NikolasCooperation.class).get(DeviceAlarm.OUTCOME));
    }

    private boolean isRinging() {
        return WorldLoopExtension.callInPass(() -> DeviceAlarm.isRinging(device));
    }
}
