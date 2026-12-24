/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00229_TestOfWitchcraft;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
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
class Q00229_TestOfWitchcraftTest {
    private static final String NAME = "Q00229_TestOfWitchcraft";
    private static final int LARA = 30063;
    private static final int ALEXANDRIA = 30098;
    private static final int IKER = 30110;
    private static final int VADIN = 30188;
    private static final int NESTLE = 30314;
    private static final int VASPER = 30417;
    private static final int LEOPOLD = 30435;
    private static final int KAIRA = 30476;
    private static final int ORIM = 30630;
    private static final int EVERT = 30633;
    private static final int WYRM = 20557;
    private static final int TAMLIN_ORC = 20601;
    private static final int REVENANT = 27099;
    private static final int MERCENARY = 27100;
    private static final int ZERUEL = 27101;
    private static final int SWORD = 3029;
    private static final int MARK = 3307;
    private static final int DIAGRAM = 3308;
    private static final int BOOK = 3309;
    private static final int LIST = 3310;
    private static final int FANG = 3311;
    private static final int CHARM = 3312;
    private static final int HEARTSTONE = 3313;
    private static final int JOURNAL = 3316;
    private static final int GEM_1 = 3317;
    private static final int GEM_2 = 3318;
    private static final int GEM_3 = 3319;
    private static final int GEM_4 = 3320;
    private static final int GEM_5 = 3321;
    private static final int GEM_6 = 3322;
    private static final int BRIMSTONE_1 = 3323;
    private static final int INSTRUCTIONS = 3324;
    private static final int LETTER_1 = 3325;
    private static final int LETTER_2 = 3326;
    private static final int VASPERS_LETTER = 3327;
    private static final int CRUCIFIX = 3328;
    private static final int ORC_AMULET = 3329;
    private static final int SANCTIONS = 3330;
    private static final int IKERS_AMULET = 3331;
    private static final int CRYSTAL = 3332;
    private static final int KEY = 3333;
    private static final int BIND_CRYSTAL = 3334;
    private static final int BRIMSTONE_2 = 3335;
    private static final int DIAMOND = 7562;
    private static final int ADENA = 57;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);
    private final List<Attackable> called = new ArrayList<>();
    private final Map<Integer, Attackable> residents = new HashMap<>();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        when(spawns.spawnNear(anyInt(), any())).thenAnswer(call -> call(call.getArgument(0)));
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> call(call.getArgument(0)));
        doAnswer(call -> {
                    when(call.<Npc>getArgument(0).isDecayed()).thenReturn(true);
                    return null;
                })
                .when(spawns)
                .despawn(any());
        play = new ScriptPlay(new Q00229_TestOfWitchcraft(quests, bag, spawns, ScriptPlay.timers(), speech));
        player = player(11);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "{0} of level {1}")
    @CsvSource({
        "CLERIC, 39, 30630-01.htm",
        "WIZARD, 38, 30630-02.htm",
        "WIZARD, 39, 30630-03.htm",
        "KNIGHT, 39, 30630-05.htm",
        "PALUS_KNIGHT, 39, 30630-05.htm"
    })
    void orim_shouldAskWizardsAndKnightsOfLevel39(PlayerClass type, int level, String page) {
        be(type, level);

        play.talk(player, ORIM);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"WIZARD, 122", "KNIGHT, 104", "PALUS_KNIGHT, 104"})
    void yes_shouldGiveTheDiagramAndTheDiamonds(PlayerClass type, long diamonds) {
        be(type, 39);

        clickTwice(ORIM, "ACCEPT");

        assertThat(bag.content()).isEqualTo(Map.of(DIAGRAM, 1L, DIAMOND, diamonds));
        assertThat(play.pagesOf(player)).containsExactly("30630-08a.htm");
    }

    @ParameterizedTest(name = "the monster {0}")
    @CsvSource({
        "20557, 3311",
        "20565, 3313",
        "20577, 3312",
        "20578, 3312",
        "20579, 3312",
        "20580, 3312",
        "20581, 3312",
        "20582, 3312"
    })
    void material_shouldComeFromItsMonster_upTo20_withTheListOnly(int monster, int material) {
        startedAt(2);

        play.kill(player, monster);
        assertThat(bag.content()).isEmpty();
        bag.with(LIST, 1);
        kill(monster, 2);
        assertThat(bag.count(player, material)).isEqualTo(2);
        kill(monster, 19);

        assertThat(bag.content()).isEqualTo(Map.of(LIST, 1L, material, 20L));
        assertThat(bag.chanceOf(material)).isEqualTo(1.0);
    }

    @ParameterizedTest(name = "one of the material {0} is missing")
    @ValueSource(ints = {FANG, CHARM, HEARTSTONE})
    void iker_shouldWaitForAllMaterials(int missing) {
        startedAt(2);
        bag.with(LIST, 1).with(FANG, 20).with(CHARM, 20).with(HEARTSTONE, 20);
        bag.take(player, missing, 1);

        play.talk(player, IKER);
        bag.with(missing, 1);
        talkTwice(IKER);

        assertThat(play.pagesOf(player)).containsExactly("30110-04.htm", "30110-05.htm", "30110-06.htm");
        assertThat(bag.content()).isEqualTo(Map.of(GEM_1, 1L));
        assertThat(step()).isEqualTo(2);
    }

    /** Each link and each talk twice: the second time gives nothing. */
    @Test
    void gems_shouldBeGatheredFromTheirOwners() {
        startedAt(1);
        bag.with(DIAGRAM, 1);

        clickTwice(ALEXANDRIA, "30098-03.htm");
        assertThat(step()).isEqualTo(2);
        clickTwice(IKER, "30110-03.htm");
        kill(WYRM, 20);
        kill(20_565, 20);
        kill(20_577, 20);
        talkTwice(IKER);
        clickTwice(LARA, "30063-02.htm");
        kill(REVENANT, 2);
        clickTwice(NESTLE, "30314-02.htm");
        clickTwice(LEOPOLD, "30435-02.htm");
        kill(MERCENARY, 2);
        assertThat(bag.content()).isEqualTo(Map.of(BOOK, 1L, GEM_1, 1L, GEM_3, 1L, JOURNAL, 1L, GEM_4, 1L, GEM_5, 1L));
        kill(MERCENARY, 2);
        assertThat(step()).isEqualTo(2);
        clickTwice(KAIRA, "30476-02.htm");

        assertThat(step()).isEqualTo(3);
        assertThat(bag.content())
                .isEqualTo(Map.of(BOOK, 1L, GEM_1, 1L, GEM_2, 1L, GEM_3, 1L, GEM_4, 1L, GEM_5, 1L, GEM_6, 1L));
    }

    @ParameterizedTest(name = "the monster {0} has the last gem")
    @CsvSource({"27099, 3319, 3314", "27100, 3322, 3316"})
    void lastGemOfAMonster_shouldSendBackToOrim(int monster, int gem, int paper) {
        startedAt(2);
        haveAllGemsBut(gem);
        bag.with(paper, 1);

        play.kill(player, monster);

        assertThat(step()).isEqualTo(3);
        assertThat(bag.content()).doesNotContainKey(paper).containsEntry(gem, 1L);
    }

    @ParameterizedTest(name = "without the gem {0}")
    @ValueSource(ints = {GEM_4, GEM_5, GEM_6})
    void lostGemOfTheMercenaries_shouldBeFoundAgain(int lost) {
        startedAt(3);
        haveAllGemsBut(lost);

        play.talk(player, LEOPOLD);
        kill(MERCENARY, 2);
        play.talk(player, LEOPOLD);

        assertThat(play.pagesOf(player)).containsExactly("30435-03.htm", "30435-04.htm");
        assertThat(bag.count(player, lost)).isEqualTo(1);
        assertThat(bag.content()).doesNotContainKey(JOURNAL).hasSize(6);
        assertThat(step()).isEqualTo(3);
    }

    @ParameterizedTest(name = "without the gem {0}")
    @ValueSource(ints = {GEM_1, GEM_2, GEM_3, GEM_4, GEM_5, GEM_6})
    void box_shouldOpen_withAllSixGemsOnly(int missing) {
        startedAt(3);
        haveAllGemsBut(missing);

        play.talk(player, ORIM);
        play.click(player, ORIM, "30630-14.htm");
        assertThat(called).isEmpty();
        assertThat(bag.content()).hasSize(5);
        bag.with(missing, 1);
        play.talk(player, ORIM);
        clickTwice(ORIM, "30630-14.htm");

        assertThat(play.pagesOf(player)).containsExactly("30630-10.htm", "noquest.htm", "30630-11.htm", "30630-14.htm");
        assertThat(bag.content()).isEqualTo(Map.of(BRIMSTONE_1, 1L));
        assertThat(called).extracting(Npc::getId).containsExactly(ZERUEL);
        assertThat(step()).isEqualTo(4);
    }

    @Test
    void demon_shouldFleeFromWhoHasFreedHim_only() {
        final Player other = player(12);
        play.startQuest(other, NAME, 4);
        freeTheDemon();
        final Attackable demon = called.getFirst();

        play.attack(other, demon, false);
        verify(spawns, never()).despawn(any());
        assertThat(play.stepOf(other, NAME)).isEqualTo(4);
        play.attack(player, demon, false);

        verify(speech).say(demon, NpcStringId.I_LL_TAKE_YOUR_LIVES_LATER);
        verify(spawns).despawn(demon);
        assertThat(step()).isEqualTo(5);
    }

    @Test
    void demon_shouldLeaveAfterTenMinutes_andTheQuestGoesOn() {
        freeTheDemon();

        play.pass(Duration.ofMinutes(10).minusSeconds(1));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(called.getFirst());
        play.talk(player, ORIM);
        clickTwice(ORIM, "30630-16.htm");

        assertThat(play.pagesOf(player)).endsWith("30630-15.htm", "30630-16.htm");
        assertThat(bag.content()).isEqualTo(Map.of(INSTRUCTIONS, 1L, LETTER_1, 1L, LETTER_2, 1L));
        assertThat(step()).isEqualTo(6);
    }

    @ParameterizedTest(name = "the crystal first: {0}")
    @ValueSource(booleans = {true, false})
    void swordAndCrystal_shouldBeBorrowedInAnyOrder(boolean crystalFirst) {
        startedAt(6);
        bag.with(LETTER_1, 1).with(LETTER_2, 1);

        if (crystalFirst) {
            clickTwice(IKER, "30110-08.htm");
        }
        clickTwice(VASPER, "30417-03.htm");
        assertThat(bag.count(player, VASPERS_LETTER)).isEqualTo(1);
        kill(TAMLIN_ORC, 1);
        talkTwice(VADIN);
        kill(TAMLIN_ORC, 19);
        play.talk(player, VADIN);
        assertThat(bag.count(player, ORC_AMULET)).isEqualTo(19);
        assertThat(bag.count(player, CRUCIFIX)).isEqualTo(1);
        kill(20_602, 2);
        assertThat(bag.count(player, ORC_AMULET)).isEqualTo(20);
        assertThat(bag.chanceOf(ORC_AMULET)).isEqualTo(0.5);
        talkTwice(VADIN);
        assertThat(bag.count(player, SANCTIONS)).isEqualTo(1);
        talkTwice(VASPER);
        if (!crystalFirst) {
            assertThat(step()).isEqualTo(6);
            clickTwice(IKER, "30110-08.htm");
        }

        assertThat(step()).isEqualTo(7);
        assertThat(bag.content()).isEqualTo(Map.of(SWORD, 1L, CRYSTAL, 1L, IKERS_AMULET, 1L));
    }

    @Test
    void lostPapers_shouldBeGivenAgain_onlyByWhoGaveTheLastOne() {
        startedAt(6);

        talkTwice(ORIM);
        assertThat(bag.content()).isEqualTo(Map.of(LETTER_1, 1L, LETTER_2, 1L));
        play.click(player, VASPER, "30417-03.htm");
        bag.takeAll(player, VASPERS_LETTER);
        talkTwice(VASPER);
        assertThat(bag.count(player, VASPERS_LETTER)).isEqualTo(1);
        play.talk(player, VADIN);
        bag.takeAll(player, CRUCIFIX);
        talkTwice(VADIN);
        assertThat(bag.count(player, CRUCIFIX)).isEqualTo(1);
        bag.with(ORC_AMULET, 20);
        play.talk(player, VADIN);
        bag.takeAll(player, SANCTIONS);
        talkTwice(VADIN);
        play.talk(player, ORIM);

        assertThat(bag.content()).isEqualTo(Map.of(LETTER_2, 1L, SANCTIONS, 1L));
    }

    @ParameterizedTest(name = "without the item {0}")
    @CsvSource({"3029, 30417, 30417-06.htm", "3332, 30110, 30110-09.htm"})
    void evert_shouldBeUnmaskedWithSwordAndCrystal(int lost, int lender, String page) {
        startedAt(8);
        bag.with(SWORD, 1).with(CRYSTAL, 1).takeAll(player, lost);

        play.talk(player, resident(EVERT));
        play.click(player, resident(EVERT), "30633-02.htm");
        assertThat(called).isEmpty();
        play.talk(player, lender);
        play.talk(player, lender);
        play.talk(player, resident(EVERT));
        clickTwice(EVERT, "30633-02.htm");

        assertThat(play.pagesOf(player))
                .containsExactly("noquest.htm", "noquest.htm", page, page, "30633-01.htm", "30633-02.htm");
        assertThat(bag.content()).isEqualTo(Map.of(SWORD, 1L, CRYSTAL, 1L, BRIMSTONE_2, 1L));
        verify(spawns).spawn(ZERUEL, new Location(13395, 169807, -3708));
        assertThat(step()).isEqualTo(9);
    }

    @Test
    void zeruel_shouldFallToTheSwordOnly_andComeAgain() {
        startedAt(9);
        bag.with(SWORD, 1).with(CRYSTAL, 1).with(BRIMSTONE_2, 1);

        talkTwice(EVERT);
        assertThat(called).hasSize(1);
        when(called.getFirst().isDead()).thenReturn(true);
        play.kill(player, called.getFirst());
        assertThat(step()).isEqualTo(9);
        play.talk(player, resident(EVERT));
        assertThat(called).hasSize(2);
        when(called.getLast().getKillingBlowWeapon()).thenReturn(SWORD);
        play.kill(player, called.getLast());
        play.kill(player, called.getLast());

        assertThat(step()).isEqualTo(10);
        assertThat(bag.content()).isEqualTo(Map.of(SWORD, 1L, KEY, 1L, BIND_CRYSTAL, 1L));
    }

    @Test
    void zeruel_shouldBelongToWhoHasUnmaskedHim_whoeverOfThePartyKills() {
        startedAt(9);
        bag.with(CRYSTAL, 1);
        final Player other = player(12);
        play.startQuest(other, NAME, 9);
        play.talk(player, resident(EVERT));
        final Attackable zeruel = called.getFirst();
        when(zeruel.getKillingBlowWeapon()).thenReturn(SWORD);

        play.kill(other, zeruel);
        assertThat(bag.content()).isEqualTo(Map.of(CRYSTAL, 1L));
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(other, player)))
                .when(party)
                .collectMembers(any());
        when(other.getParty()).thenReturn(party);
        play.kill(other, zeruel);

        assertThat(step()).isEqualTo(10);
        assertThat(play.stepOf(other, NAME)).isEqualTo(9);
        play.talk(other, resident(EVERT));
        assertThat(called).hasSize(2);
    }

    @Test
    void zeruel_shouldWaitForThePlayer_whoLeavesTheGameAndComesBack() {
        startedAt(9);
        play.talk(player, resident(EVERT));
        final Player back = player(11);
        play.startQuest(back, NAME, 9);

        play.talk(back, resident(EVERT));

        assertThat(called).hasSize(1);
    }

    @Test
    void zeruel_shouldNotComeTwice_whileTheKillIsStillToBeTold() {
        startedAt(9);
        play.talk(player, resident(EVERT));
        dieUntold(called.getFirst());

        play.talk(player, resident(EVERT));

        assertThat(called).hasSize(1);
    }

    @Test
    void zeruel_shouldStillCount_whenHeDiesInHisLastSeconds() {
        startedAt(9);
        bag.with(CRYSTAL, 1);
        play.talk(player, resident(EVERT));
        when(called.getFirst().isDead()).thenReturn(true);
        when(called.getFirst().getKillingBlowWeapon()).thenReturn(SWORD);

        play.pass(Duration.ofMinutes(10));
        verify(spawns, never()).despawn(any());
        play.kill(player, called.getFirst());

        assertThat(step()).isEqualTo(10);
    }

    @Test
    void zeruel_shouldFearTheSwordInHand_once() {
        startedAt(9);
        play.talk(player, resident(EVERT));
        final Attackable zeruel = called.getFirst();
        final Weapon sword = mock(Weapon.class);
        when(sword.getId()).thenReturn(SWORD);

        play.attack(player, zeruel, false);
        verify(speech, never()).say(any(), any());
        when(player.getActiveWeaponItem()).thenReturn(sword);
        play.attack(player, zeruel, false);
        play.attack(player, zeruel, false);

        verify(speech).say(zeruel, NpcStringId.THAT_SWORD_IS_REALLY);
    }

    @ParameterizedTest(name = "the monster {0}")
    @CsvSource({"27099, 3314", "27100, 3316"})
    void undead_shouldCryOut_beforeWhoLooksForItsGem(int monster, int paper) {
        startedAt(2);
        final Attackable undead = play.npc(monster);

        play.attack(player, undead, false);
        verify(speech, never()).say(any(), any());
        bag.with(paper, 1);
        play.attack(player, undead, false);
        play.attack(player, undead, false);

        verify(speech).say(undead, NpcStringId.I_ABSOLUTELY_CANNOT_GIVE_IT_TO_YOU_IT_IS_MY_PRECIOUS_JEWEL);
    }

    @Test
    void orim_shouldPayOnce_andNotSendBack() {
        startedAt(7);

        talkTwice(ORIM);
        assertThat(step()).isEqualTo(8);
        startedAt(9);
        play.talk(player, ORIM);
        assertThat(step()).isEqualTo(9);
        startedAt(10);
        play.talk(player, ORIM);
        clickTwice(ORIM, "30630-22.htm");

        assertThat(play.pagesOf(player))
                .containsExactly("30630-18.htm", "30630-18.htm", "30630-18.htm", "30630-19.htm", "30630-22.htm");
        assertThat(bag.content()).isEqualTo(Map.of(MARK, 1L, ADENA, 372_154L));
        verify(quests).rewardExperience(player, 2_058_244, 141_240);
    }

    private void freeTheDemon() {
        startedAt(3);
        haveAllGemsBut(0);
        play.click(player, ORIM, "30630-14.htm");
    }

    /** @param missing 0 for none */
    private void haveAllGemsBut(int missing) {
        for (int gem = GEM_1; gem <= GEM_6; gem++) {
            if (gem != missing) {
                bag.with(gem, 1);
            }
        }
    }

    /** The scripts hear of a kill seconds after the death. */
    private static void dieUntold(Attackable npc) {
        when(npc.isDead()).thenReturn(true);
        when(npc.isKillUntold()).thenReturn(true);
    }

    private Attackable call(int npcId) {
        called.add(play.npc(npcId));
        return called.getLast();
    }

    /** The one who keeps those they have called; {@code play.npc} is another one each time. */
    private Attackable resident(int npcId) {
        return residents.computeIfAbsent(npcId, play::npc);
    }

    private void be(PlayerClass type, int level) {
        when(player.getPlayerClass()).thenReturn(type);
        when(player.getLevel()).thenReturn(level);
    }

    private Player player(int handle) {
        final Player made = play.player();
        when(made.getObjectId()).thenReturn(handle);
        WorldLoopExtension.runInPass(() -> Lives.begin(made));
        return made;
    }

    private void clickTwice(int npc, String link) {
        play.click(player, resident(npc), link);
        play.click(player, resident(npc), link);
    }

    private void talkTwice(int npc) {
        play.talk(player, resident(npc));
        play.talk(player, resident(npc));
    }

    private void kill(int monster, int times) {
        for (int kill = 0; kill < times; kill++) {
            play.kill(player, monster);
        }
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
