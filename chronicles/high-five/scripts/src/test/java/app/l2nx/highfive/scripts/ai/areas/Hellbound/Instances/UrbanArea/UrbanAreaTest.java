/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Hellbound.Instances.UrbanArea;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.QuestGuard;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Disposition;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.List;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;

/** {@code UrbanAreaTemplateTest} knows who stands in the town. */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class UrbanAreaTest {
    private static final int TEMPLATE = 2;
    private static final int KANAF = 32_346;
    private static final int TOMBSTONE = 32_343;
    private static final int PRISONER = 32_358;
    private static final int GUARD = 22_359;
    private static final int KEYMASTER = 22_361;
    private static final int AMASKARI = 22_449;
    private static final int KEY = 9_714;
    private static final SkillHolder STONE = new SkillHolder(4_616, 1);
    private static final Location ENTRANCE = new Location(14_117, 255_434, -2_016);
    private static final Duration A_MOMENT = Duration.ofMillis(1);
    private static final Duration UNTIL_THE_NEXT_STONE = Duration.ofSeconds(357);
    private static final Duration UNTIL_AMASKARI_COMES = Duration.ofSeconds(25);

    // A loop per test: a prisoner leaves its timer scheduled.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final RandomGenerator dice = mock(RandomGenerator.class);
    private final Hellbound hellbound = mock(Hellbound.class);
    private final Items items = mock(Items.class);
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Speech speech = mock(Speech.class);
    private FixedClockBinding clock;
    private DungeonStage stage;
    private ScriptPlay play;
    private Spawns spawns;
    private Player leader;
    private Player member;

    @BeforeEach
    void setUp() {
        clock = FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> dice);
        when(dice.nextInt(1_000)).thenReturn(25);
        when(hellbound.level()).thenReturn(10);
        stage = new DungeonStage();
        spawns = stage.spawns();
        stage.group("general", TOMBSTONE, KEYMASTER);
        stage.group("garrison", AMASKARI, GUARD, GUARD);
        play = stage.play(new UrbanArea(
                new Reflections(),
                hellbound,
                new Parties(),
                items,
                ScriptPlay.timers(),
                spawns,
                movements,
                ai,
                casting,
                speech));
        doAnswer(call -> {
                    stage.put(call.getArgument(0), 0);
                    return null;
                })
                .when(movements)
                .teleportNear(any(), any());
        leader = stage.player("Leona");
        member = stage.player("Marcus");
        stage.party(leader, member);
    }

    @AfterEach
    void tearDown() {
        stage.close();
        clock.close();
    }

    private void enter() {
        play.talk(leader, KANAF);
        assertThat(leader.getInstanceId()).isPositive();
    }

    /** One who would call her from that far away. */
    private Attackable amaskari(int distance) {
        final Attackable amaskari = stage.last(AMASKARI);
        when(amaskari.getX()).thenReturn(distance);
        when(amaskari.getZ()).thenReturn(20_000);
        when(dice.nextInt(1_000)).thenReturn(24);
        return amaskari;
    }

    private void isBrought(int times, Npc amaskari) {
        verify(movements, times(times)).teleport(eq(amaskari), any());
    }

    @Nested
    class Entry {
        @Test
        void party_shouldEnter_andCallTheGarrisonOneByOne() {
            enter();

            final int run = stage.dungeon().getId();
            assertThat(stage.templatesOfTheRuns()).containsExactly(TEMPLATE);
            for (Player entering : List.of(leader, member)) {
                verify(entering).teleToLocation(ENTRANCE, run, 0);
            }
            assertThat(stage.calledGroups()).containsExactly("garrison");
            verify(stage.dungeon()).spawnGroupInTurn(eq("garrison"), any(), any());
        }

        @Test
        void member_shouldComeBack_withoutCallingTheGarrison() {
            enter();
            stage.put(member, 0);

            play.talk(member, KANAF);

            assertThat(member.getInstanceId()).isEqualTo(stage.dungeon().getId());
            assertThat(stage.calledGroups()).hasSize(1);
        }

        @ParameterizedTest(name = "belongs to the run: {0}")
        @ValueSource(booleans = {true, false})
        void kanaf_shouldShowWhatIsMissing_alsoToWhoComesBack(boolean belongs) {
            if (belongs) {
                enter();
                stage.put(leader, 0);
            }
            final Party party = leader.getParty();

            when(hellbound.level()).thenReturn(9);
            play.talk(leader, KANAF);
            when(leader.getParty()).thenReturn(null);
            play.talk(leader, KANAF);
            when(hellbound.level()).thenReturn(10);
            play.talk(leader, KANAF);
            when(leader.getParty()).thenReturn(party);

            assertThat(play.pagesOf(leader)).containsExactly("32346-lvl.htm", "32346-party.htm", "32346-party.htm");
            assertThat(leader.getInstanceId()).isZero();
        }

        @Test
        void member_shouldNotOpenARun() {
            play.talk(member, KANAF);

            assertThat(play.pagesOf(member)).containsExactly("32346-leader.htm");
            assertThat(stage.templatesOfTheRuns()).isEmpty();
        }

        @Test
        void gameMaster_shouldEnterAlone_atAnyLevelOfTheIsland() {
            when(leader.isGM()).thenReturn(true);
            when(leader.getParty()).thenReturn(null);
            when(hellbound.level()).thenReturn(0);

            enter();

            assertThat(member.getInstanceId()).isZero();
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "below level 78, C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY",
            "far from the leader, C1_IS_IN_A_LOCATION_WHICH_CANNOT_BE_ENTERED_THEREFORE_IT_CANNOT_BE_PROCESSED"
        })
        void member_shouldKeepEverybodyOut_whenIt(String is, MessageKey reason) {
            when(member.getLevel()).thenReturn(is.startsWith("below") ? 77 : 78);
            when(member.getX()).thenReturn(is.startsWith("far") ? 1_001 : 1_000);

            play.talk(leader, KANAF);

            verify(leader).tell(MessageShown.builder(reason).player("Marcus").build());
            assertThat(stage.templatesOfTheRuns()).isEmpty();
        }

        /** Such a member would belong to two runs, and come back to either. */
        @Test
        void member_shouldKeepEverybodyOut_withoutBeingNamed_whileItBelongsToAnotherRun() {
            final Player friend = stage.player("Selina");
            stage.party(friend, member);
            play.talk(friend, KANAF);
            stage.party(leader, member);

            play.talk(leader, KANAF);

            verify(leader).tell(MessageShown.of(MessageKey.IN_ANOTHER_INSTANCE_ZONE));
            assertThat(stage.templatesOfTheRuns()).hasSize(1);
        }
    }

    @Nested
    class Prisoners {
        private QuestGuard prisoner;

        @BeforeEach
        void appear() {
            enter();
            final NpcTemplate template = play.npc(PRISONER).getTemplate();
            final int run = stage.dungeon().getId();
            prisoner = mock(QuestGuard.class);
            when(prisoner.getId()).thenReturn(PRISONER);
            when(prisoner.getTemplate()).thenReturn(template);
            when(prisoner.getInstanceId()).thenReturn(run);
            when(prisoner.getLocation()).thenReturn(new Location(1, 2, 3));
            doAnswer(call -> {
                        call.<Player>getArgument(0).showHtml(new HtmlDialog(PRISONER, call.getArgument(1)));
                        return null;
                    })
                    .when(prisoner)
                    .insertObjectIdAndShowChatWindow(any(), any());
            when(casting.levelOn(prisoner, 4_616)).thenReturn(1);
            play.spawn(prisoner);
        }

        private void killAmaskari() {
            stage.kill(leader, stage.last(AMASKARI));
        }

        private void isStruck(int times) {
            verify(casting, times(times)).strike(prisoner, prisoner, STONE);
        }

        @Test
        void prisoner_shouldStandInStone_forAsLongAsTheRunLasts() {
            verify(ai).standStill(prisoner);
            verify(ai).takeSide(prisoner, Disposition.PEACEFUL);
            isStruck(1);

            play.pass(UNTIL_THE_NEXT_STONE.minus(A_MOMENT));
            isStruck(1);
            play.pass(A_MOMENT);
            isStruck(2);
            for (int i = 0; i < 3; i++) {
                play.pass(UNTIL_THE_NEXT_STONE);
            }

            isStruck(5);
        }

        @Test
        void prisoner_shouldNotBeStruckAgain_onceAmaskariIsDead() {
            killAmaskari();

            play.pass(UNTIL_THE_NEXT_STONE);
            play.pass(UNTIL_THE_NEXT_STONE);

            isStruck(1);
        }

        @ParameterizedTest(name = "in stone {0}")
        @CsvSource({"1, 32358-01.htm", "0, 32358-02.htm"})
        void prisoner_shouldShowWhetherItIsStone(int level, String page) {
            when(casting.levelOn(prisoner, 4_616)).thenReturn(level);

            play.firstTalk(leader, prisoner);

            assertThat(play.pagesOf(leader)).containsExactly(page);
        }

        @Test
        void prisoner_shouldBringTrust_andVanish_whenItIsFreed() {
            play.click(leader, prisoner, "break_chains");

            verify(casting).end(prisoner, STONE);
            final InOrder said = inOrder(speech);
            said.verify(speech).say(prisoner, NpcStringId.THANK_YOU_FOR_SAVING_ME);
            said.verify(speech).say(prisoner, NpcStringId.GUARDS_ARE_COMING_RUN);
            verify(hellbound).addTrust(10);
            play.pass(Duration.ofSeconds(3).minus(A_MOMENT));
            verify(spawns, never()).despawn(any());
            play.pass(A_MOMENT);
            verify(spawns).despawn(prisoner);
            play.pass(UNTIL_THE_NEXT_STONE);
            isStruck(1);
        }

        @ParameterizedTest(name = "in stone, and Amaskari dead: {0}")
        @ValueSource(booleans = {true, false})
        void prisoner_shouldEscapeByItself_whenNobodyHasToFreeIt(boolean amaskariDead) {
            if (amaskariDead) {
                killAmaskari();
            } else {
                when(casting.levelOn(prisoner, 4_616)).thenReturn(0);
            }

            play.click(leader, prisoner, "break_chains");

            verify(speech).say(prisoner, NpcStringId.THANK_YOU_FOR_SAVING_ME);
            verify(speech).say(prisoner, NpcStringId.NOW_I_CAN_ESCAPE_ON_MY_OWN);
            verifyNoMoreInteractions(speech);
            verify(hellbound, never()).addTrust(anyLong());
            play.pass(Duration.ofSeconds(3).minus(A_MOMENT));
            verify(spawns, never()).despawn(any());
            play.pass(A_MOMENT);
            verify(spawns).despawn(prisoner);
        }

        /** Her place is where it stood: the prisoner has vanished long before. */
        @ParameterizedTest(name = "{0} away")
        @CsvSource({"5000, 1", "5001, 0"})
        void prisoner_shouldCallAmaskari_throughTheWholeTown(int distance, int times) {
            final Attackable amaskari = amaskari(distance);
            play.click(leader, prisoner, "break_chains");
            play.pass(Duration.ofSeconds(3));
            WorldLoopExtension.runInPass(() -> Lives.end(prisoner));

            play.pass(UNTIL_AMASKARI_COMES);

            verify(movements, times(times)).teleport(amaskari, new Location(1, 2, 3));
        }
    }

    @Nested
    class Alarm {
        private Attackable guard;

        @BeforeEach
        void meet() {
            enter();
            guard = stage.last(GUARD);
            when(guard.getLocation()).thenReturn(new Location(1, 2, 3));
        }

        @Test
        void guard_shouldCryOnce_atTheSightOfAPlayer_evenAfterAmaskari() {
            stage.kill(leader, stage.last(AMASKARI));

            play.approach(leader, guard, false);
            play.approach(leader, guard, false);
            play.attack(leader, guard, false);

            verify(speech).say(guard, NpcStringId.INVADER);
            verifyNoMoreInteractions(speech);
        }

        @Test
        void guard_shouldCryOnce_atABlow() {
            play.attack(leader, guard, false);
            play.attack(leader, guard, false);
            play.approach(leader, guard, false);

            verify(speech).sayWithin(guard, 1_000, NpcStringId.INVADER);
            verifyNoMoreInteractions(speech);
        }

        @Test
        void keymaster_shouldCryThroughTheWholeTown_atABlow() {
            final Attackable keymaster = stage.last(KEYMASTER);

            play.attack(leader, keymaster, false);
            play.attack(leader, keymaster, false);

            verify(speech)
                    .sayWithin(
                            keymaster,
                            5_000,
                            NpcStringId.YOU_HAVE_DONE_WELL_IN_FINDING_ME_BUT_I_CANNOT_JUST_HAND_YOU_THE_KEY);
            verifyNoMoreInteractions(speech);
        }

        @Test
        void nobody_shouldCryAtABlow_onceAmaskariIsDead() {
            stage.kill(leader, stage.last(AMASKARI));

            play.attack(leader, guard, false);
            play.attack(leader, stage.last(KEYMASTER), false);

            verifyNoInteractions(speech);
        }

        @Test
        void guard_shouldCryAgain_inItsNextLife() {
            play.approach(leader, guard, false);

            WorldLoopExtension.runInPass(() -> Lives.end(guard));
            play.approach(leader, guard, false);

            verify(speech, times(2)).say(guard, NpcStringId.INVADER);
        }

        @Test
        void amaskari_shouldStandWhereTheCallerIs_25SecondsLater() {
            final Attackable amaskari = amaskari(1_000);
            play.approach(leader, guard, false);

            play.pass(UNTIL_AMASKARI_COMES.minus(A_MOMENT));
            isBrought(0, amaskari);
            play.pass(A_MOMENT);

            verify(movements).teleport(amaskari, new Location(1, 2, 3));
            verify(speech)
                    .say(amaskari, NpcStringId.I_LL_MAKE_YOU_FEEL_SUFFERING_LIKE_A_FLAME_THAT_IS_NEVER_EXTINGUISHED);
        }

        @ParameterizedTest(name = "{0}, {1} away, drawn {2}: {3}")
        @CsvSource({
            "sight, 1000, 24, 1",
            "sight, 1001, 24, 0",
            "sight, 1000, 25, 0",
            "blow, 1000, 24, 1",
            "blow, 1001, 24, 0",
            "blow, 1000, 25, 0",
            "blow at the keymaster, 5000, 24, 1",
            "blow at the keymaster, 5001, 24, 0"
        })
        void amaskari_shouldComeByChance_whenSheIsNear(String why, int distance, int drawn, int times) {
            final Attackable amaskari = amaskari(distance);
            when(dice.nextInt(1_000)).thenReturn(drawn);

            switch (why) {
                case "sight" -> play.approach(leader, guard, false);
                case "blow" -> play.attack(leader, guard, false);
                default -> play.attack(leader, stage.last(KEYMASTER), false);
            }
            play.pass(UNTIL_AMASKARI_COMES);

            isBrought(times, amaskari);
        }

        @Test
        void amaskari_shouldComeOnce_toTheLastWhoHasCalled() {
            final Attackable amaskari = amaskari(1_000);
            final Attackable first = stage.npcs(GUARD).findFirst().orElseThrow();
            play.approach(leader, first, false);
            play.pass(Duration.ofSeconds(24));

            play.approach(leader, guard, false);
            play.pass(UNTIL_AMASKARI_COMES);

            verify(movements).teleport(amaskari, new Location(1, 2, 3));
            isBrought(1, amaskari);
        }

        @ParameterizedTest(name = "{0} is dead by then")
        @ValueSource(strings = {"the caller", "Amaskari"})
        void amaskari_shouldNotCome_when(String who) {
            final Attackable amaskari = amaskari(1_000);
            play.approach(leader, guard, false);

            when((who.equals("Amaskari") ? amaskari : guard).isDead()).thenReturn(true);
            play.pass(UNTIL_AMASKARI_COMES);

            isBrought(0, amaskari);
        }

        /** Without a draw: the news of her kill comes later than her death. */
        @Test
        void amaskari_shouldNotBeCalled_onceSheHasDied() {
            when(amaskari(1_000).isDead()).thenReturn(true);

            play.attack(leader, guard, false);

            verify(speech).sayWithin(guard, 1_000, NpcStringId.INVADER);
            verify(dice, never()).nextInt(anyInt());
        }
    }

    @Nested
    class Tombstone {
        private static final Duration UNTIL_THE_WAY_OPENS = Duration.ofSeconds(285);
        private Attackable tombstone;

        @BeforeEach
        void findIt() {
            enter();
            tombstone = stage.last(TOMBSTONE);
            when(items.has(leader, KEY)).thenReturn(true);
        }

        private void isRefused(String page) {
            play.talk(leader, tombstone);

            assertThat(play.pagesOf(leader)).last().isEqualTo(page);
        }

        @Test
        void tombstone_shouldNameTheFirstThatIsMissing() {
            final Party party = leader.getParty();
            when(leader.getParty()).thenReturn(null);
            when(items.has(leader, KEY)).thenReturn(false);
            when(member.getX()).thenReturn(301);
            isRefused("32343-02.htm");
            when(leader.getParty()).thenReturn(party);
            isRefused("32343-02a.htm");
            when(items.has(leader, KEY)).thenReturn(true);
            isRefused("32343-02b.htm");

            when(member.getX()).thenReturn(300);
            stage.put(member, 0);
            isRefused("32343-02b.htm");

            verify(items, never()).take(any(), anyInt(), anyLong());
            verify(stage.dungeon(), never()).setDuration(anyInt());
        }

        @Test
        void tombstone_shouldTakeOneKeyOfARun() {
            when(member.getX()).thenReturn(300);

            play.talk(leader, tombstone);
            play.talk(leader, tombstone);

            assertThat(play.pagesOf(leader)).containsExactly("32343-02d.htm", "32343-02c.htm");
            verify(items).take(leader, KEY, 1);
            verify(stage.dungeon()).setDuration(300_000);
            verify(stage.dungeon()).setEmptyDestroyTime(0);
        }

        @Test
        void party_shouldBeLedOn_285SecondsLater_withoutTheDeadAndThoseOutside() {
            final Player dead = stage.player("Selina");
            final Player outside = stage.player("Darius");
            final int run = stage.dungeon().getId();
            WorldLoopExtension.runInPass(() ->
                    List.of(dead, outside).forEach(InstanceManager.getInstance().getWorld(run)::addAllowed));
            stage.put(dead, run);
            when(dead.isDead()).thenReturn(true);
            play.talk(leader, tombstone);

            play.pass(UNTIL_THE_WAY_OPENS.minus(A_MOMENT));
            verifyNoInteractions(movements);
            play.pass(A_MOMENT);

            final Location beforeTheCitadel = new Location(16_262, 283_651, -9_700);
            verify(movements).teleportNear(leader, beforeTheCitadel);
            verify(movements).teleportNear(member, beforeTheCitadel);
            verifyNoMoreInteractions(movements);
            assertThat(WorldLoopExtension.<List<Player>>callInPass(
                            () -> InstanceManager.getInstance().getWorld(run).getAllowed()))
                    .containsExactly(dead, outside);
        }
    }
}
