/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00311_ExpulsionOfEvilSpirits;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ServerValue;
import app.l2nx.highfive.script.ServerValuesFixture;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.spawn.Spawns;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00311_ExpulsionOfEvilSpiritsTest {
    private static final String NAME = "Q00311_ExpulsionOfEvilSpirits";
    private static final int CHAIREN = 32655;
    private static final int ALTAR = 18811;
    private static final int VARANGKA = 18808;
    private static final int RETAINER = 18809;
    private static final int PAGE = 18810;
    private static final int RAGNA_ORC = 22691;
    private static final int PENDANT = 14848;
    private static final int SOUL_CORE = 14881;
    private static final int AMULET = 14882;
    private static final int CHEAPEST_TRADE = 24;

    private static final Path LIST_OF_CHAIREN = Path.of("data/multisell/2010.xml");
    private static final int ALTAR_ZONE = 20201;
    private static final SkillHolder CURSE = new SkillHolder(6148, 1);
    private static final Location WHERE_SHE_FIGHTS = new Location(75_500, -102_500, -900);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Bag bag = spy(new Bag());
    private final Spawns spawns = mock(Spawns.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Casting casting = mock(Casting.class);
    private final Death death = mock(Death.class);
    private final RandomGenerator random = mock(RandomGenerator.class);
    /** Of the script, in the order of their coming, also those who are gone by now. */
    private final List<Attackable> came = new ArrayList<>();

    private final List<Npc> inTheWorld = new ArrayList<>();
    private final List<Player> inTheZone = new ArrayList<>();
    private int draw;
    /** Whether a number out of a range is the highest of it, not the least. */
    private boolean highest;

    private MockedStatic<ClockBridge> clock;
    private MockedStatic<ZoneManager> zones;
    private MockedStatic<Replication> replication;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        ServerValuesFixture.startEmpty();
        stageTheSpawns();
        stageTheRandom();

        final ZoneType zone = mock(ZoneType.class);
        when(zone.getPlayersInside()).thenAnswer(_ -> List.copyOf(inTheZone));
        final ZoneManager manager = mock(ZoneManager.class);
        when(manager.getZoneById(ALTAR_ZONE)).thenReturn(zone);
        zones = mockStatic(ZoneManager.class);
        zones.when(ZoneManager::getInstance).thenReturn(manager);
        replication = mockStatic(Replication.class);

        play = new ScriptPlay(new Q00311_ExpulsionOfEvilSpirits(
                new Quests(), bag, spawns, ScriptPlay.timers(), ScriptPlay.dates(), ai, casting, death));
        player = person(1);
    }

    private void stageTheSpawns() {
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> bring(call.getArgument(0)));
        when(spawns.spawnNear(anyInt(), any())).thenAnswer(call -> bring(call.getArgument(0)));
        when(spawns.find(anyInt()))
                .thenAnswer(call -> inTheWorld.stream()
                        .filter(npc -> npc.getId() == call.<Integer>getArgument(0))
                        .findFirst()
                        .orElse(null));
        doAnswer(call -> {
                    decay(call.getArgument(0));
                    return null;
                })
                .when(spawns)
                .despawn(any());
        doAnswer(call -> {
                    final Npc npc = call.getArgument(0);
                    when(npc.isDead()).thenReturn(true);
                    return null;
                })
                .when(death)
                .kill(any(), any());
    }

    private void stageTheRandom() {
        when(random.nextInt(anyInt())).thenAnswer(_ -> draw);
        when(random.nextInt(anyInt(), anyInt()))
                .thenAnswer(call -> highest ? call.<Integer>getArgument(1) - 1 : call.<Integer>getArgument(0));
        when(random.nextLong(anyLong(), anyLong()))
                .thenAnswer(call -> highest ? call.<Long>getArgument(1) - 1 : call.<Long>getArgument(0));
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
    }

    @AfterEach
    void close() {
        play.close();
        replication.close();
        zones.close();
        clock.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"79, 32655-02.htm", "80, 32655-01.htm"})
    void chairen_shouldAskForHelp_fromLevel80(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, CHAIREN);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void chairen_shouldTellOfTheReward_onlyToWhoHasATrophy() {
        play.click(player, CHAIREN, "32655-03.htm");
        play.click(player, CHAIREN, "32655-04.htm");
        play.talk(player, CHAIREN);
        play.click(player, CHAIREN, "32655-15.html");
        bag.with(AMULET, 1);
        play.talk(player, CHAIREN);
        bag.takeAll(player, AMULET);
        bag.with(SOUL_CORE, 1);
        play.talk(player, CHAIREN);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32655-03.htm",
                        "32655-04.htm",
                        "32655-05.html",
                        "32655-15.html",
                        "32655-06.html",
                        "32655-06.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
    }

    /** The link of the start asks for the level, nothing later does. */
    @Test
    void lostLevel_shouldChangeNothing_forWhoIsOnTheQuest() {
        play.startQuest(player, NAME, 1);
        when(player.getLevel()).thenReturn(79);
        bag.with(SOUL_CORE, 10);

        play.click(player, CHAIREN, "32655-15.html");
        play.click(player, CHAIREN, "32655-11.html");
        play.click(player, CHAIREN, "32655-13.html");

        assertThat(play.pagesOf(player)).containsExactly("32655-15.html", "32655-11.html", "32655-13.html");
    }

    @Test
    void pendant_shouldCostTenCoresEachTime() {
        play.startQuest(player, NAME, 1);
        bag.with(SOUL_CORE, 29);

        play.click(player, CHAIREN, "32655-11.html");
        play.click(player, CHAIREN, "32655-11.html");
        play.click(player, CHAIREN, "32655-11.html");

        assertThat(play.pagesOf(player)).containsExactly("32655-11.html", "32655-11.html", "32655-12.html");
        assertThat(bag.content()).isEqualTo(Map.of(SOUL_CORE, 9L, PENDANT, 2L));
    }

    @ParameterizedTest(name = "with {1} of {0}")
    @CsvSource({AMULET + ", " + CHEAPEST_TRADE, SOUL_CORE + ", 10"})
    void quitting_shouldWait_whileThereIsSomethingToTrade(int trophy, long count) {
        play.startQuest(player, NAME, 1);
        bag.with(trophy, count);

        play.click(player, CHAIREN, "32655-13.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
        assertThat(bag.content()).isEqualTo(Map.of(trophy, count));
        bag.takeAll(player, trophy);
        play.click(player, CHAIREN, "32655-13.html");
        play.talk(player, CHAIREN);

        assertThat(play.pagesOf(player)).containsExactly("32655-14.html", "32655-13.html", "32655-01.htm");
    }

    @Test
    void quitting_shouldBePossible_withARestThatBuysNothing() {
        play.startQuest(player, NAME, 1);
        bag.with(AMULET, CHEAPEST_TRADE - 1).with(SOUL_CORE, 9);

        play.click(player, CHAIREN, "32655-13.html");
        play.talk(player, CHAIREN);

        assertThat(play.pagesOf(player)).containsExactly("32655-13.html", "32655-01.htm");
    }

    @Test
    void cheapestTrade_shouldCostAsManyAmuletsAsTheListOfChairenAsks() throws Exception {
        final NodeList prices = DocumentBuilderFactory.newInstance()
                .newDocumentBuilder()
                .parse(LIST_OF_CHAIREN.toFile())
                .getElementsByTagName("ingredient");

        assertThat(IntStream.range(0, prices.getLength())
                        .mapToObj(index -> (Element) prices.item(index))
                        .filter(price -> Integer.parseInt(price.getAttribute("id")) == AMULET)
                        .mapToInt(price -> Integer.parseInt(price.getAttribute("count")))
                        .min())
                .hasValue(CHEAPEST_TRADE);
    }

    @ParameterizedTest(name = "{0} with the chance {1}")
    @CsvSource({
        "22691, 0.694",
        "22692, 0.716",
        "22693, 0.736",
        "22694, 0.712",
        "22695, 0.698",
        "22696, 0.692",
        "22697, 0.640",
        "22698, 0.716",
        "22699, 0.752",
        "22701, 0.716",
        "22702, 0.662"
    })
    void amulet_shouldComeWithTheChanceOfItsMonster_withoutASound(int monster, double chance) {
        play.startQuest(player, NAME, 1);

        play.kill(player, monster);

        verify(bag).collect(eq(player), any(), eq(AMULET), eq(1L), eq(1L), eq(0L), eq(chance), eq(false));
        assertThat(bag.content()).isEqualTo(Map.of(AMULET, 1L));
    }

    @Test
    void soulCore_shouldComeWithTheHundredthKill_andTheCountBeginsAgain() {
        play.startQuest(player, NAME, 1);

        killOrcs(99);
        assertThat(bag.content()).isEqualTo(Map.of(AMULET, 99L));
        killOrcs(1);
        assertThat(bag.content()).isEqualTo(Map.of(AMULET, 100L, SOUL_CORE, 1L));
        assertThat(bag.chanceOf(SOUL_CORE)).isEqualTo(0.05);
        killOrcs(99);
        assertThat(bag.content()).containsEntry(SOUL_CORE, 1L);
        killOrcs(1);

        assertThat(bag.content()).containsEntry(SOUL_CORE, 2L);
    }

    @Test
    void soulCore_shouldBecomeLikelierWithEachKill_untilItIsCertain() {
        play.startQuest(player, NAME, 1);
        doReturn(false)
                .when(bag)
                .collect(any(), any(), eq(SOUL_CORE), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());

        killOrcs(119);

        final ArgumentCaptor<Double> chances = ArgumentCaptor.forClass(Double.class);
        verify(bag, times(20))
                .collect(eq(player), any(), eq(SOUL_CORE), eq(1L), eq(1L), eq(0L), chances.capture(), eq(true));
        assertThat(chances.getAllValues())
                .containsExactlyElementsOf(IntStream.rangeClosed(1, 20)
                        .mapToObj(part -> part / 20.0)
                        .toList());
    }

    /** Two lots of the killer and one of the member. */
    @ParameterizedTest(name = "lot {0}")
    @CsvSource({"0, true", "1, true", "2, false"})
    void kill_shouldCountForOneOfTheParty(int lot, boolean forTheKiller) {
        final Player member = person(2);
        formAParty(player, member);
        play.startQuest(player, NAME, 1);
        play.startQuest(member, NAME, 1);
        draw = lot;

        play.kill(player, RAGNA_ORC);

        verify(bag).collect(any(), any(), eq(AMULET), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
        verify(bag)
                .collect(
                        eq(forTheKiller ? player : member),
                        any(),
                        eq(AMULET),
                        anyLong(),
                        anyLong(),
                        anyLong(),
                        anyDouble(),
                        anyBoolean());
    }

    @Test
    void kill_shouldCountForTheMemberOnTheQuest_whenAStrangerStrikesLast() {
        final Player stranger = person(2);
        formAParty(stranger, player);
        play.startQuest(player, NAME, 1);

        play.kill(stranger, RAGNA_ORC);

        verify(bag).collect(eq(player), any(), eq(AMULET), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
        assertThat(bag.content()).isEqualTo(Map.of(AMULET, 1L));
    }

    @Test
    void altar_shouldStandFromTheStartOfTheServer_andNothingHurtsIt() {
        play.start();

        verify(spawns).spawn(ALTAR, new Location(74_120, -101_920, -960, 32_760));
        verify(death).prevent(came.getFirst());
        assertThat(came).hasSize(1);
    }

    @Test
    void altar_shouldStayAway_untilTheTimeThatOutlivesARestart() {
        setTheReturnIn(Duration.ofHours(1));

        play.start();
        play.pass(Duration.ofHours(1).minusSeconds(1));
        assertThat(came).isEmpty();
        play.pass(Duration.ofSeconds(1));

        assertThat(idsOf(came)).containsExactly(ALTAR);
    }

    @Test
    void altar_shouldBeThereAtOnce_whenItsTimeHasPassedDuringARestart() {
        setTheReturnIn(Duration.ofHours(-1));

        play.start();
        play.pass(Duration.ofMillis(1));

        assertThat(idsOf(came)).containsExactly(ALTAR);
        assertThat(storedReturn()).isZero();
    }

    @Test
    void curse_shouldFallEveryThreeSeconds_onWhoHasNoPendant() {
        final Player protectedOne = person(2);
        final Player fallen = person(3);
        doReturn(true).when(bag).has(protectedOne, PENDANT);
        when(fallen.isDead()).thenReturn(true);
        inTheZone.addAll(List.of(player, protectedOne, fallen));
        final Attackable altar = altar();

        play.pass(Duration.ofMillis(2_999));
        verifyNoInteractions(casting);
        play.pass(Duration.ofMillis(1));
        verify(casting).strike(altar, player, CURSE);
        play.pass(Duration.ofSeconds(3));

        verify(casting, times(2)).strike(altar, player, CURSE);
        verify(casting, times(2)).strike(any(), any(), any());
    }

    @Test
    void curse_shouldBeSeenToComeFromTheAltar() {
        when(player.getObjectId()).thenReturn(77);
        inTheZone.add(player);
        final Attackable altar = altar();

        play.pass(Duration.ofSeconds(3));

        final ArgumentCaptor<SkillAnimationPlayed> look = ArgumentCaptor.forClass(SkillAnimationPlayed.class);
        replication.verify(() -> Replication.emit(eq(altar), look.capture()));
        assertThat(look.getValue().handle()).isEqualTo(ALTAR);
        assertThat(look.getValue().targetHandle()).isEqualTo(77);
        assertThat(look.getValue().skillId()).isEqualTo(6148);
        assertThat(look.getValue().time()).isEqualTo(Duration.ofSeconds(1));
    }

    @Test
    void curse_shouldNotComeOftener_forWhoStrikesTheAltar() {
        play.startQuest(player, NAME, 1);
        inTheZone.add(player);
        final Attackable altar = altar();
        for (int hit = 0; hit < 10; hit++) {
            play.attack(player, altar, false);
        }

        play.pass(Duration.ofSeconds(3));

        verify(casting, times(1)).strike(any(), any(), any());
    }

    @Test
    void curse_shouldEndWithTheAltar_thoughItsRemainsLieThere() {
        inTheZone.add(player);
        final Attackable varangka = calledVarangka();
        bag.takeAll(player, PENDANT);
        slay(person(2), varangka);
        clearInvocations(casting);

        play.pass(Duration.ofSeconds(3));

        verifyNoInteractions(casting);
    }

    @Test
    void hit_shouldCallVarangkaWithBothHelpers_andAllRunAtThePlayer() {
        play.startQuest(player, NAME, 1);
        bag.with(PENDANT, 1);
        final Attackable altar = altar();
        draw = 19;

        play.attack(player, altar, false);

        assertThat(idsOf(came)).containsExactly(ALTAR, VARANGKA, RETAINER, PAGE);
        verify(spawns).spawn(VARANGKA, new Location(74_914, -101_922, -967));
        verify(spawns).spawn(RETAINER, new Location(74_924, -101_912, -967));
        verify(spawns).spawn(PAGE, new Location(74_924, -101_912, -967));
        for (Attackable one : came.subList(1, 4)) {
            verify(ai).attack(one, player, 99_999);
        }
        assertThat(bag.content()).isEqualTo(Map.of(PENDANT, 1L));
    }

    @Test
    void helpers_shouldStandAtMostFiftyStepsBesideHer() {
        highest = true;

        calledVarangka();

        verify(spawns).spawn(RETAINER, new Location(74_964, -101_872, -967));
        verify(spawns).spawn(PAGE, new Location(74_964, -101_872, -967));
    }

    @ParameterizedTest(name = "on the quest: {0}, with the pendant: {1}, draw {2}")
    @CsvSource({"true, true, 20", "false, true, 0", "true, false, 0"})
    void hit_shouldCallNobody(boolean onTheQuest, boolean withThePendant, int drawn) {
        if (onTheQuest) {
            play.startQuest(player, NAME, 1);
        }
        if (withThePendant) {
            bag.with(PENDANT, 1);
        }
        final Attackable altar = altar();
        draw = drawn;

        play.attack(player, altar, false);

        assertThat(idsOf(came)).containsExactly(ALTAR);
    }

    @ParameterizedTest(name = "while {0} stands there")
    @ValueSource(ints = {VARANGKA, RETAINER, PAGE})
    void hit_shouldCallNobody_whileOneOfThemStandsThere(int standing) {
        play.startQuest(player, NAME, 1);
        bag.with(PENDANT, 1);
        final Attackable altar = altar();
        final Attackable one = play.npc(standing);
        inTheWorld.add(one);

        play.attack(player, altar, false);
        assertThat(came).hasSize(1);
        when(one.isDead()).thenReturn(true);
        play.attack(player, altar, false);

        assertThat(came).hasSize(4);
    }

    /** The news of the last blows comes after the death of both. */
    @Test
    void hit_shouldCallNobody_whenTheAltarIsGone() {
        final Attackable varangka = calledVarangka();
        final Attackable altar = came.getFirst();
        bag.with(PENDANT, 1);
        slay(player, varangka);

        play.attack(player, altar, false);

        assertThat(came).hasSize(4);
    }

    @ParameterizedTest(name = "{0}, the longest absence: {1}")
    @CsvSource({RETAINER + ", false", RETAINER + ", true", PAGE + ", false", PAGE + ", true"})
    void helper_shouldComeBackBesideVarangka_andAttackHerWorstEnemy(int id, boolean longest) {
        final Player enemy = person(2);
        final Attackable varangka = calledVarangka();
        when(varangka.getLocation()).thenReturn(WHERE_SHE_FIGHTS);
        when(ai.enemyOf(varangka)).thenReturn(enemy);
        highest = longest;
        slay(player, helper(id));

        play.pass(Duration.ofMinutes(longest ? 2 : 1).minusSeconds(1));
        assertThat(came).hasSize(4);
        play.pass(Duration.ofSeconds(1));

        verify(spawns).spawnNear(id, WHERE_SHE_FIGHTS);
        assertThat(came).hasSize(5);
        verify(ai).attack(came.getLast(), enemy, 99_999);
    }

    @Test
    void helper_shouldComeBackEachTime_andAttackNobody_whenVarangkaHatesNobody() {
        calledVarangka();
        clearInvocations(ai);
        slay(player, helper(RETAINER));
        theBodiesVanish(helper(RETAINER));
        play.pass(Duration.ofMinutes(1));

        slay(player, came.getLast());
        play.pass(Duration.ofMinutes(1));

        assertThat(idsOf(came)).containsExactly(ALTAR, VARANGKA, RETAINER, PAGE, RETAINER, RETAINER);
        verify(ai, never()).attack(any(), any(), anyInt());
    }

    @ParameterizedTest(name = "the body is gone: {0}")
    @ValueSource(booleans = {false, true})
    void helper_shouldNotComeBack_onceVarangkaIsDead(boolean decayed) {
        final Attackable varangka = calledVarangka();
        slay(player, helper(RETAINER));
        slay(player, varangka);
        // The page goes with her.
        play.die(helper(PAGE));
        if (decayed) {
            theBodiesVanish(varangka);
        }

        play.pass(Duration.ofMinutes(2));

        assertThat(came).hasSize(4);
    }

    @Test
    void helper_shouldNotComeBack_onceVarangkaHasLeft() {
        calledVarangka();
        passMinutes(9);
        highest = true;
        slay(player, helper(RETAINER));

        passMinutes(3);

        verify(spawns, never()).spawnNear(anyInt(), any());
    }

    @ParameterizedTest(name = "after {1} hours")
    @CsvSource({"false, 4", "true, 8"})
    void altar_shouldGoWithVarangka_andComeBackHoursLater_whoeverSlewHer(boolean longest, int hours) {
        final Attackable varangka = calledVarangka();
        highest = longest;

        slay(person(2), varangka);

        for (int id : new int[] {ALTAR, RETAINER, PAGE}) {
            verify(death).kill(helper(id), null);
        }
        verify(death, times(3)).kill(any(), any());
        theBodiesVanish(came.toArray(Npc[]::new));
        play.pass(Duration.ofHours(hours).minusSeconds(1));
        assertThat(came).hasSize(4);
        play.pass(Duration.ofSeconds(1));
        assertThat(idsOf(came)).containsExactly(ALTAR, VARANGKA, RETAINER, PAGE, ALTAR);

        play.attack(player, came.getLast(), false);
        assertThat(came).as("she can be called again").hasSize(8);
    }

    /** Neither credit nor news of a kill. */
    @Test
    void altar_shouldGoWithVarangka_whenNobodyIsCreditedWithHerDeath() {
        final Attackable varangka = calledVarangka();
        when(varangka.isDead()).thenReturn(true);

        play.die(varangka);

        verify(death).kill(came.getFirst(), null);
        assertThat(untilTheStoredReturn()).isEqualTo(Duration.ofHours(4));
    }

    @Test
    void victory_shouldTakeOnePendant_andBringNoTrophy() {
        final Attackable varangka = calledVarangka();
        bag.with(PENDANT, 1);

        slay(player, helper(RETAINER));
        slay(player, helper(PAGE));
        slay(player, varangka);

        assertThat(bag.content()).isEqualTo(Map.of(PENDANT, 1L));
    }

    @Test
    void victoryOfTheParty_shouldTakeThePendantOfTheCaller_whateverTheDraw() {
        final Player member = person(2);
        formAParty(player, member);
        play.startQuest(member, NAME, 1);
        final Attackable varangka = calledVarangka();
        draw = 0;

        slay(member, varangka);

        verify(bag).take(player, PENDANT, 1);
        verify(bag, never()).take(eq(member), eq(PENDANT), anyLong());
        assertThat(bag.content()).isEmpty();
    }

    @ParameterizedTest(name = "in one party: {0}, the caller {1} away")
    @CsvSource({"false, 0", "true, 50000"})
    void victoryOfOthers_shouldLeaveThePendantToTheCaller(boolean inOneParty, int distance) {
        final Player other = person(2);
        play.startQuest(other, NAME, 1);
        if (inOneParty) {
            formAParty(player, other);
        }
        final Attackable varangka = calledVarangka();
        when(player.getX()).thenReturn(distance);

        slay(other, varangka);

        assertThat(bag.content()).isEqualTo(Map.of(PENDANT, 1L));
    }

    @Test
    void varangka_shouldLeaveWithHerHelpersAfterTenMinutes_andComeAtTheNextCall() {
        final Attackable varangka = calledVarangka();
        final List<Attackable> company = List.copyOf(came.subList(1, 4));

        passMinutes(9);
        play.pass(Duration.ofSeconds(59));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));

        company.forEach(one -> verify(spawns).despawn(one));
        verify(spawns, times(3)).despawn(any());
        verify(death, never()).kill(any(), any());
        assertThat(varangka.isDead()).isFalse();
        assertThat(storedReturn()).as("no wait of hours").isZero();
        play.attack(player, came.getFirst(), false);
        assertThat(idsOf(came)).containsExactly(ALTAR, VARANGKA, RETAINER, PAGE, VARANGKA, RETAINER, PAGE);
    }

    @ParameterizedTest(name = "{0} fights")
    @ValueSource(ints = {VARANGKA, RETAINER, PAGE})
    void varangka_shouldStay_whileOneOfThemFights(int fighting) {
        calledVarangka();
        passMinutes(8);
        when(helper(fighting).isInCombat()).thenReturn(true);
        play.pass(Duration.ofMinutes(1));
        when(helper(fighting).isInCombat()).thenReturn(false);

        passMinutes(9);
        play.pass(Duration.ofSeconds(59));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));

        verify(spawns, times(3)).despawn(any());
    }

    /** The kill is told a while after the death. */
    @Test
    void varangka_shouldNotLeave_whenSheHasJustDied() {
        final Attackable varangka = calledVarangka();
        passMinutes(9);
        play.pass(Duration.ofSeconds(59));
        when(varangka.isDead()).thenReturn(true);
        play.die(varangka);

        play.pass(Duration.ofSeconds(1));
        play.kill(player, varangka);

        verify(spawns, never()).despawn(any());
        assertThat(bag.content()).isEmpty();
    }

    private Player person(int objectId) {
        final Player person = play.player();
        when(person.getObjectId()).thenReturn(objectId);
        when(person.getLevel()).thenReturn(80);
        return person;
    }

    private static void formAParty(Player... members) {
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(members)))
                .when(party)
                .collectMembers(any());
        for (Player member : members) {
            when(member.getParty()).thenReturn(party);
            when(member.isInParty()).thenReturn(true);
        }
    }

    private void killOrcs(int count) {
        for (int kill = 0; kill < count; kill++) {
            play.kill(player, RAGNA_ORC);
        }
    }

    private Attackable altar() {
        play.start();
        return came.getFirst();
    }

    /** By the player, who has one pendant. */
    private Attackable calledVarangka() {
        play.startQuest(player, NAME, 1);
        bag.with(PENDANT, 1);
        play.attack(player, altar(), false);
        return helper(VARANGKA);
    }

    /** The first of this kind that has come. */
    private Attackable helper(int id) {
        return came.stream().filter(npc -> npc.getId() == id).findFirst().orElseThrow();
    }

    /** One by one: a leap of the clock is one look at whether they fight. */
    private void passMinutes(int minutes) {
        for (int minute = 0; minute < minutes; minute++) {
            play.pass(Duration.ofMinutes(1));
        }
    }

    /** The death, and the news of the kill after it. */
    private void slay(Player killer, Attackable npc) {
        when(npc.isDead()).thenReturn(true);
        play.die(npc);
        play.kill(killer, npc);
    }

    private Attackable bring(int id) {
        final Attackable npc = play.npc(id);
        Lives.begin(npc);
        came.add(npc);
        inTheWorld.add(npc);
        return npc;
    }

    private void theBodiesVanish(Npc... bodies) {
        WorldLoopExtension.runInPass(() -> List.of(bodies).forEach(this::decay));
    }

    private void decay(Npc npc) {
        when(npc.isDecayed()).thenReturn(true);
        inTheWorld.remove(npc);
        Lives.end(npc);
    }

    private static List<Integer> idsOf(List<Attackable> npcs) {
        return npcs.stream().map(Npc::getId).toList();
    }

    private static void setTheReturnIn(Duration time) {
        WorldLoopExtension.runInPass(
                () -> ServerValue.named(NAME, "altarAgainAt").set(ClockBridge.wallMillis() + time.toMillis()));
    }

    private static long storedReturn() {
        return WorldLoopExtension.callInPass(
                () -> ServerValue.named(NAME, "altarAgainAt").get());
    }

    private static Duration untilTheStoredReturn() {
        return WorldLoopExtension.callInPass(
                () -> Duration.ofMillis(ServerValue.named(NAME, "altarAgainAt").get() - ClockBridge.wallMillis()));
    }
}
