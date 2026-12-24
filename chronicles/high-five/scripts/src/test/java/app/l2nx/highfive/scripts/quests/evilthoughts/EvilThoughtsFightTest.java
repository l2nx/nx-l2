/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.evilthoughts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00193_SevenSignsDyingMessage.Q00193_SevenSignsDyingMessage;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

/** Played with the quest 193. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class EvilThoughtsFightTest {
    private static final String NAME = "Q00193_SevenSignsDyingMessage";
    private static final int CAIN = 32569;
    private static final int EVIL_THOUGHTS = 27343;
    private static final int SCULPTURE_OF_DOUBT = 14353;
    private static final SkillHolder NPC_HEAL = new SkillHolder(4065, 8);
    private static final int DEFEND_THE_SERVICE = 4;
    private static final int TALK_ABOUT_THE_ATTACK = 5;

    private final Bag bag = new Bag();
    private final Spawns spawns = mock(Spawns.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Speech speech = mock(Speech.class);
    private final List<Attackable> monsters = new ArrayList<>();
    private MockedStatic<World> world;
    private ScriptPlay play;
    private Npc cain;

    @BeforeEach
    void setUp() {
        world = mockStatic(World.class);
        final EvilThoughtsFight fight = new EvilThoughtsFight(bag, spawns, ai, casting, speech, ScriptPlay.timers());
        play = new ScriptPlay(new Q00193_SevenSignsDyingMessage(new Quests(), bag, mock(Scenes.class), fight));
        cain = play.npc(CAIN);
        when(spawns.spawn(EVIL_THOUGHTS, new Location(82425, 47232, -3216), 0)).thenAnswer(_ -> {
            final Attackable monster = play.npc(EVIL_THOUGHTS);
            monsters.add(monster);
            return monster;
        });
        doAnswer(call -> {
                    final Npc npc = call.getArgument(0);
                    when(npc.isDecayed()).thenReturn(true);
                    Lives.end(npc);
                    return null;
                })
                .when(spawns)
                .despawn(any());
    }

    @AfterEach
    void close() {
        play.close();
        world.close();
    }

    @Test
    void monster_shouldAttackThePlayer_andLeaveTheSculptureToThem() {
        final Player player = player(11);

        play.click(player, cain, "fight");
        verify(ai).attack(monsters.getFirst(), player);
        play.kill(player, monsters.getFirst());

        assertThat(bag.content()).isEqualTo(Map.of(SCULPTURE_OF_DOUBT, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(TALK_ABOUT_THE_ATTACK);
        verify(speech)
                .say(
                        monsters.getFirst(),
                        NpcStringId.S1_YOU_MAY_HAVE_WON_THIS_TIME_BUT_NEXT_TIME_I_WILL_SURELY_CAPTURE_YOU,
                        "Player");
    }

    @Test
    void secondPlayer_shouldWait_untilTheFirstFightIsOver() {
        final Player first = player(11);
        final Player second = player(12);

        play.click(first, cain, "fight");
        play.click(second, cain, "fight");
        assertThat(monsters).hasSize(1);
        when(monsters.getFirst().isDead()).thenReturn(true);
        play.click(second, cain, "fight");

        assertThat(monsters).hasSize(2);
        assertThat(play.pagesOf(second)).containsExactly("32569-13.html", "32569-14.html");
    }

    @Test
    void stranger_shouldGetNothing_andTheirKillShouldLockNobodyOut() {
        final Player player = player(11);
        final Player stranger = player(12);
        play.click(player, cain, "fight");

        when(monsters.getFirst().isDead()).thenReturn(true);
        play.kill(stranger, monsters.getFirst());
        assertThat(bag.content()).isEmpty();
        play.click(player, cain, "fight");
        play.kill(player, monsters.getLast());

        assertThat(monsters).hasSize(2);
        assertThat(play.stepOf(stranger, NAME)).isEqualTo(DEFEND_THE_SERVICE);
        assertThat(play.stepOf(player, NAME)).isEqualTo(TALK_ABOUT_THE_ATTACK);
    }

    @Test
    void sculpture_shouldGoToThePlayerOfTheFight_whenAMemberOfTheirPartyKills() {
        final Player player = player(11);
        final Player member = player(12);
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(member, player)))
                .when(party)
                .collectMembers(any());
        when(member.getParty()).thenReturn(party);
        play.click(player, cain, "fight");

        play.kill(member, monsters.getFirst());

        assertThat(bag.content()).isEqualTo(Map.of(SCULPTURE_OF_DOUBT, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(TALK_ABOUT_THE_ATTACK);
        assertThat(play.stepOf(member, NAME)).isEqualTo(DEFEND_THE_SERVICE);
    }

    @Test
    void monster_shouldLeave_afterFiveMinutes() {
        play.click(player(11), cain, "fight");

        play.pass(Duration.ofSeconds(299));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));

        verify(spawns).despawn(monsters.getFirst());
        verify(speech).say(monsters.getFirst(), NpcStringId.NEXT_TIME_YOU_WILL_NOT_ESCAPE);
    }

    @Test
    void monster_shouldLeave_withItsPlayer() {
        play.click(player(11), cain, "fight");
        world.when(() -> World.getPlayer(11)).thenReturn(null);

        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(monsters.getFirst());
        final Player next = player(12);
        play.click(next, cain, "fight");

        assertThat(play.pagesOf(next)).containsExactly("32569-14.html");
    }

    @Test
    void monster_shouldLeave_whenItsPlayerHasComeBackAsAnotherObject() {
        play.click(player(11), cain, "fight");
        play.pass(Duration.ofSeconds(1));
        verify(spawns, never()).despawn(any());

        player(11);
        play.pass(Duration.ofSeconds(1));

        verify(spawns).despawn(monsters.getFirst());
    }

    @Test
    void cain_shouldHealThePlayer_everyTenToThirtySeconds_whileTheMonsterLives() {
        final Player player = player(11);
        when(cain.isInsideRadius3D(player, 600)).thenReturn(true);
        play.click(player, cain, "fight");

        play.pass(Duration.ofSeconds(10));
        verifyNoInteractions(casting);
        play.pass(Duration.ofSeconds(20));
        verify(casting).cast(cain, player, NPC_HEAL);
        play.pass(Duration.ofSeconds(30));
        verify(casting, times(2)).cast(cain, player, NPC_HEAL);
        when(monsters.getFirst().isDead()).thenReturn(true);
        play.pass(Duration.ofSeconds(30));

        verifyNoMoreInteractions(casting);
    }

    @Test
    void cain_shouldCallThePlayerBack_whoIsTooFarAway() {
        final Player player = player(11);
        play.click(player, cain, "fight");

        play.pass(Duration.ofSeconds(30));

        verify(speech).say(cain, NpcStringId.LOOK_HERE_S1_DON_T_FALL_TOO_FAR_BEHIND, "Player");
        verifyNoInteractions(casting);
    }

    private Player player(int id) {
        final Player player = play.player();
        when(player.getObjectId()).thenReturn(id);
        world.when(() -> World.getPlayer(id)).thenReturn(player);
        play.startQuest(player, NAME, DEFEND_THE_SERVICE);
        return player;
    }
}
