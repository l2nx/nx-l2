/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.Ranku;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RankuTest {
    private static final int RANKU = 25_542;
    private static final int SCAPEGOAT = 32_305;
    private static final int WHAT_COMES_OF_IT = 25_543;

    private final Death death = mock(Death.class);
    private final Movements movements = mock(Movements.class);
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);

    @Test
    void scapegoat_shouldLoseAHundredthOfItsLifeEachSecond_howeverOftenRankuIsStruck() {
        try (ScriptPlay play = play()) {
            final Attackable ranku = play.npc(RANKU);
            final Attackable scapegoat = play.npc(SCAPEGOAT);
            when(scapegoat.getMaxHp()).thenReturn(5_000);
            doReturn(List.of(scapegoat)).when(spawns).minionsOf(ranku);

            play.attack(play.player(), ranku, false);
            play.attack(play.player(), ranku, false);
            play.pass(Duration.ofSeconds(1));
            play.pass(Duration.ofSeconds(1));

            verify(speech, times(1)).say(scapegoat, NpcStringId.DON_T_KILL_ME_PLEASE_SOMETHING_S_STRANGLING_ME);
            verify(death, times(2)).wound(scapegoat, 50, null);

            when(ranku.isDead()).thenReturn(true);
            play.pass(Duration.ofSeconds(1));
            verify(death, times(2)).wound(eq(scapegoat), eq(50.0), any());
        }
    }

    @Test
    void ranku_shouldBringWorse_whereAScapegoatFell() {
        try (ScriptPlay play = play()) {
            final Player player = play.player();
            final Attackable ranku = play.npc(RANKU);
            final Attackable scapegoat = play.npc(SCAPEGOAT);
            final Npc worse = play.npc(WHAT_COMES_OF_IT);
            final Location place = new Location(1, 2, 3);
            when(scapegoat.getLocation()).thenReturn(place);
            when(spawns.leaderOf(scapegoat)).thenReturn(ranku);
            when(spawns.spawnMinion(ranku, WHAT_COMES_OF_IT)).thenReturn(worse);

            play.kill(player, scapegoat);
            verify(movements).teleport(worse, place);

            when(ranku.isDead()).thenReturn(true);
            play.kill(player, scapegoat);
            verify(spawns, times(1)).spawnMinion(any(), eq(WHAT_COMES_OF_IT));
        }
    }

    private ScriptPlay play() {
        return new ScriptPlay(
                new Ranku(death, movements, mock(Neighbours.class), spawns, speech, ScriptPlay.timers()));
    }
}
