/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.bosses.SeerUgoros;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00288_HandleWithCare.Q00288_HandleWithCare;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ResourceLock(WorldLoopExtension.LOCK)
class SeerUgorosTest {
    private static final int SEER = 18_863;
    private static final int BATRACOS = 32_740;
    private static final int ABYSS_WEED = 18_867;
    private static final int PASS = 15_496;
    private static final int HIGH_GRADE_SCALE = 15_497;
    private static final int MIDDLE_GRADE_SCALE = 15_498;
    private static final String HANDLE_WITH_CARE = "Q00288_HandleWithCare";
    private static final String TAKE_YOUR_BEST_SHOT = "Q00423_TakeYourBestShot";
    private static final Location INSIDE = new Location(95_984, 85_692, -3_720);
    private static final Location OUTSIDE = new Location(94_763, 83_562, -3_425);
    private static final NpcStringId FAMISHED =
            NpcStringId.LISTEN_OH_TANTAS_THE_BLACK_ABYSS_IS_FAMISHED_FIND_SOME_FRESH_OFFERINGS;

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Spawns spawns = mock(Spawns.class);
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Death death = mock(Death.class);
    private final Speech speech = mock(Speech.class);
    private final Neighbours neighbours = mock(Neighbours.class);
    private final Bag bag = new Bag();
    private final Quests quests = new Quests();
    private final List<Attackable> seers = new ArrayList<>();
    private final List<Npc> gatekeepers = new ArrayList<>();
    /** Whom he has gone for, one after another. */
    private final List<Creature> victims = new ArrayList<>();

