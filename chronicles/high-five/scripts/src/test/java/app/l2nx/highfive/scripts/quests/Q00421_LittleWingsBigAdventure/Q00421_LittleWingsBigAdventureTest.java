/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.quests.Q00421_LittleWingsBigAdventure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestPlay;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.random.RandomGenerator;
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
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00421_LittleWingsBigAdventureTest {
    private static final String NAME = "Q00421_LittleWingsBigAdventure";
    private static final int CRONOS = 30610;
    private static final int MIMYU = 30747;
    private static final int FLUTE_OF_WIND = 3500;
    private static final int FLUTE_OF_STAR = 3501;
    private static final int BUGLE_OF_WIND = 4422;
    private static final int LEAF = 4325;
    private static final int TREE_OF_WIND = 27185;
    private static final int TREE_OF_TWILIGHT = 27187;
    private static final int TREE_OF_ABYSS = 27188;
    private static final List<Integer> TREES = List.of(TREE_OF_WIND, 27186, TREE_OF_TWILIGHT, TREE_OF_ABYSS);
    private static final int GUARDIAN = 27189;
    /** More than any tree asks for. */
    private static final int MANY_BLOWS = 40;

    private static final int ROOT = 1201;
    private static final int CURSE = 4167;
    private static final int POISON = 4243;

    private static final String ACCEPT = "30610-05.htm";
    private static final String SHOW_THE_HATCHLING = "30747-04.html";
    private static final String TAKE_THE_LEAVES = "30747-05.html";
    private static final String NOTHING_HERE = "noquest.htm";

    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Speech speech = mock(Speech.class);
    private final RandomGenerator random = mock(RandomGenerator.class);
    private MockedStatic<ClockBridge> clock;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        play = new ScriptPlay(
                new Q00421_LittleWingsBigAdventure(quests, bag, ScriptPlay.timers(), spawns, ai, casting, speech));
        player = play.player();
        when(player.getLevel()).thenReturn(45);
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    @ParameterizedTest(name = "level {0}, a hatchling of level {1}, another flute {2}")
    @CsvSource({
        "44, 55, 0, 30610-01.htm, 30610-01.htm",
        "45, 55, 3500, 30610-02.htm, 30610-06.html",
        "45, 55, 3501, 30610-02.htm, 30610-06.html",
        "45, 54, 0, 30610-03.html, 30610-06.html",
        "45, 55, 0, 30610-04.htm, 30610-05.htm"
    })
    void cronos_shouldSendToMimyu_whoHasOneGrownHatchling(
            int level, int levelOfTheHatchling, int another, String offer, String answer) {
        when(player.getLevel()).thenReturn(level);
        hold(flute(FLUTE_OF_WIND, levelOfTheHatchling));
        if (another != 0) {
            bag.with(another, 1);
        }

        play.talk(player, CRONOS);
        play.click(player, CRONOS, ACCEPT);
        play.talk(player, CRONOS);

        assertThat(play.pagesOf(player))
                .containsExactly(offer, answer, answer.equals(ACCEPT) ? "30610-07.html" : offer);
    }

    @Test
    void cronos_shouldNotSpeakOfIt_withoutAFlute() {
        play.talk(player, CRONOS);
        play.click(player, CRONOS, ACCEPT);

        assertThat(play.pagesOf(player)).containsExactly(NOTHING_HERE);
    }

    @Test
    void mimyu_shouldGiveFourLeavesOnce_whenTheHatchlingOfTheFluteIsThere() {
        final Item flute = accepted();
        call(flute(FLUTE_OF_STAR, 60));
        play.talk(player, MIMYU);
        play.click(player, MIMYU, SHOW_THE_HATCHLING);
        play.click(player, MIMYU, TAKE_THE_LEAVES);
        sendTheHatchlingAway();
        play.talk(player, MIMYU);
        play.click(player, MIMYU, SHOW_THE_HATCHLING);
        play.click(player, MIMYU, TAKE_THE_LEAVES);
        assertThat(bag.has(player, LEAF)).isFalse();
        assertThat(step()).isEqualTo(1);

        call(flute);
        play.talk(player, MIMYU);
        play.click(player, MIMYU, SHOW_THE_HATCHLING);
        clickTwice(MIMYU, TAKE_THE_LEAVES);
        play.talk(player, MIMYU);
        play.click(player, MIMYU, "30747-07.html");
        play.click(player, MIMYU, "30747-08.html");
        play.click(player, MIMYU, "30747-09.html");
        play.click(player, MIMYU, "30747-10.html");

        assertThat(bag.content()).isEqualTo(Map.of(FLUTE_OF_WIND, 1L, LEAF, 4L));
        assertThat(step()).isEqualTo(2);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        ACCEPT,
                        "30747-01.html",
                        "30747-03.html",
                        "30747-06.html",
                        "30747-02.html",
                        "30747-02.html",
                        "30747-06.html",
                        "30747-04.html",
                        "30747-04.html",
                        "30747-05.html",
                        "30747-07.html",
                        "30747-07.html",
                        "30747-08.html",
                        "30747-09.html",
                        "30747-10.html");
    }

    /** The same flute is another object then; its id is the only thing that stays. */
    @Test
    void mimyu_shouldKnowTheFluteCronosHasSeen_afterARestart() {
        final UUID id = accepted().getPersistentId();
        final Item loaded = flute(FLUTE_OF_WIND, 55);
        when(loaded.getPersistentId()).thenReturn(id);

        call(loaded);
        play.click(player, MIMYU, SHOW_THE_HATCHLING);

        assertThat(play.pagesOf(player)).last().isEqualTo("30747-04.html");
    }

    @ParameterizedTest(name = "the tree {0} after {1} blows")
    @CsvSource({
        "27185, 27, HEY_YOU_VE_ALREADY_DRUNK_THE_ESSENCE_OF_WIND",
        "27186, 40, HEY_YOU_VE_ALREADY_DRUNK_THE_ESSENCE_OF_A_STAR",
        "27187, 15, HEY_YOU_VE_ALREADY_DRUNK_THE_ESSENCE_OF_DUSK",
        "27188, 27, HEY_YOU_VE_ALREADY_DRUNK_THE_ESSENCE_OF_THE_ABYSS"
    })
    void tree_shouldTakeOneLeaf_whenTheHatchlingHasDrunkEnough(int tree, int blows, NpcStringId refusal) {
        startedWith(flute(FLUTE_OF_WIND, 55), 2);
        bag.with(LEAF, 4);
        final Attackable npc = play.npc(tree);

        whenDrawn(100, 5);
        blows(npc, blows - 1, true);
        whenDrawn(100, 6);
        blows(npc, 1, true);
        assertThat(bag.count(player, LEAF)).isEqualTo(4);
        verifyNoInteractions(speech);
        whenDrawn(100, 5);
        blows(npc, 1, true);
        assertThat(bag.count(player, LEAF)).isEqualTo(3);
        verify(speech).say(npc, NpcStringId.GIVE_ME_A_FAIRY_LEAF);

        for (int line = 0; line < 3; line++) {
            whenDrawn(3, line);
            blows(npc, 1, true);
        }
        blows(npc, MANY_BLOWS, true);

        verify(speech).say(npc, NpcStringId.WHY_DO_YOU_BOTHER_ME_AGAIN);
        verify(speech).say(npc, refusal);
        verify(speech, times(MANY_BLOWS + 1))
                .say(npc, NpcStringId.LEAVE_NOW_BEFORE_YOU_INCUR_THE_WRATH_OF_THE_GUARDIAN_GHOST);
        assertThat(bag.count(player, LEAF)).isEqualTo(3);
        assertThat(step()).isEqualTo(2);
    }

    @Test
    void blowsAgainstOneTree_shouldNotCountForTheNextOne() {
        startedWith(flute(FLUTE_OF_WIND, 55), 2);
        bag.with(LEAF, 4);
        whenDrawn(100, 0);
        blows(play.npc(TREE_OF_WIND), 27, true);
        assertThat(bag.count(player, LEAF)).isEqualTo(3);
        final Attackable twilight = play.npc(TREE_OF_TWILIGHT);

        blows(twilight, 14, true);
        assertThat(bag.count(player, LEAF)).isEqualTo(3);
        blows(twilight, 1, true);

        assertThat(bag.count(player, LEAF)).isEqualTo(2);
    }

    @ParameterizedTest(name = "without the tree {0}")
    @ValueSource(ints = {27185, 27186, 27187, 27188})
    void hatchling_shouldDrinkFromAllFourTrees(int missing) {
        startedWith(flute(FLUTE_OF_WIND, 55), 2);
        bag.with(LEAF, 5);

        TREES.stream().filter(tree -> tree != missing).forEach(tree -> blows(play.npc(tree), MANY_BLOWS, true));
        assertThat(step()).isEqualTo(2);
        assertThat(bag.count(player, LEAF)).isEqualTo(2);
        blows(play.npc(missing), MANY_BLOWS, true);

        assertThat(step()).isEqualTo(3);
        assertThat(bag.content()).isEqualTo(Map.of(FLUTE_OF_WIND, 1L));
    }

    @ParameterizedTest(name = "a draw of {0}")
    @CsvSource({"1, 1", "2, 0"})
    void onlyTheTreeOfAbyss_shouldRootThePlayer(int draw, int roots) {
        startedWith(flute(FLUTE_OF_WIND, 55), 2);
        final Attackable abyss = play.npc(TREE_OF_ABYSS);
        whenDrawn(100, draw);

        blows(play.npc(TREE_OF_WIND), 1, true);
        verifyNoInteractions(casting);
        blows(abyss, 1, true);

        verify(casting, times(roots)).cast(eq(abyss), eq(player), argThat(skill -> skill.getSkillId() == ROOT));
        verifyNoMoreInteractions(casting);
    }

    @ParameterizedTest(name = "a draw of {0}")
    @CsvSource({"29, 1", "30, 0"})
    void tree_shouldPoisonThePlayerWhoStrikesIt_andKeepItsSap(int draw, int poisoned) {
        startedWith(flute(FLUTE_OF_WIND, 55), 2);
        bag.with(LEAF, 4);
        final Attackable tree = play.npc(TREE_OF_WIND);
        whenDrawn(100, draw);

        blows(tree, 1, false);
        verify(casting, times(poisoned)).cast(eq(tree), eq(player), argThat(skill -> skill.getSkillId() == POISON));
        whenDrawn(100, 0);
        blows(tree, MANY_BLOWS, false);

        assertThat(bag.count(player, LEAF)).isEqualTo(4);
        verifyNoInteractions(speech);
    }

    @Test
    void anotherHatchling_shouldGetNoSap() {
        startedWith(flute(FLUTE_OF_WIND, 55), 2);
        bag.with(LEAF, 4);
        call(flute(FLUTE_OF_STAR, 60));

        blows(play.npc(TREE_OF_WIND), MANY_BLOWS, true);

        assertThat(bag.count(player, LEAF)).isEqualTo(4);
        verifyNoInteractions(speech, casting);
    }

    @ParameterizedTest(name = "health {0}, a draw of {1}")
    @CsvSource({"670, 0, 0", "669, 29, 1", "669, 30, 0"})
    void stranger_shouldBePoisoned_byAWoundedTree(double health, int draw, int poisoned) {
        call(flute(FLUTE_OF_WIND, 55));
        final Attackable tree = play.npc(TREE_OF_WIND);
        when(tree.getMaxHp()).thenReturn(1_000);
        when(tree.getCurrentHp()).thenReturn(health);
        whenDrawn(100, draw);

        play.attack(player, tree, true);

        verify(casting, times(poisoned)).cast(eq(tree), eq(player), argThat(skill -> skill.getSkillId() == POISON));
        verifyNoMoreInteractions(casting);
        verifyNoInteractions(speech);
    }

    @Test
    void mimyu_shouldFillUpLostLeaves_oneForEachTreeLeft() {
        startedWith(flute(FLUTE_OF_WIND, 55), 2);

        talkTwice(MIMYU);
        assertThat(bag.count(player, LEAF)).isEqualTo(4);
        blows(play.npc(TREE_OF_TWILIGHT), MANY_BLOWS, true);
        bag.take(player, LEAF, 1);
        talkTwice(MIMYU);

        assertThat(bag.count(player, LEAF)).isEqualTo(3);
        assertThat(play.pagesOf(player))
                .containsExactly("30747-07.html", "30747-07.html", "30747-11.html", "30747-11.html");
    }

    @ParameterizedTest(name = "flute {0}: bugle {1}")
    @CsvSource({"3500, 4422", "3501, 4423", "3502, 4424"})
    void mimyu_shouldTurnTheFluteIntoItsBugle_once(int kind, int bugle) {
        final Item flute = flute(kind, 55);
        startedWith(flute, 3);
        sendTheHatchlingAway();
        play.talk(player, MIMYU);
        call(flute(FLUTE_OF_STAR, 60));
        play.talk(player, MIMYU);
        call(flute);
        talkTwice(MIMYU);
        assertThat(bag.content()).isEqualTo(Map.of(kind, 1L));
        sendTheHatchlingAway();

        talkTwice(MIMYU);
        play.talk(player, CRONOS);

        assertThat(bag.content()).isEqualTo(Map.of(bugle, 1L));
        verify(bag).take(player, flute);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30747-12.html",
                        "30747-14.html",
                        "30747-13.html",
                        "30747-15.html",
                        "30747-16.html",
                        NOTHING_HERE,
                        NOTHING_HERE);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "another flute of the kind, 30747-18.html",
        "another flute of another kind, 30747-18.html",
        "a second flute of the kind, 30747-17.html",
        "a second flute of another kind, 30747-17.html",
        "no flute, noquest.htm"
    })
    void mimyu_shouldGiveNoBugle_for(String what, String page) {
        readyToGrow();
        switch (what) {
            case "another flute of the kind" -> hold(flute(FLUTE_OF_WIND, 60));
            case "another flute of another kind" -> {
                bag.takeAll(player, FLUTE_OF_WIND);
                hold(flute(FLUTE_OF_STAR, 60));
            }
            case "a second flute of the kind" -> bag.with(FLUTE_OF_WIND, 1);
            case "a second flute of another kind" -> bag.with(FLUTE_OF_STAR, 1);
            default -> bag.takeAll(player, FLUTE_OF_WIND);
        }
        final Map<Integer, Long> before = bag.content();

        play.talk(player, MIMYU);

        assertThat(play.pagesOf(player)).last().isEqualTo(page);
        assertThat(bag.content()).isEqualTo(before);
        assertThat(step()).isEqualTo(3);
        verify(casting, times(page.equals("30747-18.html") ? 1 : 0))
                .cast(any(), eq(player), argThat(skill -> skill.getSkillId() == CURSE));
    }

    /** Who has brought the wrong one may still bring the right one. */
    @Test
    void mimyu_shouldTakeTheRightFlute_afterTheWrongOne() {
        final Item flute = readyToGrow();
        hold(flute(FLUTE_OF_WIND, 60));
        play.talk(player, MIMYU);
        hold(flute);

        play.talk(player, MIMYU);

        assertThat(bag.content()).isEqualTo(Map.of(BUGLE_OF_WIND, 1L));
    }

    @ParameterizedTest(name = "step {0}")
    @CsvSource({"1, 30747-04.html, 30747-04.html", "3, 30747-13.html, 30747-15.html"})
    void whoHasNoNoteOfAFlute_shouldGoOnWithTheOnlyGrownOne(int step, String first, String second) {
        final Item flute = flute(FLUTE_OF_WIND, 55);
        play.startQuest(player, NAME, step);
        set("hasMetMimyu", "1");
        hold(flute);
        call(flute);

        talkTwice(MIMYU);
        assertThat(play.pagesOf(player)).containsExactly(first, second);
        hold(flute(FLUTE_OF_WIND, 60));
        call(flute(FLUTE_OF_WIND, 60));
        play.click(player, MIMYU, SHOW_THE_HATCHLING);
        sendTheHatchlingAway();
        play.talk(player, MIMYU);

        // The first one is written down now.
        assertThat(play.pagesOf(player)).last().isEqualTo(step == 1 ? "30747-02.html" : "30747-18.html");
        assertThat(play.pagesOf(player).contains("30747-03.html")).isEqualTo(step == 1);
    }

    @Test
    void whoHasNoNoteOfAFlute_shouldLetItDrink() {
        final Item flute = flute(FLUTE_OF_WIND, 55);
        play.startQuest(player, NAME, 2);
        hold(flute);
        call(flute);
        play.talk(player, MIMYU);

        TREES.forEach(tree -> blows(play.npc(tree), MANY_BLOWS, true));

        assertThat(step()).isEqualTo(3);
    }

    @Test
    void whoHasNoNoteOfAFlute_shouldGetTheBugle_withoutTheHatchling() {
        play.startQuest(player, NAME, 3);
        set("isReadyToGrow", "1");
        hold(flute(FLUTE_OF_WIND, 55));

        play.talk(player, MIMYU);

        assertThat(bag.content()).isEqualTo(Map.of(BUGLE_OF_WIND, 1L));
    }

    @ParameterizedTest(name = "a hatchling of level {0}, {1} flutes")
    @CsvSource({"54, 1", "55, 2"})
    void whoHasNoNoteOfAFlute_shouldShowOneThatCronosWouldAccept(int level, int flutes) {
        final Item flute = flute(FLUTE_OF_WIND, level);
        play.startQuest(player, NAME, 3);
        hold(flute);
        bag.with(FLUTE_OF_STAR, flutes - 1);
        if (flutes == 1) {
            bag.takeAll(player, FLUTE_OF_STAR);
        }
        call(flute);

        play.talk(player, MIMYU);

        assertThat(play.pagesOf(player)).containsExactly("30747-14.html");
    }

    @Test
    void whoHasANote_shouldNotGoOnWithAnotherFlute() {
        play.startQuest(player, NAME, 1);
        set("hasMetMimyu", "1");
        set("fluteId", UUID.randomUUID().toString());
        final Item another = flute(FLUTE_OF_WIND, 60);
        hold(another);
        call(another);

        play.talk(player, MIMYU);
        play.click(player, MIMYU, TAKE_THE_LEAVES);

        assertThat(play.pagesOf(player)).containsExactly("30747-03.html", "30747-06.html");
        assertThat(bag.has(player, LEAF)).isFalse();
    }

    @Test
    void emptyBag_shouldLockNoStep() {
        for (int step = 1; step <= 3; step++) {
            play.startQuest(player, NAME, step);
            play.talk(player, MIMYU);
        }
        play.talk(player, CRONOS);

        assertThat(play.pagesOf(player))
                .containsExactly("30747-01.html", "30747-07.html", "30747-12.html", "30610-07.html");
    }

    @Test
    void fallenTree_shouldSetItsGuardiansOnTheKiller_forFiveMinutes() {
        final List<Npc> guardians = guardiansCome();
        doReturn(true).when(quests).isNear(any(), any());

        play.kill(player, TREE_OF_WIND);
        assertThat(guardians).hasSize(20);
        guardians.forEach(guardian -> verify(ai).attack(guardian, player));
        final Npc fallen = guardians.getFirst();
        when(fallen.isDead()).thenReturn(true);
        play.pass(Duration.ofSeconds(299));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));

        guardians.stream().skip(1).forEach(guardian -> verify(spawns).despawn(guardian));
        verify(spawns, never()).despawn(fallen);
    }

    @Test
    void guardians_shouldNotHuntAKillerWhoIsGone() {
        final List<Npc> guardians = guardiansCome();
        doReturn(false).when(quests).isNear(any(), any());

        play.kill(player, TREE_OF_ABYSS);

        assertThat(guardians).hasSize(20);
        verifyNoInteractions(ai);
    }

    private List<Npc> guardiansCome() {
        final List<Npc> guardians = new ArrayList<>();
        when(spawns.spawn(eq(GUARDIAN), any())).thenAnswer(_ -> {
            final Npc guardian = play.npc(GUARDIAN);
            Lives.begin(guardian);
            guardians.add(guardian);
            return guardian;
        });
        return guardians;
    }

    private static Item flute(int kind, int level) {
        final Item flute = mock(Item.class);
        final UUID id = UUID.randomUUID();
        when(flute.getId()).thenReturn(kind);
        when(flute.getEnchantLevel()).thenReturn(level);
        when(flute.getPersistentId()).thenReturn(id);
        return flute;
    }

    /** In place of any other of its kind. */
    private void hold(Item flute) {
        final int kind = flute.getId();
        bag.takeAll(player, kind);
        bag.with(kind, 1);
        doReturn(flute).when(bag).find(player, kind);
    }

    private void call(Item flute) {
        final Pet hatchling = mock(Pet.class);
        when(hatchling.getControlItem()).thenReturn(flute);
        when(player.getSummon()).thenReturn(hatchling);
        when(player.hasSummon()).thenReturn(true);
    }

    private void sendTheHatchlingAway() {
        when(player.getSummon()).thenReturn(null);
        when(player.hasSummon()).thenReturn(false);
    }

    private Item accepted() {
        final Item flute = flute(FLUTE_OF_WIND, 55);
        hold(flute);
        play.click(player, CRONOS, ACCEPT);
        return flute;
    }

    /** The hatchling is there. */
    private void startedWith(Item flute, int step) {
        play.startQuest(player, NAME, step);
        set("fluteId", flute.getPersistentId().toString());
        hold(flute);
        call(flute);
    }

    /** The hatchling has drunk, and it is not there. */
    private Item readyToGrow() {
        final Item flute = flute(FLUTE_OF_WIND, 55);
        startedWith(flute, 3);
        play.talk(player, MIMYU);
        sendTheHatchlingAway();
        return flute;
    }

    private void set(String variable, String value) {
        WorldLoopExtension.runInPass(() -> QuestPlay.write(player, NAME, variable, value));
    }

    private int step() {
        return play.stepOf(player, NAME);
    }

    private void whenDrawn(int bound, int draw) {
        when(random.nextInt(bound)).thenReturn(draw);
    }

    private void blows(Attackable npc, int count, boolean bySummon) {
        for (int blow = 0; blow < count; blow++) {
            play.attack(player, npc, bySummon);
        }
    }

    private void talkTwice(int npc) {
        play.talk(player, npc);
        play.talk(player, npc);
    }

    private void clickTwice(int npc, String link) {
        play.click(player, npc, link);
        play.click(player, npc, link);
    }
}
