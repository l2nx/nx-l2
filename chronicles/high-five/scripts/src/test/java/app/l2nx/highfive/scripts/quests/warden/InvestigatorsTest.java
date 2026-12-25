/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.warden;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class InvestigatorsTest {
    private static final int WARDEN = 36403;
    private static final int KNIGHT = 36562;
    private static final int RANGER = 36563;
    private static final int MAGE = 36564;
    private static final int WARRIOR = 36565;
    private static final int TEMPLATE = 80;
    private static final Location ANYWHERE = new Location(1, 2, 3);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Speech speech = mock(Speech.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Death death = mock(Death.class);
    private final Neighbours neighbours = mock(Neighbours.class);
    private final List<Npc> lost = new ArrayList<>();
    private DungeonStage stage;
    private ScriptPlay play;
    private Player player;
    private WardenDungeons<Object> dungeons;
    private Investigators investigators;

    /** A dungeon where nothing else happens. */
    private final class Prison implements Script {
        @Override
        public void register(ScriptRegistration on) {
            investigators.register(on, dungeons, lost::add);
            on.npc(WARDEN).talk(talk -> dungeons.enter(talk.player(), talk.npc(), ANYWHERE, _ -> true));
        }
    }

    @BeforeEach
    void bringThem() {
        stage = new DungeonStage();
        investigators = new Investigators(ScriptPlay.timers(), stage.spawns(), speech, ai, casting, death, neighbours);
        final DungeonRow row = DungeonRow.builder()
                .wardens(List.of(WARDEN))
                .firstTemplate(TEMPLATE)
                .build();
        dungeons = new WardenDungeons<>(new Reflections(), new Parties(), row, Object.class, Object::new);
        play = stage.play(new Prison());
        player = stage.player("Leona");
        play.talk(player, stage.warden(WARDEN));
        WorldLoopExtension.runInPass(() -> investigators.bring(
                List.of(ANYWHERE, ANYWHERE, ANYWHERE, ANYWHERE), stage.dungeon().getId()));
        stage.pass(Duration.ZERO);
    }

    @AfterEach
    void tearDown() {
        stage.close();
    }

    @Test
    void knight_shouldWelcomeTheParty() {
        assertThat(stage.idsOfAll()).containsExactly(KNIGHT, RANGER, MAGE, WARRIOR);
        verify(speech)
                .say(stage.last(KNIGHT), NpcStringId.WARRIORS_HAVE_YOU_COME_TO_HELP_THOSE_WHO_ARE_IMPRISONED_HERE);
        verifyNoMoreInteractions(speech);
    }

    @ParameterizedTest(name = "{0} blesses with {1}")
    @CsvSource({"36562, 5970", "36563, 5971", "36564, 5972", "36565, 5973"})
    void each_shouldBlessWhoStandsBeside_everyTwoMinutes(int npcId, int skillId) {
        final Npc investigator = stage.last(npcId);
        meets(investigator, Player.class, player);

        stage.pass(Duration.ofSeconds(119));
        verifyNoInteractions(casting);
        stage.pass(Duration.ofSeconds(1));
        stage.pass(Duration.ofMinutes(2));

        verify(casting, times(2)).cast(eq(investigator), eq(player), argThat(skill -> skill.getSkillId() == skillId));
    }

    @Test
    void blessing_shouldNotReachFartherThan75() {
        meets(stage.last(KNIGHT), Player.class, player);
        when(player.getX()).thenReturn(76);

        stage.pass(Duration.ofMinutes(2));

        verifyNoInteractions(casting);
    }

    @Test
    void each_shouldAttackALivingMonsterInSight_whileItFightsNobody() {
        final Attackable ranger = stage.last(RANGER);
        final Monster dead = monster(true);
        final Monster living = monster(false);
        when(ranger.getAggroRange()).thenReturn(300);
        meets(ranger, Monster.class, dead, living);

        stage.pass(Duration.ofSeconds(119));
        verify(ai, never()).attack(any(), any());
        stage.pass(Duration.ofSeconds(1));
        verify(ai).attack(ranger, living);
        verify(ai, never()).attack(ranger, dead);

        clearInvocations(ai);
        when(ai.intentionOf(ranger)).thenReturn(Intention.ATTACK);
        stage.pass(Duration.ofSeconds(5));
        verify(ai, never()).attack(any(), any());
    }

    @ParameterizedTest(name = "{0} of 100")
    @CsvSource(
            value = {
                "41, null",
                "40, YOUR_MIND_IS_GOING_BLANK",
                "11, YOUR_MIND_IS_GOING_BLANK",
                "10, UGH_IT_HURTS_DOWN_TO_THE_BONES"
            },
            nullValues = "null")
    void wounded_shouldComplain(int health, NpcStringId line) {
        final Attackable mage = stage.last(MAGE);
        when(mage.getMaxHp()).thenReturn(100);
        when(mage.getCurrentHp()).thenReturn((double) health);
        clearInvocations(speech);

        // A monster has struck: no player is named.
        play.attack(null, mage, false);

        if (line == null) {
            verifyNoInteractions(speech);
        } else {
            verify(speech).say(mage, line);
        }
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(
            value = {
                "36562, I_CAN_T_STAND_IT_ANYMORE_AAH",
                "36563, KYAAAK",
                "36564, GASP_HOW_CAN_THIS_BE",
                "36565, null"
            },
            nullValues = "null")
    void others_shouldFollowTheFirstWhoDies(int npcId, NpcStringId lastWords) {
        final Attackable fallen = stage.last(npcId);
        clearInvocations(speech);

        stage.kill(null, fallen);
        if (lastWords == null) {
            verifyNoInteractions(speech);
        } else {
            verify(speech).say(fallen, lastWords);
        }
        stage.pass(Duration.ofMillis(1_499));
        verifyNoInteractions(death);
        stage.pass(Duration.ofMillis(1));

        final List<Attackable> others = stage.npcs(KNIGHT, RANGER, MAGE, WARRIOR)
                .filter(npc -> npc != fallen)
                .toList();
        verify(death).killEach(others);
        verify(stage.dungeon()).setDuration(300_000);
        assertThat(lost).containsExactly(fallen);
        stage.pass(Duration.ofMinutes(4));
        verify(neighbours, never()).forEach(any(), anyInt(), any(), any());
    }

    @Test
    void knight_shouldThankEverybody_andAllShouldRest_whenTheDungeonIsWon() {
        final Npc knight = stage.last(KNIGHT);

        WorldLoopExtension.runInPass(() -> investigators.thank(knight, dungeons.around(knight)));
        stage.pass(Duration.ofMinutes(4));

        verify(speech)
                .sayInShoutChat(
                        knight,
                        NpcStringId
                                .YOU_VE_DONE_IT_WE_BELIEVED_IN_YOU_WARRIOR_WE_WANT_TO_SHOW_OUR_SINCERITY_THOUGH_IT_IS_SMALL_PLEASE_GIVE_ME_SOME_OF_YOUR_TIME);
        verify(neighbours, never()).forEach(any(), anyInt(), any(), any());
    }

    private static Monster monster(boolean dead) {
        final Monster monster = mock(Monster.class);
        when(monster.isDead()).thenReturn(dead);
        return monster;
    }

    @SafeVarargs
    private <T extends Creature> void meets(Npc npc, Class<T> kind, T... others) {
        doAnswer(call -> {
                    final Consumer<T> action = call.getArgument(3);
                    List.of(others).forEach(action);
                    return null;
                })
                .when(neighbours)
                .forEach(eq(npc), anyInt(), eq(kind), any());
    }
}
