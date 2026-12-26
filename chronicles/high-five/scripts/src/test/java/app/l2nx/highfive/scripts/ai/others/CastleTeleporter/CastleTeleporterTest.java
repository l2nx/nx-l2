/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.ai.others.CastleTeleporter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InOrder;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CastleTeleporterTest {
    private static final int GATEKEEPER_OF_GLUDIO = 35095;
    private static final Duration SECOND = Duration.ofSeconds(1);
    private static final Duration HALF_A_MINUTE = Duration.ofSeconds(30);

    private final Speech speech = mock(Speech.class);
    private final Castle castle = mock(Castle.class);
    private final Siege siege = mock(Siege.class);
    private ScriptPlay play;
    private Player player;
    private Npc gatekeeper;

    @BeforeEach
    void enterTheCastle() {
        when(castle.getName()).thenReturn("Gludio");
        when(castle.getSiege()).thenReturn(siege);
        play = new ScriptPlay(new CastleTeleporter(speech, ScriptPlay.timers()));
        player = play.player();
        gatekeeper = gatekeeper();
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest
    @CsvSource({"false, 0, teleporter-01.html", "true, 1, teleporter-01.html", "true, 0, teleporter-02.html"})
    void welcome_shouldTellHowLongAPassageTakes(boolean inSiege, int towers, String page) {
        siege(inSiege, towers);

        play.firstTalk(player, gatekeeper);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest
    @CsvSource({"false, 0, 30", "true, 1, 30", "true, 0, 480"})
    void passage_shouldTakeEverybodyAfterItsTime(boolean inSiege, int towers, int seconds) {
        siege(inSiege, towers);

        play.click(player, gatekeeper, "TELEPORT_START");
        assertThat(play.pagesOf(player)).containsExactly("teleporter-03.html");

        play.pass(Duration.ofSeconds(seconds).minus(SECOND));
        verify(castle, never()).oustAllPlayers();
        verifyNoInteractions(speech);

        play.pass(SECOND);
        final InOrder order = inOrder(castle, speech);
        order.verify(castle).oustAllPlayers();
        order.verify(speech)
                .shoutInRegion(
                        gatekeeper,
                        NpcStringId.THE_DEFENDERS_OF_S1_CASTLE_WILL_BE_TELEPORTED_TO_THE_INNER_CASTLE,
                        "Gludio");
    }

    @Test
    void passage_shouldKeepItsTime_whenTheTowersFallMeanwhile() {
        siege(true, 1);
        play.click(player, gatekeeper, "TELEPORT_START");
        siege(true, 0);

        play.firstTalk(player, gatekeeper);
        play.pass(HALF_A_MINUTE);

        assertThat(play.pagesOf(player)).containsExactly("teleporter-03.html", "teleporter-03.html");
        verify(castle).oustAllPlayers();
    }

    @Test
    void passage_shouldComeOnce_whenItIsAskedForAgainMeanwhile() {
        play.click(player, gatekeeper, "TELEPORT_START");
        play.pass(SECOND);
        play.click(player, gatekeeper, "TELEPORT_START");
        play.pass(HALF_A_MINUTE.minus(SECOND));
        verify(castle).oustAllPlayers();

        play.pass(HALF_A_MINUTE);

        verify(castle).oustAllPlayers();
        assertThat(play.pagesOf(player)).containsExactly("teleporter-03.html", "teleporter-03.html");
    }

    @Test
    void passage_shouldBeThereAgain_afterTheLastOne() {
        play.click(player, gatekeeper, "TELEPORT_START");
        play.pass(HALF_A_MINUTE);

        play.firstTalk(player, gatekeeper);
        play.click(player, gatekeeper, "TELEPORT_START");
        play.pass(HALF_A_MINUTE);

        assertThat(play.pagesOf(player))
                .containsExactly("teleporter-03.html", "teleporter-01.html", "teleporter-03.html");
        verify(castle, times(2)).oustAllPlayers();
    }

    @Test
    void passage_shouldNotConcernAnotherGatekeeper() {
        play.click(player, gatekeeper, "TELEPORT_START");

        play.firstTalk(player, gatekeeper());

        assertThat(play.pagesOf(player)).containsExactly("teleporter-03.html", "teleporter-01.html");
    }

    private void siege(boolean isInProgress, int controlTowers) {
        when(siege.isInProgress()).thenReturn(isInProgress);
        when(siege.getControlTowerCount()).thenReturn(controlTowers);
    }

    private Npc gatekeeper() {
        final Npc npc = play.npc(GATEKEEPER_OF_GLUDIO);
        when(npc.getCastle()).thenReturn(castle);
        return npc;
    }
}
