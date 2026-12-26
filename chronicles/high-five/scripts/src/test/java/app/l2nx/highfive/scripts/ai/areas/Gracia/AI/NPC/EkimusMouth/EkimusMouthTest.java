/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.NPC.EkimusMouth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.gracia.GraciaSeedsFixture;
import app.l2nx.highfive.gracia.SeedOfInfinity;
import app.l2nx.highfive.gracia.SeedOfInfinityStageBegan;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class EkimusMouthTest {
    private static final int OPEN = 32_537;
    private static final int CLOSED = 32_538;

    private final Spawns spawns = mock(Spawns.class);
    private final Map<Npc, Location> standing = new LinkedHashMap<>();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new EkimusMouth(new SeedOfInfinity(), spawns));
        player = play.player();
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            final Npc mouth = play.npc(call.getArgument(0));
            standing.put(mouth, call.getArgument(1));
            return mouth;
        });
        when(spawns.findAll(anyInt()))
                .thenAnswer(call -> standing.keySet().stream()
                        .filter(mouth -> mouth.getId() == call.<Integer>getArgument(0))
                        .toList());
        doAnswer(call -> standing.remove(call.<Npc>getArgument(0))).when(spawns).despawn(any());
    }

    @AfterEach
    void closePlay() {
        play.close();
    }

    @ParameterizedTest(name = "stage {0}: {1}")
    @CsvSource({"1, 32537", "2, 32538", "3, 32538", "4, 32537", "5, 32538"})
    void mouths_shouldBeThoseOfTheStage_afterTheStartOfTheServer(int stage, int npcId) {
        GraciaSeedsFixture.infinityIsAt(stage);

        play.start();

        assertThat(kindsStanding()).hasSize(4).containsOnly(npcId);
    }

    @Test
    void mouths_shouldChangeWhereTheyStand_withTheStage() {
        GraciaSeedsFixture.infinityIsAt(1);
        play.start();
        final Set<Location> places = Set.copyOf(standing.values());
        assertThat(places).hasSize(4);

        play.happens(new SeedOfInfinityStageBegan(2));
        assertThat(kindsStanding()).hasSize(4).containsOnly(CLOSED);
        assertThat(standing.values()).containsExactlyInAnyOrderElementsOf(places);

        play.happens(new SeedOfInfinityStageBegan(4));
        assertThat(kindsStanding()).hasSize(4).containsOnly(OPEN);
    }

    @Test
    void openMouth_shouldTellOfBothHalls() {
        play.firstTalk(player, play.npc(OPEN));

        assertThat(play.pagesOf(player)).containsExactly("32537.htm");
    }

    @ParameterizedTest(name = "stage {0}, {1}: {2}")
    @CsvSource({
        "1, hos_enter, 32537-1.htm",
        "1, hoe_enter, 32537-3.htm",
        "4, hos_enter, 32537-2.htm",
        "4, hoe_enter, 32537-4.htm"
    })
    void openMouth_shouldLeadToTheHallOfTheStage(int stage, String link, String page) {
        GraciaSeedsFixture.infinityIsAt(stage);

        play.click(player, OPEN, link);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest
    @CsvSource({"2, hos_enter", "2, hoe_enter", "3, hos_enter", "5, hoe_enter"})
    void openMouth_shouldLeadNowhere_whenTheHallsAreClosed(int stage, String link) {
        GraciaSeedsFixture.infinityIsAt(stage);

        play.click(player, OPEN, link);

        assertThat(play.pagesOf(player)).isEmpty();
    }

    private List<Integer> kindsStanding() {
        return standing.keySet().stream().map(Npc::getId).toList();
    }
}
