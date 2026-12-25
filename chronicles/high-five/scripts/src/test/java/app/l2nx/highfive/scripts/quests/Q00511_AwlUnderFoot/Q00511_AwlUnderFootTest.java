/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00511_AwlUnderFoot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.RatesSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Boss;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.scripts.quests.warden.FortressWardens;
import app.l2nx.highfive.scripts.quests.warden.StubbornResistance;
import app.l2nx.highfive.world.casting.Casting;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.RATES")
class Q00511_AwlUnderFootTest {
    private static final String NAME = "Q00511_AwlUnderFoot";
    private static final int WARDEN = 35666;
    private static final int MARK = 9797;
    private static final int EPAULETTE = 9912;
    private static final int[] FIRST = {25572, 25575, 25578};
    private static final int[] SECOND = {25579, 25582, 25585, 25588};
    private static final int[] LAST = {25589, 25592, 25593};
    private static final Duration UNTIL_A_RAID = Duration.ofMinutes(2);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Bag bag = new Bag();
    private final Casting casting = mock(Casting.class);
    private DungeonStage stage;
    private ScriptPlay play;
    private Player leader;
    private Player fighter;
    private Npc warden;

    @BeforeEach
    void setUp() {
        begin(bag);
    }

    @AfterEach
    void tearDown() {
        stage.close();
    }

    private void begin(Items items) {
        stage = new DungeonStage();
        final Parties parties = new Parties();
        play = stage.play(new Q00511_AwlUnderFoot(
                new Reflections(),
                new Quests(),
                items,
                parties,
                stage.spawns(),
                new FortressWardens(parties),
                new StubbornResistance(parties, casting)));
        leader = stage.player("Leona");
        fighter = stage.player("Marcus");
        warden = stage.warden(WARDEN);
    }

    /** The marks of several players: the bag of the other tests is that of one. */
    private Items beginWithItemsOfAll() {
        stage.close();
        final Items items = mock(Items.class);
        begin(items);
        return items;
    }

