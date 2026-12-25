/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.NevitsHerald;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.creature.EffectList;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class NevitsHeraldTest {
    private static final int HERALD = 4_326;
    private static final int ANTHARAS = 29_068;
    private static final int VALAKAS = 29_028;
    private static final int TOWNS = 11;

    private final Speech speech = mock(Speech.class);
    private final Casting casting = mock(Casting.class);
    private final Spawns spawns = mock(Spawns.class);
    private final List<Npc> heralds = new ArrayList<>();
    private ScriptPlay play;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new NevitsHerald(speech, casting, spawns, ScriptPlay.timers()));
        when(spawns.spawn(eq(HERALD), any(Location.class))).thenAnswer(_ -> {
            final Npc herald = play.npc(HERALD);
            heralds.add(herald);
            return herald;
        });
        when(spawns.find(HERALD)).thenAnswer(_ -> heralds.isEmpty() ? null : heralds.getFirst());
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void victory_shouldBringAHeraldToEachTown_whoSpeaksEachMinuteForFourHours() {
        play.kill(play.player(), ANTHARAS);

        verify(speech)
                .showToEverybody(NpcStringId.THE_EVIL_LAND_DRAGON_ANTHARAS_HAS_BEEN_DEFEATED, Duration.ofSeconds(10));
        assertThat(heralds).hasSize(TOWNS);

        play.pass(Duration.ofSeconds(3));
        verify(speech, times(TOWNS)).sayInShoutChat(any(), any());
        play.pass(Duration.ofMinutes(1));
        verify(speech, times(2 * TOWNS)).sayInShoutChat(any(), any());

        play.pass(Duration.ofMinutes(238));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofMinutes(1));
        heralds.forEach(herald -> verify(spawns).despawn(herald));
    }

    @ParameterizedTest(name = "under an hourglass: {0}")
    @ValueSource(booleans = {true, false})
    void herald_shouldBlessAPlayer_onlyWithoutAnHourglass(boolean hourglass) {
        final Player player = play.player();
        final EffectList effects = mock(EffectList.class);
        when(player.getEffectList()).thenReturn(effects);
        when(effects.getFirstEffect(EffectType.NEVITS_HOURGLASS)).thenReturn(hourglass ? mock(BuffInfo.class) : null);
        final Npc herald = play.npc(HERALD);

        play.click(player, herald, "buff");

        verify(casting, times(hourglass ? 0 : 1))
                .cast(eq(herald), eq(player), argThat(blessing -> blessing.getSkillId() == 23_312));
        assertThat(play.pagesOf(player)).hasSize(hourglass ? 1 : 0);
    }

    @Test
    void secondVictory_shouldBringNoMoreHeralds_whileTheFirstStand() {
        play.kill(play.player(), ANTHARAS);
        play.kill(play.player(), VALAKAS);

        verify(speech)
                .showToEverybody(NpcStringId.THE_EVIL_FIRE_DRAGON_VALAKAS_HAS_BEEN_DEFEATED, Duration.ofSeconds(10));
        assertThat(heralds).hasSize(TOWNS);
    }
}