    private MockedStatic<World> world;
    private MockedStatic<Health> health;
    private ScriptPlay play;
    private Attackable weed;
    private Player guest;
    private Player next;
    private int nextHandle = 1_000;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new SeerUgoros(
                ScriptPlay.timers(), spawns, movements, ai, casting, death, speech, neighbours, bag, quests));
        WorldLoopExtension.runInPass(() -> {
            ScriptPlay.register(new Q00288_HandleWithCare(quests, bag));
            quests.defineAbandonable(TAKE_YOUR_BEST_SHOT, 423);
        });
        world = mockStatic(World.class);
        health = mockStatic(Health.class);
        guest = player(1);
        next = player(2);
        weed = play.npc(ABYSS_WEED);
        when(neighbours.of(any(), anyInt(), eq(ABYSS_WEED))).thenReturn(List.of(weed));
        when(spawns.spawn(eq(SEER), any())).thenAnswer(_ -> appear(SEER, seers));
        when(spawns.spawn(eq(BATRACOS), any())).thenAnswer(_ -> appear(BATRACOS, gatekeepers));
        when(weed.getObjectId()).thenReturn(ABYSS_WEED);
        world.when(() -> World.findObject(ABYSS_WEED)).thenReturn(weed);
        doAnswer(call -> {
                    victims.add(call.getArgument(1));
                    when(ai.enemyOf(call.getArgument(0))).thenReturn(call.getArgument(1));
                    return null;
                })
                .when(ai)
                .attack(any(), any(), anyInt());
        play.start();
    }

    private <T extends Npc> Attackable appear(int id, List<? super Attackable> among) {
        final Attackable npc = play.npc(id);
        Lives.begin(npc);
        named(npc);
        among.add(npc);
        return npc;
    }

    private void named(Npc npc) {
        final int handle = nextHandle++;
        when(npc.getObjectId()).thenReturn(handle);
        world.when(() -> World.findObject(handle)).thenReturn(npc);
    }

    private Player player(int id) {
        final Player player = play.player();
        when(player.getObjectId()).thenReturn(id);
        world.when(() -> World.getPlayer(id)).thenReturn(player);
        return player;
    }

    @AfterEach
    void close() {
        play.close();
        health.close();
        world.close();
    }

    private void ask(Player player) {
        play.click(player, BATRACOS, "teleportInside");
    }

    /** He appears and receives the guest, who has the quest. */
    private Attackable receive() {
        play.pass(Duration.ofMinutes(1));
        play.startQuest(guest, HANDLE_WITH_CARE, 1);
        bag.with(PASS, 1);
        ask(guest);
        play.pass(Duration.ofSeconds(2));
        return seers.getLast();
    }

    private void waitUntilHeGoesForTheWeed() {
        for (int thought = 0; (thought < 100) && (victims.getLast() != weed); thought++) {
            play.pass(Duration.ofSeconds(3));
        }
        assertThat(victims.getLast()).isSameAs(weed);
    }

    private void slay(Attackable seer) {
        when(seer.isDead()).thenReturn(true);
        play.die(seer);
        play.kill(guest, seer);
    }

    @Test
    void seer_shouldComeAMinuteAfterTheStart_andAMinuteAfterHisDeath() {
        play.pass(Duration.ofMillis(59_900));
        assertThat(seers).isEmpty();
        play.pass(Duration.ofMillis(100));
        assertThat(seers).hasSize(1);

        slay(seers.getFirst());
        play.pass(Duration.ofMillis(59_900));
        assertThat(seers).hasSize(1);
        play.pass(Duration.ofMillis(100));
        assertThat(seers).hasSize(2);
    }

    @Test
    void batracos_shouldLetInOneGuestAtATime_forAPass() {
        ask(guest);
        play.pass(Duration.ofMinutes(1));
        ask(guest);
        assertThat(play.pagesOf(guest)).containsExactly("32740-busy.html", "32740-03.html");
        play.startQuest(guest, TAKE_YOUR_BEST_SHOT, 1);
        ask(guest);
        assertThat(play.pagesOf(guest)).endsWith("32740-busy.html").hasSize(3);
        verify(movements, never()).teleport(any(), any());

        bag.with(PASS, 2);
        ask(guest);
        ask(next);

        verify(movements).teleport(guest, INSIDE);
        verify(movements, never()).teleport(eq(next), any());
        assertThat(play.pagesOf(next)).containsExactly("32740-busy.html");
        assertThat(bag.content()).isEqualTo(Map.of(PASS, 1L));
    }

    /** A game master has put up a second one. */
    private Attackable another() {
        final Attackable another = play.npc(SEER);
        named(another);
        return another;
    }

    @Test
    void guest_shouldComeToTheSeerOfTheRoom_whenThereAreTwo() {
        another();

        final Attackable seer = receive();

        verify(ai).attack(same(seer), same(guest), anyInt());
    }

    @Test
    void weed_shouldBeKeptFromWhoGoesForIt_whenThereAreTwo() {
        final Attackable seer = receive();
        waitUntilHeGoesForTheWeed();
        another();

        play.attack(guest, weed, false);

        verify(speech)
                .say(
                        seer,
                        NpcStringId.NO_HOW_DARE_YOU_STOP_ME_FROM_USING_THE_ABYSS_WEED_DO_YOU_KNOW_WHAT_YOU_HAVE_DONE);
    }

    @Test
    void guest_shouldStay_whenTheSecondSeerDies() {
        receive();

        die(another());

        assertThat(gatekeepers).isEmpty();
        play.pass(Duration.ofMinutes(2));
        assertThat(seers).hasSize(1);
    }

    @Test
    void guest_shouldBeLedOut_andTheSeerComeBack_whenTheSecondOneLives() {
        final Attackable seer = receive();
        another();

        die(seer);

        assertThat(gatekeepers).hasSize(1);
        play.pass(Duration.ofMinutes(1));
        assertThat(seers).hasSize(2);
    }

    @Test
    void seer_shouldComeBackOnce_whenTheSecondOneDiesAfterHim() {
        final Attackable seer = receive();
        final Attackable another = another();
        die(seer);
        play.pass(Duration.ofSeconds(30));

        die(another);

        assertThat(gatekeepers).hasSize(1);
        play.pass(Duration.ofMinutes(2));
        assertThat(seers).hasSize(2);
    }

    private void die(Attackable seer) {
        when(seer.isDead()).thenReturn(true);
        play.die(seer);
    }

    @Test
    void seer_shouldWaitForTheNextGuest_whenHisOwnHasLeftTheGameOrDied() {
        receive();
        when(guest.isDead()).thenReturn(true);
        play.pass(Duration.ofSeconds(1));
        bag.with(PASS, 2);
        ask(next);
        verify(movements).teleport(next, INSIDE);

        play.pass(Duration.ofSeconds(2));
        world.when(() -> World.getPlayer(2)).thenReturn(null);
        play.pass(Duration.ofSeconds(1));
        when(guest.isDead()).thenReturn(false);
        ask(guest);
        verify(movements, times(2)).teleport(guest, INSIDE);
    }

    @Test
    void seer_shouldCallForOfferings_onlyWhileHeHasNoGuestInHisRoom() {
        play.pass(Duration.ofMinutes(1));
        final Attackable seer = seers.getFirst();
        play.pass(Duration.ofMinutes(2));
        verify(speech, times(1)).shout(seer, FAMISHED);

        bag.with(PASS, 1);
        ask(guest);
        when(guest.calculateDistance2D(seer)).thenReturn(2_000.0);
        play.pass(Duration.ofMinutes(2));
        when(guest.calculateDistance2D(seer)).thenReturn(2_001.0);
        play.pass(Duration.ofMinutes(2));
        verify(speech, times(1)).shout(seer, FAMISHED);
        play.pass(Duration.ofMinutes(2));
        verify(speech, times(2)).shout(seer, FAMISHED);
    }

    @Test
    void seer_shouldWelcomeHisGuestAtAWalk_andRunToTheWeedWithoutMagic() {
        final Attackable seer = receive();

        assertThat(victims).containsExactly(guest);
        verify(movements).walk(seer);
        verify(casting).makeReady(eq(seer), any());
        verify(casting, never()).holdBack(any(), any(), any());
        waitUntilHeGoesForTheWeed();
        verify(casting).holdBack(eq(seer), any(), eq(Duration.ofSeconds(100)));
        final int before = victims.size();
        play.pass(Duration.ofMinutes(1));
        assertThat(victims).as("he waits until it is gone").hasSize(before);
    }

    @Test
    void seer_shouldTurnToHisGuest_andLeaveTheWeed_whenHeCannotGetToIt() {
        final Attackable seer = receive();
        waitUntilHeGoesForTheWeed();

        when(ai.enemyOf(seer)).thenReturn(null);
        play.pass(Duration.ofSeconds(3));
        assertThat(victims.getLast()).isSameAs(guest);
        play.pass(Duration.ofMinutes(1));

        assertThat(victims.stream().filter(victim -> victim == weed)).hasSize(1);
    }

    @Test
    void eatenWeed_shouldHealHim_andSpoilTheScale() {
        final Attackable seer = receive();
        when(seer.getMaxHp()).thenReturn(1_000);
        waitUntilHeGoesForTheWeed();

        when(weed.isDead()).thenReturn(true);
        play.die(weed);
        play.pass(Duration.ofSeconds(1));
        health.verify(() -> Health.giveHp(seer, 200.0));
        slay(seer);

        assertThat(bag.content()).isEqualTo(Map.of(MIDDLE_GRADE_SCALE, 1L));
        assertThat(play.stepOf(guest, HANDLE_WITH_CARE)).isEqualTo(2);
    }

    @Test
    void weedOfTheGuestBefore_shouldNotSpoilTheScaleOfTheNext() {
        final Attackable seer = receive();
        waitUntilHeGoesForTheWeed();
        when(weed.isDead()).thenReturn(true);
        play.die(weed);
        play.pass(Duration.ofSeconds(1));
        when(guest.isDead()).thenReturn(true);
        play.pass(Duration.ofSeconds(3));
        when(guest.isDead()).thenReturn(false);

        bag.with(PASS, 1);
        ask(guest);
        slay(seer);

        assertThat(bag.content()).isEqualTo(Map.of(HIGH_GRADE_SCALE, 1L));
    }

    @Test
    void weed_shouldWitherFromTheFirstBlow_andKeepTheScaleWhole() {
        final Attackable seer = receive();
        waitUntilHeGoesForTheWeed();

        play.attack(guest, weed, false);
        verify(death).kill(weed, guest);
        play.die(weed);
        play.pass(Duration.ofMillis(500));
        slay(seer);

        assertThat(bag.content()).isEqualTo(Map.of(HIGH_GRADE_SCALE, 1L));
        assertThat(play.stepOf(guest, HANDLE_WITH_CARE)).isEqualTo(3);
        health.verify(() -> Health.giveHp(any(), anyDouble()), never());
    }

    /** The script hears of a blow after the pass in which it fell. */
    @Test
    void weed_shouldNotCountAsEaten_whenTheBlowOfTheGuestKillsIt() {
        final Attackable seer = receive();
        waitUntilHeGoesForTheWeed();

        when(weed.isDead()).thenReturn(true);
        play.die(weed);
        play.attack(guest, weed, false);
        play.pass(Duration.ofSeconds(1));

        verify(speech)
                .say(
                        seer,
                        NpcStringId.NO_HOW_DARE_YOU_STOP_ME_FROM_USING_THE_ABYSS_WEED_DO_YOU_KNOW_WHAT_YOU_HAVE_DONE);
        verify(death, never()).kill(any(), any());
        health.verify(() -> Health.giveHp(any(), anyDouble()), never());
    }

    @Test
    void otherWeed_shouldWitherWithoutAWordOfHis() {
        play.pass(Duration.ofMinutes(1));

        play.attack(guest, weed, false);

        verify(death).kill(weed, guest);
        verify(speech, never()).say(any(), any());
    }

    @Test
    void scale_shouldBeGivenOnce_andOnlyToWhoWasLetIn() {
        play.pass(Duration.ofMinutes(1));
        play.startQuest(guest, HANDLE_WITH_CARE, 1);
        slay(seers.getFirst());
        assertThat(bag.content()).isEmpty();

        play.pass(Duration.ofMinutes(1));
        bag.with(PASS, 1);
        ask(guest);
        slay(seers.getLast());
        play.kill(guest, seers.getLast());
        assertThat(bag.content()).isEqualTo(Map.of(HIGH_GRADE_SCALE, 1L));
    }

    @Test
    void everybodyInTheRoom_shouldBeShownOut_beforeTheNextSeerComes() {
        play.pass(Duration.ofMinutes(1));
        doAnswer(call -> {
                    call.<Consumer<Player>>getArgument(3).accept(guest);
                    return null;
                })
                .when(neighbours)
                .forEach(any(), eq(2_000), eq(Player.class), any());
        slay(seers.getFirst());
        clearInvocations(movements);
        final Npc batracos = gatekeepers.getFirst();
        play.click(next, batracos, "teleport_back");
        verify(movements).teleport(next, OUTSIDE);

        play.pass(Duration.ofMillis(49_900));
        verify(movements, never()).teleport(eq(guest), any());
        play.pass(Duration.ofMillis(100));
        verify(movements).teleport(guest, OUTSIDE);
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(10));
        verify(spawns).despawn(batracos);
    }
}
