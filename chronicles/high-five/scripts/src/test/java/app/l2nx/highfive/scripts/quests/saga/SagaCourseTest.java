/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.saga;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00071_SagaOfEvasTemplar.Q00071_SagaOfEvasTemplar;
import app.l2nx.highfive.scripts.quests.Q00073_SagaOfTheDuelist.Q00073_SagaOfTheDuelist;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

/** What the record of a quest does not see: whom a player calls, for how long and who may interfere. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SagaCourseTest {
    private static final String NAME = "Q00071_SagaOfEvasTemplar";
    private static final int SIXTH_TABLET = 31658;
    private static final int ALLY = 31638;
    private static final int RIVAL = 27279;
    private static final int ARCHON = 27220;
    private static final int MINION_OF_HALISHA = 21646;
    private static final int LETTER = 7094;
    private static final int CRYSTAL = 7535;
    private static final int MARK = 7486;
    private static final int FIFTH_AMULET = 7393;
    private static final int SIXTH_AMULET = 7424;
    private static final int HUNT_FOR_HALISHA = 15;
    private static final int HELP_THE_ALLY = 17;

    private final Bag bag = new Bag();
    private final Spawns spawns = mock(Spawns.class);
    private final Map<Integer, Attackable> spawned = new HashMap<>();
    private MockedStatic<World> world;
    private ScriptPlay play;

    @BeforeEach
    void setUp() {
        world = mockStatic(World.class);
        play = new ScriptPlay(new Q00071_SagaOfEvasTemplar(course()));
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            final Attackable npc = play.npc(call.getArgument(0));
            spawned.put(call.getArgument(0), npc);
            return npc;
        });
    }

    @AfterEach
    void close() {
        play.close();
        world.close();
    }

    @Test
    void duel_shouldEarnTheAmulet_afterFifteenBlows() {
        final Player player = player(11, HELP_THE_ALLY);
        play.click(player, SIXTH_TABLET, "10-1");
        final Npc ally = spawned.get(ALLY);

        play.firstTalk(player, ally);
        strike(player, 14);
        play.firstTalk(player, ally);
        play.click(player, ally, "4-1");
        strike(player, 1);
        play.firstTalk(player, ally);
        play.click(player, ally, "4-1");
        play.click(player, ally, "4-3");

        assertThat(play.pagesOf(player)).containsExactly("10-02.htm", "4-01.htm", "4-03.htm", "4-06.htm", "4-010.htm");
        assertThat(bag.count(player, SIXTH_AMULET)).isOne();
        verify(spawns).despawn(ally);
    }

    @Test
    void duel_shouldBeWon_byTheDeathOfTheRival_alsoWhenTheAllyIsGone() {
        final Player player = player(11, HELP_THE_ALLY);
        play.click(player, SIXTH_TABLET, "10-1");
        when(spawned.get(ALLY).isDead()).thenReturn(true);

        play.click(player, SIXTH_TABLET, "10-1");
        play.kill(player, spawned.get(RIVAL));
        play.talk(player, SIXTH_TABLET);

        assertThat(play.pagesOf(player)).containsExactly("10-02.htm", "10-03.htm", "10-05.htm");
    }

    @Test
    void duel_shouldEnd_afterAMinute() {
        final Player player = player(11, HELP_THE_ALLY);
        play.click(player, SIXTH_TABLET, "10-1");

        play.pass(Duration.ofSeconds(59));
        verify(spawns).despawn(spawned.get(RIVAL));
        verify(spawns, never()).despawn(spawned.get(ALLY));
        play.pass(Duration.ofSeconds(1));

        verify(spawns).despawn(spawned.get(ALLY));
    }

    @Test
    void duel_shouldBeWon_whenTheRivalDiesInItsLastSeconds() {
        final Player player = player(11, HELP_THE_ALLY);
        play.click(player, SIXTH_TABLET, "10-1");
        final Attackable rival = spawned.get(RIVAL);
        when(rival.isDead()).thenReturn(true);

        play.pass(Duration.ofSeconds(59));
        verify(spawns, never()).despawn(rival);
        play.kill(player, rival);
        play.talk(player, SIXTH_TABLET);

        assertThat(play.pagesOf(player)).containsExactly("10-02.htm", "10-05.htm");
    }

    @Test
    void archon_shouldBeSlainAlone() {
        final Player player = player(11, HUNT_FOR_HALISHA);
        final Attackable archon = callTheArchon(player);

        play.kill(player, archon);

        assertThat(bag.count(player, FIFTH_AMULET)).isOne();
        assertThat(bag.count(player, MARK)).isZero();
    }

    @Test
    void archon_shouldLeave_whenSomebodyElseStrikesIt() {
        final Attackable archon = callTheArchon(player(11, HUNT_FOR_HALISHA));

        play.attack(player(12, HUNT_FOR_HALISHA), archon, false);

        verify(spawns).despawn(archon);
    }

    @Test
    void archon_shouldLeave_whenItsPlayerHasLeftTheWorld() {
        final Attackable archon = callTheArchon(player(11, HUNT_FOR_HALISHA));
        world.when(() -> World.getPlayer(11)).thenReturn(null);

        play.pass(Duration.ofSeconds(1));

        verify(spawns).despawn(archon);
    }

    @Test
    void archon_shouldLeave_whenItsPlayerHasComeBack_asInANewVisit() {
        final Player player = player(11, HUNT_FOR_HALISHA);
        final Attackable archon = callTheArchon(player);
        play.pass(Duration.ofSeconds(5));
        verify(spawns, never()).despawn(archon);

        player(11, HUNT_FOR_HALISHA);
        play.pass(Duration.ofSeconds(1));

        verify(spawns).despawn(archon);
    }

    /** The fish that the smith asks for is the player's own. */
    @Test
    void end_shouldTakeEveryItemOfTheQuest_butNotTheMaterial() {
        assertThat(takenAtTheEnd(NAME))
                .containsExactlyInAnyOrder(LETTER, CRYSTAL, MARK, 7269, 7300, 7331, 7362, FIFTH_AMULET, SIXTH_AMULET);
    }

    @Test
    void end_shouldTakeTheMeatOfTheDuelist_whichTheQuestGives() {
        WorldLoopExtension.runInPass(() -> ScriptPlay.register(new Q00073_SagaOfTheDuelist(course(), bag)));

        assertThat(takenAtTheEnd("Q00073_SagaOfTheDuelist"))
                .containsExactlyInAnyOrder(7096, 7537, 7488, 7271, 7302, 7333, 7364, 7395, 7426, 7546);
    }

    private static int[] takenAtTheEnd(String quest) {
        return WorldLoopExtension.callInPass(
                () -> ScriptManager.getInstance().getScript(quest).getRegisteredItemIds());
    }

    private SagaCourse course() {
        return new SagaCourse(
                new Quests(),
                bag,
                spawns,
                mock(NpcAi.class),
                mock(Casting.class),
                mock(Speech.class),
                ScriptPlay.timers());
    }

    private Attackable callTheArchon(Player player) {
        bag.with(MARK, 700);
        play.kill(player, MINION_OF_HALISHA);
        return spawned.get(ARCHON);
    }

    private void strike(Player player, int blows) {
        for (int blow = 0; blow < blows; blow++) {
            play.attack(player, spawned.get(RIVAL), false);
        }
    }

    private Player player(int id, int step) {
        final Player player = play.player();
        when(player.getObjectId()).thenReturn(id);
        when(player.getPlayerClass()).thenReturn(PlayerClass.TEMPLE_KNIGHT);
        when(player.getLocation()).thenReturn(new Location(1, 1, 0));
        world.when(() -> World.getPlayer(id)).thenReturn(player);
        play.startQuest(player, NAME, step);
        WorldLoopExtension.runInPass(() -> Lives.begin(player));
        return player;
    }
}
