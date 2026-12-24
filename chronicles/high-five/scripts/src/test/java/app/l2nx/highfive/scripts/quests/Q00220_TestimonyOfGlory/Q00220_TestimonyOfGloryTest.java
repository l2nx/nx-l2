/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00220_TestimonyOfGlory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.message.view.RadarChanged;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00220_TestimonyOfGloryTest {
    private static final String NAME = "Q00220_TestimonyOfGlory";
    private static final int VOKIAN = 30514;
    private static final int MANAKIA = 30515;
    private static final int KAKAI = 30565;
    private static final int TANAPI = 30571;
    private static final int VOLTAR = 30615;
    private static final int KEPRA = 30616;
    private static final int HARAK = 30618;
    private static final int DRIKO = 30619;
    private static final int CHIANTA = 30642;
    private static final int DRONE = 20234;
    private static final int RAGNA_OVERLORD = 20778;
    private static final int PASHIKA = 27080;
    private static final int VULTUS = 27081;
    private static final int REVENANT = 27086;
    private static final int MARK = 3203;
    private static final int ORDER = 3204;
    private static final int ORDER_2 = 3208;
    private static final int NECKLACE = 3209;
    private static final int[] SCEPTERS = {3211, 3212, 3213, 3214, 3215};
    private static final int SCEPTER_OF_BREKA = 3211;
    private static final int SCEPTER_OF_VUKU = 3213;
    private static final int THIRD_ORDER = 3217;
    private static final int SKULL = 3218;
    private static final int TIMAK_HEAD = 3219;
    private static final int BOX = 3220;
    private static final int PASHIKAS_HEAD = 3221;
    private static final int VULTUS_HEAD = 3222;
    private static final int GLOVE_OF_VOLTAR = 3223;
    private static final int ENKU_HEAD = 3224;
    private static final int GLOVE_OF_KEPRA = 3225;
    private static final int LETTER_TO_BREKA = 3228;
    private static final int LETTER_TO_ENKU = 3229;
    private static final int CONTRACT = 3233;
    private static final int HUSK = 3234;
    private static final int TANAPIS_ORDER = 3235;
    private static final int SCEPTER_OF_TANTOS = 3236;
    private static final int RITUAL_BOX = 3237;
    private static final int DIAMOND = 7562;
    private static final int ADENA = 57;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Speech speech = mock(Speech.class);
    private final List<Attackable> called = new ArrayList<>();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        when(spawns.spawnNear(anyInt(), any())).thenAnswer(call -> {
            final Attackable npc = play.npc(call.getArgument(0));
            called.add(npc);
            return npc;
        });
        play = new ScriptPlay(new Q00220_TestimonyOfGlory(quests, bag, spawns, ai, ScriptPlay.timers(), speech));
        player = player(11);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "{0}, level {1}, second class {2}")
    @CsvSource({
        "HUMAN, 37, true, 30514-01.html",
        "ORC, 36, true, 30514-02.html",
        "ORC, 37, false, 30514-01a.html",
        "ORC, 37, true, 30514-03.htm"
    })
    void vokian_shouldAskForAnOrcOfLevel37WithASecondClass(Race race, int level, boolean second, String page) {
        be(race, level, second);

        play.talk(player, VOKIAN);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void yes_shouldGiveTheOrderAndTheDiamonds() {
        be(Race.ORC, 37, true);

        play.click(player, VOKIAN, "ACCEPT");
        play.click(player, VOKIAN, "ACCEPT");

        assertThat(bag.content()).isEqualTo(Map.of(ORDER, 1L, DIAMOND, 109L));
        assertThat(play.pagesOf(player)).containsExactly("30514-05a.htm");
    }

    @ParameterizedTest(name = "at step {0} the monster {1}")
    @CsvSource({
        "1, 20563, 3205",
        "1, 20192, 3206",
        "1, 20193, 3206",
        "1, 20550, 3207",
        "6, 20583, 3219",
        "6, 20584, 3219",
        "6, 20585, 3219",
        "6, 20586, 3219",
        "6, 20587, 3219",
        "6, 20588, 3219",
        "6, 20601, 3218",
        "6, 20602, 3218"
    })
    void prey_shouldGiveItsTrophy_forCertain(int step, int monster, int trophy) {
        startedAt(step);

        play.kill(player, monster);

        assertThat(bag.content()).isEqualTo(Map.of(trophy, 1L));
        assertThat(bag.chanceOf(trophy)).isEqualTo(1.0);
    }

    @ParameterizedTest(name = "the proof {0} is missing")
    @CsvSource({"3205, 20563", "3206, 20192", "3207, 20550"})
    void vokian_shouldWaitForTenOfEachProof(int missing, int monster) {
        startedAt(1);
        bag.with(3205, 10).with(3206, 10).with(3207, 10).takeAll(player, missing);

        kill(monster, 9);
        play.talk(player, VOKIAN);
        assertThat(step()).isEqualTo(1);
        kill(monster, 1);
        assertThat(step()).isEqualTo(2);
        talkTwice(VOKIAN);

        assertThat(play.pagesOf(player)).containsExactly("30514-06.html", "30514-08.html", "30514-09.html");
        assertThat(bag.content()).isEqualTo(Map.of(ORDER_2, 1L, NECKLACE, 1L));
        assertThat(step()).isEqualTo(3);
    }

    @ParameterizedTest(name = "the link {1} of the envoy {0}")
    @CsvSource({
        "30515, 30515-04.html, 3228, 3223, 3211, 30515-03.html, 30515-04.html, 30515-02.html",
        "30515, 30515-05.html, 3229, 3225, 3212, 30515-06.html, 30515-07.html, 30515-05.html",
        "30501, 30501-02.html, 3230, 3233, 3213, 30501-03.html, 30501-04.html, 30501-02.html",
        "30501, 30501-05.html, 3231, 3227, 3214, 30501-06.html, 30501-07.html, 30501-05.html"
    })
    void envoy_shouldWriteOneLetter_andAnotherOnlyWhenAllIsLost(
            int envoy, String link, int letter, int pledge, int scepter, String first, String again, String won) {
        startedAt(4);

        clickTwice(envoy, link);
        assertThat(bag.content()).isEqualTo(Map.of(letter, 1L));
        bag.with(pledge, 1).takeAll(player, letter);
        play.click(player, envoy, link);
        assertThat(bag.content()).isEqualTo(Map.of(pledge, 1L));
        bag.with(scepter, 1).takeAll(player, pledge);
        play.click(player, envoy, link);
        assertThat(bag.content()).isEqualTo(Map.of(scepter, 1L));
        bag.takeAll(player, scepter);
        play.click(player, envoy, link);

        assertThat(bag.content()).isEqualTo(Map.of(letter, 1L));
        assertThat(play.pagesOf(player)).containsExactly(first, again, again, won, first);
    }

    @Test
    void manakia_shouldShowTheWayToWhereKepraStands() {
        startedAt(4);

        play.click(player, MANAKIA, "30515-05.html");

        verify(player.getPort())
                .emit(RadarChanged.builder()
                        .change(RadarChanged.Change.ARROW_SHOWN)
                        .x(19815)
                        .y(189703)
                        .z(-3032)
                        .build());
    }

    @Test
    void arrow_shouldGoOut_alsoForWhoComesWithoutALetter() {
        startedAt(4);
        bag.with(PASHIKAS_HEAD, 1).with(VULTUS_HEAD, 1);
        play.click(player, MANAKIA, "30515-04.html");

        play.talk(player, VOLTAR);

        verify(player.getPort())
                .emit(RadarChanged.builder()
                        .change(RadarChanged.Change.ARROW_REMOVED)
                        .x(80100)
                        .y(119991)
                        .z(-2264)
                        .build());
    }

    @ParameterizedTest(name = "first the son {0}")
    @CsvSource({"0, 1", "1, 0"})
    void voltar_shouldGiveTheScepter_forBothOfHisSons(int first, int second) {
        startedAt(4);
        bag.with(LETTER_TO_BREKA, 1);
        final Attackable voltar = play.npc(VOLTAR);

        play.click(player, voltar, "30615-04.html");
        play.click(player, voltar, "30615-04.html");
        assertThat(called).extracting(Attackable::getId).containsExactly(PASHIKA, VULTUS);
        verify(ai).attack(called.get(0), player);
        verify(ai).attack(called.get(1), player);
        die(called.get(first));
        play.talk(player, voltar);
        die(called.get(second));
        assertThat(bag.content()).isEqualTo(Map.of(PASHIKAS_HEAD, 1L, VULTUS_HEAD, 1L));
        play.talk(player, voltar);
        play.talk(player, voltar);

        assertThat(play.pagesOf(player))
                .containsExactly("30615-04.html", "noquest.htm", "30615-05.html", "30615-06.html", "30615-07.html");
        assertThat(called).hasSize(2);
        assertThat(bag.content()).isEqualTo(Map.of(SCEPTER_OF_BREKA, 1L));
        assertThat(step()).isEqualTo(4);
    }

    @ParameterizedTest(name = "the chief {0}")
    @CsvSource({
        "30616, 30616-04.html, 3229, 27082, 4, 3225, 3224, 3212, 30616-06.html, 30616-07.html",
        "30617, 30617-03.html, 3231, 27083, 2, 3227, 3226, 3214, 30617-05.html, 30617-06.html"
    })
    void chief_shouldGiveTheScepter_whenAllHisGuardsAreDead(
            int chief,
            String link,
            int letter,
            int guard,
            int guards,
            int pledge,
            int head,
            int scepter,
            String defeated,
            String settled) {
        startedAt(4);
        bag.with(letter, 1);

        play.click(player, chief, link);
        assertThat(called).hasSize(guards).allMatch(npc -> npc.getId() == guard);
        called.stream().skip(1).forEach(this::die);
        assertThat(bag.content()).isEqualTo(Map.of(pledge, 1L, head, guards - 1L));
        die(called.getFirst());
        assertThat(bag.content()).isEqualTo(Map.of(head, (long) guards));
        talkTwice(chief);

        assertThat(play.pagesOf(player)).containsExactly(link, defeated, settled);
        assertThat(bag.content()).isEqualTo(Map.of(scepter, 1L));
    }

    @Test
    void kepra_shouldSendAsManyAsAreMissing_onceTheOthersAreGone() {
        startedAt(4);
        bag.with(LETTER_TO_ENKU, 1);
        final Attackable kepra = play.npc(KEPRA);
        play.click(player, kepra, "30616-04.html");
        die(called.getFirst());

        play.talk(player, kepra);
        assertThat(called).hasSize(4);
        called.forEach(guard -> when(guard.isDecayed()).thenReturn(true));
        play.talk(player, kepra);

        assertThat(called).hasSize(7);
        assertThat(bag.content()).isEqualTo(Map.of(GLOVE_OF_KEPRA, 1L, ENKU_HEAD, 1L));
    }

    @Test
    void fighter_shouldBelongToWhoHasChallengedTheChief_whoeverOfThePartyKills() {
        startedAt(4);
        bag.with(LETTER_TO_BREKA, 1);
        play.click(player, VOLTAR, "30615-04.html");
        final Player other = player(12);
        play.startQuest(other, NAME, 4);
        final Attackable pashika = called.getFirst();

        play.kill(other, pashika);
        assertThat(bag.content()).isEqualTo(Map.of(GLOVE_OF_VOLTAR, 1L));
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(other, player)))
                .when(party)
                .collectMembers(any());
        when(other.getParty()).thenReturn(party);
        play.kill(other, pashika);

        assertThat(bag.content()).isEqualTo(Map.of(GLOVE_OF_VOLTAR, 1L, PASHIKAS_HEAD, 1L));
    }

    @Test
    void chief_shouldFightTwoPlayersAtOnce() {
        startedAt(4);
        final Player other = player(12);
        play.startQuest(other, NAME, 4);
        final Attackable voltar = play.npc(VOLTAR);
        bag.with(LETTER_TO_BREKA, 1);
        play.click(player, voltar, "30615-04.html");

        play.talk(other, voltar);

        assertThat(called).hasSize(4);
        verify(ai, times(2)).attack(any(), eq(other));
    }

    @Test
    void fighters_shouldLeaveAfter200Seconds_butADeadOneStillCounts() {
        startedAt(4);
        bag.with(LETTER_TO_BREKA, 1);
        play.click(player, VOLTAR, "30615-04.html");
        final Attackable pashika = called.getFirst();
        when(pashika.isDead()).thenReturn(true);

        play.pass(Duration.ofSeconds(199));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(called.get(1));
        verify(spawns, never()).despawn(pashika);
        play.kill(player, pashika);

        assertThat(bag.content()).isEqualTo(Map.of(GLOVE_OF_VOLTAR, 1L, PASHIKAS_HEAD, 1L));
    }

    @Test
    void driko_shouldGiveTheScepterForThirtyHusks() {
        startedAt(4);
        kill(DRONE, 1);
        assertThat(bag.content()).isEmpty();
        bag.with(3230, 1);

        clickTwice(DRIKO, "30619-03.html");
        assertThat(bag.content()).isEqualTo(Map.of(CONTRACT, 1L));
        kill(DRONE, 29);
        play.talk(player, DRIKO);
        kill(DRONE, 2);
        assertThat(bag.content()).isEqualTo(Map.of(CONTRACT, 1L, HUSK, 30L));
        assertThat(bag.chanceOf(HUSK)).isEqualTo(1.0);
        talkTwice(DRIKO);

        assertThat(play.pagesOf(player))
                .containsExactly("30619-03.html", "noquest.htm", "30619-04.html", "30619-05.html", "30619-06.html");
        assertThat(called).isEmpty();
        assertThat(bag.content()).isEqualTo(Map.of(SCEPTER_OF_VUKU, 1L));
    }

    @ParameterizedTest(name = "the last scepter is {0}")
    @CsvSource({
        "3211, 30615, 30615-01.html",
        "3212, 30616, 30616-01.html",
        "3213, 30619, 30619-01.html",
        "3214, 30617, 30617-01.html",
        "3215, 30618, 30618-01.html"
    })
    void chianta_shouldWaitForEachScepter(int missing, int chief, String withoutALetter) {
        startedAt(4);
        for (int scepter : SCEPTERS) {
            bag.with(scepter, 1);
        }
        bag.takeAll(player, missing);

        play.talk(player, chief);
        play.talk(player, CHIANTA);
        play.click(player, CHIANTA, "30642-07.html");
        assertThat(step()).isEqualTo(4);
        bag.with(missing, 1);
        play.talk(player, CHIANTA);
        clickTwice(CHIANTA, "30642-07.html");

        assertThat(play.pagesOf(player))
                .containsExactly(withoutALetter, "30642-04.html", "noquest.htm", "30642-05.html", "30642-07.html");
        assertThat(bag.content()).isEqualTo(Map.of(THIRD_ORDER, 1L));
        assertThat(step()).isEqualTo(6);
    }

    @ParameterizedTest(name = "the last scepter is {0}")
    @CsvSource({"3211, 30615", "3212, 30616", "3213, 30619", "3214, 30617"})
    void lastScepter_shouldSendBackToChianta(int last, int chief) {
        startedAt(4);
        for (int scepter : SCEPTERS) {
            bag.with(scepter, 1);
        }
        bag.with(PASHIKAS_HEAD, 1)
                .with(VULTUS_HEAD, 1)
                .with(ENKU_HEAD, 4)
                .with(3226, 2)
                .with(HUSK, 30);
        bag.takeAll(player, last);

        play.talk(player, chief);

        assertThat(bag.content()).containsEntry(last, 1L);
        assertThat(step()).isEqualTo(5);
    }

    @Test
    void harak_shouldGiveTheScepterForTheLetter() {
        startedAt(4);
        bag.with(3211, 1).with(3212, 1).with(3213, 1).with(3214, 1).with(3232, 1);

        play.talk(player, HARAK);
        clickTwice(HARAK, "30618-03.html");
        play.talk(player, HARAK);

        assertThat(play.pagesOf(player))
                .containsExactly("30618-02.html", "30618-03.html", "noquest.htm", "30618-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(3211, 1L, 3212, 1L, 3213, 1L, 3214, 1L, 3215, 1L));
        assertThat(step()).isEqualTo(5);
    }

    @ParameterizedTest(name = "the heads {0} are missing")
    @CsvSource({"3218, 20601", "3219, 20583"})
    void chianta_shouldWaitForTwentyHeadsOfEachTribe(int missing, int monster) {
        startedAt(6);
        bag.with(SKULL, 20).with(TIMAK_HEAD, 20).takeAll(player, missing);

        kill(monster, 19);
        play.talk(player, CHIANTA);
        assertThat(step()).isEqualTo(6);
        kill(monster, 2);
        assertThat(step()).isEqualTo(7);
        talkTwice(CHIANTA);

        assertThat(play.pagesOf(player)).containsExactly("30642-10.html", "30642-11.html", "30642-12.html");
        assertThat(bag.content()).isEqualTo(Map.of(BOX, 1L));
        assertThat(step()).isEqualTo(8);
    }

    @ParameterizedTest(name = "at step {0}")
    @ValueSource(ints = {6, 7, 8})
    void chiefs_shouldWantToBeLeftAlone_afterTheirDefeat(int step) {
        startedAt(step);

        for (int chief : new int[] {30615, 30616, 30617, 30618, 30619}) {
            play.talk(player, chief);
        }

        assertThat(play.pagesOf(player))
                .containsExactly("30615-08.html", "30616-08.html", "30617-07.html", "30618-05.html", "30619-07.html");
    }

    /** Every handover twice: the second time gives nothing. */
    @Test
    void scepterOfTantos_shouldLeadToKakai_andThePayComesOnce() {
        startedAt(8);
        bag.with(BOX, 1);

        clickTwice(TANAPI, "30571-03.html");
        assertThat(bag.content()).isEqualTo(Map.of(TANAPIS_ORDER, 1L));
        play.talk(player, TANAPI);
        play.kill(player, RAGNA_OVERLORD);
        final Attackable revenant = called.getFirst();
        assertThat(revenant.getId()).isEqualTo(REVENANT);
        die(revenant);
        play.kill(player, revenant);
        play.kill(player, RAGNA_OVERLORD);
        assertThat(called).hasSize(1);
        assertThat(bag.content()).isEqualTo(Map.of(TANAPIS_ORDER, 1L, SCEPTER_OF_TANTOS, 1L));
        assertThat(step()).isEqualTo(10);
        verify(speech).say(any(), eq(NpcStringId.TOO_LATE));
        verify(speech).say(revenant, NpcStringId.I_LL_GET_REVENGE_SOMEDAY);
        play.talk(player, KAKAI);
        talkTwice(TANAPI);
        assertThat(bag.content()).isEqualTo(Map.of(RITUAL_BOX, 1L));
        talkTwice(KAKAI);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30571-03.html",
                        "30571-04.html",
                        "30565-01.html",
                        "30571-05.html",
                        "30571-06.html",
                        "30565-02.html",
                        "noquest.htm");
        assertThat(bag.content()).isEqualTo(Map.of(RITUAL_BOX, 1L, MARK, 1L, ADENA, 262_720L));
        verify(quests).rewardExperience(player, 1_448_226, 96_648);
    }

    @Test
    void lostScepterOfTantos_shouldBeWonAgain() {
        startedAt(10);

        play.talk(player, TANAPI);
        play.kill(player, RAGNA_OVERLORD);
        die(called.getFirst());

        assertThat(play.pagesOf(player)).containsExactly("30571-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(SCEPTER_OF_TANTOS, 1L));
        assertThat(step()).isEqualTo(10);
    }

    @Test
    void ragna_shouldSuspectALackeyOnce() {
        startedAt(9);
        final Attackable ragna = play.npc(RAGNA_OVERLORD);

        play.attack(player(12), ragna, false);
        verify(speech, never()).say(any(), any());
        play.attack(player, ragna, false);
        play.attack(player, ragna, false);

        verify(speech).say(ragna, NpcStringId.IS_IT_A_LACKEY_OF_KAKAI);
    }

    @Test
    void revenant_shouldLamentAtTheFirstBlow_andBelowAThirdOfItsHealth() {
        startedAt(9);
        final Attackable revenant = play.npc(REVENANT);
        when(revenant.getMaxHp()).thenReturn(900);
        when(revenant.getCurrentHp()).thenReturn(300.0);

        play.attack(player, revenant, false);
        play.attack(player, revenant, false);
        verify(speech).say(revenant, NpcStringId.HOW_REGRETFUL_UNJUST_DISHONOR);
        verify(speech, never()).say(revenant, NpcStringId.INDIGNANT_AND_UNFAIR_DEATH);
        when(revenant.getCurrentHp()).thenReturn(299.0);
        play.attack(player, revenant, false);
        play.attack(player, revenant, false);

        verify(speech).say(revenant, NpcStringId.INDIGNANT_AND_UNFAIR_DEATH);
    }

    private void die(Attackable npc) {
        when(npc.isDead()).thenReturn(true);
        play.kill(player, npc);
    }

    private void kill(int monster, int times) {
        for (int kill = 0; kill < times; kill++) {
            play.kill(player, monster);
        }
    }

    private void clickTwice(int npc, String link) {
        play.click(player, npc, link);
        play.click(player, npc, link);
    }

    private void talkTwice(int npc) {
        play.talk(player, npc);
        play.talk(player, npc);
    }

    private void be(Race race, int level, boolean secondClass) {
        when(player.getRace()).thenReturn(race);
        when(player.getLevel()).thenReturn(level);
        when(player.isInCategory(CategoryType.ORC_2ND_GROUP)).thenReturn(secondClass);
    }

    private Player player(int handle) {
        final Player made = play.player();
        when(made.getObjectId()).thenReturn(handle);
        return made;
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