    @ParameterizedTest(name = "state {0}, level {1}")
    @CsvSource({
        "0, 80, FortressWarden-02a.htm",
        "2, 80, FortressWarden-02b.htm",
        "1, 59, FortressWarden-00.htm",
        "1, 60, FortressWarden-09.htm"
    })
    void warden_shouldOfferTheHunt_toTheClanOfAnIndependentFortress(int state, int level, String page) {
        when(warden.getFort().getFortState()).thenReturn(state);
        when(leader.getLevel()).thenReturn(level);

        play.talk(leader, warden);

        assertThat(play.pagesOf(leader)).containsExactly(page);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"no clan", "another clan"})
    void warden_shouldNotKnowAStranger_whateverTheyAskFor(String who) {
        makeAStranger(leader, who.equals("no clan"));

        play.talk(leader, warden);
        play.click(leader, warden, "FortressWarden-10.htm");
        play.click(leader, warden, "enter");

        assertThat(play.pagesOf(leader))
                .containsExactly("FortressWarden-01.htm", "FortressWarden-01.htm", "FortressWarden-01.htm");
        assertThat(isOnTheQuest(leader)).isFalse();
    }

    @Test
    void yes_shouldAskForTheLevelOnceMore() {
        when(leader.getLevel()).thenReturn(59);

        play.click(leader, warden, "FortressWarden-10.htm");

        assertThat(play.pagesOf(leader)).containsExactly("FortressWarden-00.htm");
        assertThat(isOnTheQuest(leader)).isFalse();
    }

    @Test
    void story_shouldLeadFromPageToPage() {
        play.talk(leader, warden);
        for (int page = 10; page <= 13; page++) {
            play.click(leader, warden, "FortressWarden-" + page + ".htm");
        }
        play.talk(leader, warden);

        assertThat(play.pagesOf(leader))
                .containsExactly(
                        "FortressWarden-09.htm",
                        "FortressWarden-10.htm",
                        "FortressWarden-11.htm",
                        "FortressWarden-12.htm",
                        "FortressWarden-13.htm",
                        "FortressWarden-10.htm");
        assertThat(play.stepOf(leader, NAME)).isEqualTo(1);
    }

    @Test
    void marks_shouldBePaid_atTheRateOfRewards() {
        play.startQuest(leader, NAME, 1);
        bag.with(MARK, 140);

        try (ChangedSetting<RatesSettings> _ = ChangedSetting.of(GameSettings.RATES, "quest.reward=3")) {
            play.talk(leader, warden);
        }

        assertThat(bag.content()).isEqualTo(Map.of(EPAULETTE, 420L));
    }

    @Test
    void marks_shouldBePaidOnce_alsoToAVisitorWithoutAParty() {
        play.startQuest(leader, NAME, 1);
        bag.with(MARK, 140);

        play.talk(leader, warden);
        play.talk(leader, warden);

        assertThat(bag.content()).isEqualTo(Map.of(EPAULETTE, 140L));
        assertThat(play.pagesOf(leader)).containsExactly("FortressWarden-14.htm", "FortressWarden-10.htm");
    }

    @Test
    void marks_shouldStay_whenTheBagIsFull() {
        final Items items = beginWithItemsOfAll();
        when(items.count(leader, MARK)).thenReturn(140L);
        when(items.exchange(any(Player.class), any(ItemHolder.class), any(ItemHolder.class)))
                .thenReturn(Items.Exchanged.REFUSED);
        play.startQuest(leader, NAME, 1);

        play.talk(leader, warden);

        assertThat(play.pagesOf(leader)).as("the bag has told the reason").isEmpty();
        verify(items, never()).takeAll(any(), anyInt());
    }

    @Test
    void whoQuits_shouldBeOfferedTheHuntAgain() {
        play.startQuest(leader, NAME, 1);

        play.click(leader, warden, "FortressWarden-15.htm");
        play.talk(leader, warden);

        assertThat(play.pagesOf(leader)).containsExactly("FortressWarden-15.htm", "FortressWarden-09.htm");
    }

    static Stream<Arguments> refusals() {
        return Stream.of(
                refusal(
                        "nobody but the leader",
                        "FortressWarden-03.htm",
                        (test, _) -> when(test.leader.getParty()).thenReturn(null)),
                refusal(
                        "a member of another clan",
                        "FortressWarden-05.htm of Marcus",
                        (test, member) -> test.makeAStranger(member, false)),
                refusal(
                        "a member without the quest",
                        "FortressWarden-05.htm of Marcus",
                        (test, member) -> test.play.click(member, test.warden, "FortressWarden-15.htm")),
                refusal(
                        "a member far away",
                        "FortressWarden-06.htm of Marcus",
                        (_, member) -> when(member.getX()).thenReturn(1_001)));
    }

    private static Arguments refusal(String name, String page, BiConsumer<Q00511_AwlUnderFootTest, Player> given) {
        return Arguments.of(Named.of(name, given), page);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusals")
    void party_shouldStayOutside_with(BiConsumer<Q00511_AwlUnderFootTest, Player> given, String page) {
        gather();
        given.accept(this, fighter);

        play.click(leader, warden, "enter");

        assertThat(play.pagesOf(leader)).containsExactly(page);
        assertThat(stage.templatesOfTheRuns()).isEmpty();
    }

    @Test
    void party_shouldEnterAtTheWordOfItsLeaderOnly() {
        gather();
        play.write("FortressWarden-04.htm", "Bring %leader%");

        play.click(fighter, warden, "enter");

        assertThat(play.pagesOf(fighter)).containsExactly("Bring Leona");
        assertThat(stage.templatesOfTheRuns()).isEmpty();
    }

    @Test
    void party_shouldEnterOneRun_andComeOutWhereItsLeaderStood() {
        play.write("FortressWarden-08.htm", "For %clan%");
        when(leader.getX()).thenReturn(5);
        enter();

        assertThat(play.pagesOf(leader)).containsExactly("For Knights");
        assertThat(stage.templatesOfTheRuns()).containsExactly(22);
        assertThat(List.of(leader.getInstanceId(), fighter.getInstanceId())).containsOnly(run());
        verify(stage.dungeon()).setExitLoc(new Location(5, 0, 0));
    }

    @Test
    void whoWasPutOut_shouldComeBack_whileTheRunGoesOn() {
        enter();
        stage.put(fighter, 0);

        play.click(fighter, warden, "enter");

        assertThat(fighter.getInstanceId()).isEqualTo(run());
        assertThat(stage.templatesOfTheRuns()).hasSize(1);
    }

    @Test
    void raids_shouldComeOneAfterAnother_twoMinutesAfterTheLastDeath() {
        enter();
        stage.pass(UNTIL_A_RAID.minusSeconds(1));
        assertThat(stage.idsOfAll()).isEmpty();

        for (int[] group : List.of(FIRST, SECOND, LAST)) {
            stage.pass(Duration.ofSeconds(1));
            assertThat(stage.npcs(group)).hasSize(1);
            stage.pass(UNTIL_A_RAID.multipliedBy(2));
            assertThat(stage.npcs(group)).as("nobody else before it is dead").hasSize(1);
            stage.kill(leader, stage.npcs(group).findFirst().orElseThrow());
            stage.pass(UNTIL_A_RAID.minusSeconds(1));
        }
        stage.pass(UNTIL_A_RAID);

        assertThat(stage.idsOfAll()).hasSize(3);
        final int run = run();
        verify(stage.spawns(), times(3)).spawn(anyInt(), eq(new Location(53319, 245814, -6576)), eq(run));
    }

    @Test
    void raids_shouldGiveNoCurse() {
        enter();

        stage.pass(UNTIL_A_RAID);

        verify(stage.spawns())
                .liftRaidCurse((Boss) stage.npcs(FIRST).findFirst().orElseThrow());
    }

    @Test
    void raids_shouldComeNoMore_whenTheRunIsOver() {
        enter();
        stage.close(stage.dungeon());

        stage.pass(UNTIL_A_RAID);

        assertThat(stage.idsOfAll()).isEmpty();
    }

    @Test
    void raid_shouldTakeTheBlessings_ofWhoIsFarAboveIt() {
        enter();
        stage.pass(UNTIL_A_RAID);
        final Attackable raid = stage.npcs(FIRST).findFirst().orElseThrow();
        when(raid.getLevel()).thenReturn(71);
        when(leader.getBuffCount()).thenReturn(1);

        play.attack(leader, raid, false);

        verify(casting).castBeside(eq(raid), eq(leader), any());
    }

    @Test
    void lastRaid_shouldGiveMarks_toWhoWasLetInAndIsThere() {
        final Items items = beginWithItemsOfAll();
        final Player deserter = stage.player("Deserter");
        final Player latecomer = stage.player("Latecomer");
        final Player withoutTheQuest = stage.player("Idler");
        play.startQuest(deserter, NAME, 1);
        play.startQuest(latecomer, NAME, 1);
        play.startQuest(withoutTheQuest, NAME, 1);
        gather(deserter, withoutTheQuest);
        play.click(leader, warden, "enter");
        play.click(withoutTheQuest, warden, "FortressWarden-15.htm");
        stage.put(deserter, 0);
        stage.put(latecomer, run());

        final Attackable raid = stage.bring(LAST[0], run());
        stage.kill(leader, raid);

        verify(items).collect(leader, raid, MARK, 140, 0);
        verify(items).collect(fighter, raid, MARK, 140, 0);
        verify(items, times(2)).collect(any(), any(), anyInt(), anyInt(), anyInt());
        verify(stage.dungeon()).setDuration(360_000);
    }

    @ParameterizedTest(name = "raid {0}")
    @CsvSource({"25572", "25575", "25578", "25579", "25582", "25585", "25588"})
    void earlierRaids_shouldGiveNothing(int raid) {
        final Items items = beginWithItemsOfAll();
        enter();

        stage.kill(leader, stage.bring(raid, run()));

        verify(items, never()).collect(any(), any(), anyInt(), anyInt(), anyInt());
        verify(stage.dungeon(), never()).setDuration(anyInt());
    }

    @ParameterizedTest(name = "raid {0}")
    @CsvSource({"25589", "25592", "25593"})
    void eachLastRaid_shouldGiveMarks_alsoWhenItsKillerIsGone(int raid) {
        final Items items = beginWithItemsOfAll();
        enter();
        final Attackable last = stage.bring(raid, run());
        stage.dieUntold(last);
        stage.logOut(leader);

        play.kill(leader, last);

        verify(items).collect(fighter, last, MARK, 140, 0);
        verify(items, never()).collect(eq(leader), any(), anyInt(), anyInt(), anyInt());
    }

    private void gather(Player... others) {
        play.startQuest(leader, NAME, 1);
        play.startQuest(fighter, NAME, 1);
        for (String page : List.of("FortressWarden-05.htm", "FortressWarden-06.htm")) {
            play.write(page, page + " of %player%");
        }
        stage.party(leader, Stream.concat(Stream.of(fighter), Stream.of(others)).toArray(Player[]::new));
    }

    private void enter() {
        gather();
        play.click(leader, warden, "enter");
    }

    private int run() {
        return stage.dungeon().getId();
    }

    private void makeAStranger(Player player, boolean withoutAClan) {
        final Clan strangers = mock(Clan.class);
        when(strangers.getFortId()).thenReturn(DungeonStage.RESIDENCE + 1);
        when(player.getClan()).thenReturn(withoutAClan ? null : strangers);
    }

    private static boolean isOnTheQuest(Player player) {
        return WorldLoopExtension.callInPass(() -> (player.getQuestState(NAME) != null)
                && player.getQuestState(NAME).isStarted());
    }
}
