/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00198_SevenSignsEmbryo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Scene;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.evilthoughts.EvilThoughtsFight;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.Map;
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
class Q00198_SevenSignsEmbryoTest {
    private static final String NAME = "Q00198_SevenSignsEmbryo";
    private static final int WOOD = 32593;
    private static final int FRANZ = 32597;
    private static final int EVIL_THOUGHTS = 27346;
    private static final int SCULPTURE_OF_DOUBT = 14355;
    private static final int DAWNS_BRACELET = 15312;
    private static final SkillHolder NPC_HEAL = new SkillHolder(4065, 8);
    private static final int MEET_FRANZ = 1;
    private static final int TALK_ABOUT_THE_ATTACK = 2;
    private static final int RETURN_TO_WOOD = 3;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final Scenes scenes = mock(Scenes.class);
    private final Scene scene = mock(Scene.class);
    private final Casting casting = mock(Casting.class);
    private final Speech speech = mock(Speech.class);
    private MockedStatic<World> world;
    private ScriptPlay play;

    @BeforeEach
    void playTheQuest() {
        world = mockStatic(World.class);
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        final EvilThoughtsFight fight =
                new EvilThoughtsFight(bag, spawns, mock(NpcAi.class), casting, speech, ScriptPlay.timers());
        play = new ScriptPlay(new Q00198_SevenSignsEmbryo(quests, bag, spawns, scenes, speech, fight));
    }

    @AfterEach
    void close() {
        play.close();
        world.close();
    }

    @Test
    void monster_shouldComeInTheInstanceOfFranz_andItsDeathShouldShowTheMovie() {
        final Player player = player(11, MEET_FRANZ);
        when(scenes.forPlayer(player)).thenReturn(scene);
        when(player.getInstanceId()).thenReturn(301);
        final Attackable monster = monsterIn(301);

        play.click(player, franzIn(301), "fight");
        play.kill(player, monster);

        assertThat(bag.content()).isEqualTo(Map.of(SCULPTURE_OF_DOUBT, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(TALK_ABOUT_THE_ATTACK);
        verify(spawns).despawn(monster);
        verify(scene).movie(Movie.SSQ_EMBRYO);
    }

    @Test
    void franz_shouldHealThePlayer_atTheLatestAfterThirtySeconds() {
        final Player player = player(11, MEET_FRANZ);
        monsterIn(301);
        final Npc franz = franzIn(301);
        when(franz.isInsideRadius3D(player, 600)).thenReturn(true);

        play.click(player, franz, "fight");
        play.pass(Duration.ofSeconds(30));

        verify(casting, atLeastOnce()).cast(franz, player, NPC_HEAL);
    }

    @Test
    void fights_shouldGoOnAtTheSameTime_inTwoInstances() {
        final Player first = player(11, MEET_FRANZ);
        final Player second = player(12, MEET_FRANZ);
        monsterIn(301);
        monsterIn(302);

        play.click(first, franzIn(301), "fight");
        play.click(second, franzIn(302), "fight");

        assertThat(play.pagesOf(first)).containsExactly("32597-05.html");
        assertThat(play.pagesOf(second)).containsExactly("32597-05.html");
    }

    @Test
    void franz_shouldGoOn_withWhoHasLostTheSculpture() {
        final Player player = player(11, TALK_ABOUT_THE_ATTACK);

        play.talk(player, FRANZ);
        play.click(player, FRANZ, "32597-11.html");

        assertThat(play.pagesOf(player)).containsExactly("32597-07.html", "32597-11.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(RETURN_TO_WOOD);
    }

    @Test
    void wood_shouldPayOnce_andOnlyAtTheLevelOfTheQuest() {
        final Player player = player(11, RETURN_TO_WOOD);

        when(player.getLevel()).thenReturn(78);
        play.talk(player, WOOD);
        assertThat(bag.content()).isEmpty();
        when(player.getLevel()).thenReturn(79);
        play.talk(player, WOOD);
        play.talk(player, WOOD);

        verify(quests).rewardExperience(player, 315_108_090, 34_906_059);
        assertThat(bag.content()).isEqualTo(Map.of(DAWNS_BRACELET, 1L, Inventory.ANCIENT_ADENA_ID, 1_500_000L));
        assertThat(play.pagesOf(player)).containsExactly("level_check.html", "32593-05.html", "alreadycompleted.htm");
    }

    private Npc franzIn(int instance) {
        final Npc franz = play.npc(FRANZ);
        when(franz.getInstanceId()).thenReturn(instance);
        return franz;
    }

    private Attackable monsterIn(int instance) {
        final Attackable monster = play.npc(EVIL_THOUGHTS);
        when(monster.getInstanceId()).thenReturn(instance);
        when(spawns.spawn(EVIL_THOUGHTS, new Location(-23734, -9184, -5384), instance))
                .thenReturn(monster);
        return monster;
    }

    private Player player(int id, int step) {
        final Player player = play.player();
        when(player.getObjectId()).thenReturn(id);
        when(player.getLevel()).thenReturn(79);
        world.when(() -> World.getPlayer(id)).thenReturn(player);
        play.startQuest(player, NAME, step);
        return player;
    }
}
