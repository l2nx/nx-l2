/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.TerritoryWarScripts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.clan.ClanMembershipChanged;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.AntiFeedManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.pvp.PvpSettings;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.quest.view.QuestLogShown;
import app.l2nx.highfive.script.PlayerPlay;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00147_PathtoBecominganEliteMercenary.Q00147_PathtoBecominganEliteMercenary;
import app.l2nx.highfive.scripts.quests.Q00148_PathtoBecominganExaltedMercenary.Q00148_PathtoBecominganExaltedMercenary;
import app.l2nx.highfive.scripts.quests.Q00176_StepsForHonor.Q00176_StepsForHonor;
import app.l2nx.highfive.territory.TerritoryWarBegan;
import app.l2nx.highfive.territory.TerritoryWarEnded;
import app.l2nx.highfive.territory.TerritoryWars;
import app.l2nx.highfive.territory.WarPoint;
import app.l2nx.highfive.world.combat.CreatureDied;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.PVP")
class TerritoryWarQuestsTest {
    private static final int OWN = 81;
    private static final int ENEMY = 82;
    private static final int NOBODY = 0;

    private static final String FOR_GLUDIO = "Q00717_ForTheSakeOfTheTerritoryGludio";
    private static final String FOR_DION = "Q00718_ForTheSakeOfTheTerritoryDion";
    private static final String PROTECT_CATAPULT = "Q00729_ProtectTheTerritoryCatapult";
    private static final String PROTECT_SAFE = "Q00730_ProtectTheSuppliesSafe";
    private static final String PROTECT_MILITARY = "Q00731_ProtectTheMilitaryAssociationLeader";
    private static final String PROTECT_RELIGIOUS = "Q00732_ProtectTheReligiousAssociationLeader";
    private static final String PROTECT_ECONOMIC = "Q00733_ProtectTheEconomicAssociationLeader";
    private static final String KNIGHTS = "Q00734_PierceThroughAShield";
    private static final String WARRIORS = "Q00735_MakeSpearsDull";
    private static final String MAGES = "Q00736_WeakenTheMagic";
    private static final String HEALERS = "Q00737_DenyBlessings";
    private static final String KEY_TARGETS = "Q00738_DestroyKeyTargets";
    private static final String ELITE_MERCENARY = "Q00147_PathtoBecominganEliteMercenary";

    private static final Duration A_LINE = Duration.ofSeconds(10);

    private final ManualGameClock clock = new ManualGameClock(WorldLoopExtension.WALL_START, ZoneOffset.UTC);
    private boolean mostAreDrawn;
    private final FixedClockBinding binding = FixedClockBinding.bind(clock, () -> new RandomGenerator() {
        @Override
        public long nextLong() {
            throw new AssertionError("a draw the test does not know");
        }

        @Override
        public int nextInt(int origin, int bound) {
            return mostAreDrawn ? bound - 1 : origin;
        }
    });

    private final TerritoryWarManager manager = mock(TerritoryWarManager.class);
    private final TerritoryWars wars = new TerritoryWars(manager);
    private final Quests quests = spy(new Quests());
    private final TerritoryWarQuests script = new TerritoryWarQuests(wars, quests);
    private final ScriptPlay play = new ScriptPlay(script);
    private final PlayerPlay players = new PlayerPlay(play, script);
    private final Player player = fighter(OWN);

    @BeforeEach
    void beginTheWar() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        WorldLoopExtension.runInPass(() -> {
            final Items items = mock(Items.class);
            ScriptPlay.register(new Q00147_PathtoBecominganEliteMercenary(quests, items));
            ScriptPlay.register(new Q00148_PathtoBecominganExaltedMercenary(quests, items));
            ScriptPlay.register(new Q00176_StepsForHonor(quests, items, wars));
        });
        when(manager.isTWInProgress()).thenReturn(true);
    }

    @AfterEach
    void close() {
        play.close();
        binding.close();
    }

    private Player fighter(int territory) {
        final Player fighter = play.player();
        when(fighter.controller()).thenReturn(fighter);
        when(fighter.getLevel()).thenReturn(61);
        when(fighter.getPlayerClass()).thenReturn(PlayerClass.PALADIN);
        fightsFor(fighter, territory);
        return fighter;
    }

    private void fightsFor(Player fighter, int territory) {
        when(manager.getRegisteredTerritoryId(fighter)).thenReturn(territory);
    }

    private void fightersAre(Player... fighters) {
        when(manager.fighters()).thenReturn(List.of(fighters));
        inTheGameAre(fighters);
    }

    private void inTheGameAre(Player... players) {
        when(manager.everybodyInTheGame()).thenReturn(List.of(players));
    }

    private void standFor(int territory, Npc... npcs) {
        when(manager.standingNpcs(territory)).thenReturn(List.of(npcs));
    }

    private static List<String> questsOf(Player fighter) {
        return WorldLoopExtension.callInPass(() -> QuestLog.startedBy(fighter).stream()
                .map(quest -> quest.getName())
                .toList());
    }

    private void fall(Creature fallen, Creature killer) {
        play.happens(new CreatureDied(fallen, killer));
    }

    private void slay(Player killer, int enemies) {
        for (int i = 0; i < enemies; i++) {
            fall(fighter(ENEMY), killer);
        }
    }

    private static ScreenLineShown line(NpcStringId text, String... parameters) {
        return ScreenLineShown.of(text, A_LINE, parameters);
    }

    private static Player inAPartyWith(Player killer, Player... comrades) {
        final Party party = mock(Party.class);
        final List<Player> members =
                Stream.concat(Stream.of(killer), Arrays.stream(comrades)).toList();
        when(party.getMembers()).thenReturn(members);
        members.forEach(member -> when(member.getParty()).thenReturn(party));
        return killer;
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({
        "Q00717_ForTheSakeOfTheTerritoryGludio, 717",
        "Q00718_ForTheSakeOfTheTerritoryDion, 718",
        "Q00719_ForTheSakeOfTheTerritoryGiran, 719",
        "Q00720_ForTheSakeOfTheTerritoryOren, 720",
        "Q00721_ForTheSakeOfTheTerritoryAden, 721",
        "Q00722_ForTheSakeOfTheTerritoryInnadril, 722",
        "Q00723_ForTheSakeOfTheTerritoryGoddard, 723",
        "Q00724_ForTheSakeOfTheTerritoryRune, 724",
        "Q00725_ForTheSakeOfTheTerritorySchuttgart, 725",
        "Q00729_ProtectTheTerritoryCatapult, 729",
        "Q00730_ProtectTheSuppliesSafe, 730",
        "Q00731_ProtectTheMilitaryAssociationLeader, 731",
        "Q00732_ProtectTheReligiousAssociationLeader, 732",
        "Q00733_ProtectTheEconomicAssociationLeader, 733",
        "Q00734_PierceThroughAShield, 734",
        "Q00735_MakeSpearsDull, 735",
        "Q00736_WeakenTheMagic, 736",
        "Q00737_DenyBlessings, 737",
        "Q00738_DestroyKeyTargets, 738"
    })
    void quest_shouldKeepTheNameItIsStoredBy_andItsNumberInTheLog(String name, int number) {
        play.startQuest(player, name, 1);

        assertThat(WorldLoopExtension.callInPass(() -> QuestLog.entriesOf(player)))
                .extracting(QuestLogShown.Entry::questId)
                .containsExactly(number);
    }

    @Nested
    class Course {
        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource({
            "81, Q00717_ForTheSakeOfTheTerritoryGludio",
            "82, Q00718_ForTheSakeOfTheTerritoryDion",
            "83, Q00719_ForTheSakeOfTheTerritoryGiran",
            "84, Q00720_ForTheSakeOfTheTerritoryOren",
            "85, Q00721_ForTheSakeOfTheTerritoryAden",
            "86, Q00722_ForTheSakeOfTheTerritoryInnadril",
            "87, Q00723_ForTheSakeOfTheTerritoryGoddard",
            "88, Q00724_ForTheSakeOfTheTerritoryRune",
            "89, Q00725_ForTheSakeOfTheTerritorySchuttgart"
        })
        void begin_shouldGiveEachFighterTheQuestOfItsTerritory_withoutASound(int territory, String quest) {
            fightsFor(player, territory);
            fightersAre(player);

            play.happens(new TerritoryWarBegan());

            assertThat(questsOf(player)).containsExactly(quest);
            assertThat(play.stepOf(player, quest)).isEqualTo(1);
            verify(player, never()).tell(any(SoundPlayed.class));
        }

        @Test
        void begin_shouldGoThroughTheFightersInTurns_andWhoLeavesHasItsTurnFirst() {
            final Player leaving = fighter(OWN);
            fightersAre(player, leaving);

            try (BusyMassWork others = new BusyMassWork()) {
                play.happens(new TerritoryWarBegan());
                assertThat(questsOf(leaving)).isEmpty();

                WorldLoopExtension.runInPass(() -> MassWork.finish(leaving));
                assertThat(questsOf(leaving)).containsExactly(FOR_GLUDIO);
                assertThat(questsOf(player)).isEmpty();

                others.end();
            }

            assertThat(questsOf(player)).containsExactly(FOR_GLUDIO);
        }

        @Test
        void begin_shouldGiveNothing_toWhoFightsForNobodyWhenItsTurnComes() {
            fightersAre(player);

            try (BusyMassWork others = new BusyMassWork()) {
                play.happens(new TerritoryWarBegan());
                fightsFor(player, NOBODY);
                others.end();
            }

            assertThat(questsOf(player)).isEmpty();
        }

        @ParameterizedTest(name = "in a war: {0}, for the territory {1}")
        @CsvSource({"true, 81, 1", "false, 81, 0", "true, 0, 0"})
        void entry_shouldGiveTheQuestOfTheTerritory_toAFighterInAWar(boolean war, int territory, int expected) {
            when(manager.isTWInProgress()).thenReturn(war);
            fightsFor(player, territory);

            players.enter(player);

            assertThat(questsOf(player)).hasSize(expected);
        }

        @ParameterizedTest(name = "into a clan: {0}")
        @ValueSource(booleans = {true, false})
        void comer_shouldGetWhatIsUnderAttackInItsTerritory_afterTheFirstBlow(boolean intoAClan) {
            fightersAre();
            final Attackable catapult = play.npc(36499);
            final Attackable safe = play.npc(36591);
            final Attackable ofTheEnemy = play.npc(36514);
            standFor(OWN, catapult, safe, play.npc(36508));
            standFor(ENEMY, ofTheEnemy);
            play.attack(fighter(ENEMY), catapult, false);
            play.attack(fighter(ENEMY), safe, false);
            play.attack(fighter(OWN), ofTheEnemy, false);
            standFor(OWN, catapult, play.npc(36508));

            if (intoAClan) {
                play.happens(new ClanMembershipChanged(player));
            } else {
                players.enter(player);
            }

            assertThat(questsOf(player)).containsExactlyInAnyOrder(FOR_GLUDIO, PROTECT_CATAPULT);
        }

        @Test
        void newMember_shouldGetNothing_withoutAWar() {
            when(manager.isTWInProgress()).thenReturn(false);

            play.happens(new ClanMembershipChanged(player));

            assertThat(questsOf(player)).isEmpty();
        }

        @ParameterizedTest(name = "then for {0}: {1}")
        @CsvSource({"0, ", "82, Q00718_ForTheSakeOfTheTerritoryDion"})
        void whoLeavesTheClan_shouldLoseTheQuestsOfItsSide_butNoHunt(int territory, String quest) {
            fightersAre(player);
            play.happens(new TerritoryWarBegan());
            play.attack(fighter(ENEMY), play.npc(36499), false);
            fall(fighter(ENEMY), player);
            assertThat(questsOf(player)).containsExactlyInAnyOrder(FOR_GLUDIO, PROTECT_CATAPULT, KNIGHTS);

            fightsFor(player, territory);
            play.happens(new ClanMembershipChanged(player));

            assertThat(questsOf(player))
                    .containsExactlyInAnyOrderElementsOf(
                            Stream.of(quest, KNIGHTS).filter(Objects::nonNull).toList());
        }

        /** Such as with a subclass below level 40. */
        @Test
        void end_shouldEndTheQuests_alsoOfWhoFightsNoMore() {
            fightersAre(player);
            play.happens(new TerritoryWarBegan());
            fightersAre();
            inTheGameAre(player);
            fightsFor(player, NOBODY);

            play.happens(new TerritoryWarEnded());

            assertThat(questsOf(player)).isEmpty();
        }

        /** The side is another one by now, and the quests of the old one end as well. */
        @Test
        void end_shouldEndTheQuestsOfAllTerritoriesAndOfAllThatIsProtected_inTurns_butNoHunt() {
            fightersAre(player);
            play.happens(new TerritoryWarBegan());
            play.attack(fighter(ENEMY), play.npc(36499), false);
            fightsFor(player, ENEMY);
            players.enter(player);
            fall(fighter(83), player);
            assertThat(questsOf(player)).containsExactlyInAnyOrder(FOR_GLUDIO, FOR_DION, PROTECT_CATAPULT, KNIGHTS);
            clearInvocations(player);

            try (BusyMassWork others = new BusyMassWork()) {
                play.happens(new TerritoryWarEnded());
                assertThat(questsOf(player)).hasSize(4);

                others.end();
            }

            assertThat(questsOf(player)).containsExactly(KNIGHTS);
            verify(player, never()).tell(any(SoundPlayed.class));
            fall(fighter(83), player);
            verify(player).tell(line(NpcStringId.YOU_HAVE_DEFEATED_S2_OF_S1_KNIGHTS, "10", "2"));
        }

        @Test
        void begin_shouldGiveTheQuestAgain_inASecondWar() {
            fightersAre(player);

            play.happens(new TerritoryWarBegan());
            play.happens(new TerritoryWarEnded());
            assertThat(questsOf(player)).isEmpty();
            play.happens(new TerritoryWarBegan());

            assertThat(questsOf(player)).containsExactly(FOR_GLUDIO);
            assertThat(play.stepOf(player, FOR_GLUDIO)).isEqualTo(1);
        }
    }

    @Nested
    class ADeath {
        private static Stream<Arguments> hunts() {
            return Stream.of(
                    arguments(
                            KNIGHTS,
                            Set.of(
                                    PlayerClass.PALADIN,
                                    PlayerClass.DARK_AVENGER,
                                    PlayerClass.TEMPLE_KNIGHT,
                                    PlayerClass.SHILLIEN_KNIGHT)),
                    arguments(
                            WARRIORS,
                            Set.of(
                                    PlayerClass.GLADIATOR,
                                    PlayerClass.WARLORD,
                                    PlayerClass.TREASURE_HUNTER,
                                    PlayerClass.HAWKEYE,
                                    PlayerClass.SWORDSINGER,
                                    PlayerClass.PLAINS_WALKER,
                                    PlayerClass.SILVER_RANGER,
                                    PlayerClass.BLADEDANCER,
                                    PlayerClass.ABYSS_WALKER,
                                    PlayerClass.PHANTOM_RANGER,
                                    PlayerClass.DESTROYER,
                                    PlayerClass.TYRANT,
                                    PlayerClass.BOUNTY_HUNTER,
                                    PlayerClass.BERSERKER,
                                    PlayerClass.MALE_SOULBREAKER,
                                    PlayerClass.FEMALE_SOULBREAKER,
                                    PlayerClass.ARBALESTER,
                                    PlayerClass.INSPECTOR)),
                    arguments(
                            MAGES,
                            Set.of(
                                    PlayerClass.SORCERER,
                                    PlayerClass.NECROMANCER,
                                    PlayerClass.WARLOCK,
                                    PlayerClass.SPELLSINGER,
                                    PlayerClass.ELEMENTAL_SUMMONER,
                                    PlayerClass.SPELLHOWLER,
                                    PlayerClass.PHANTOM_SUMMONER)),
                    arguments(
                            HEALERS,
                            Set.of(
                                    PlayerClass.BISHOP,
                                    PlayerClass.PROPHET,
                                    PlayerClass.ELDER,
                                    PlayerClass.SHILLIEN_ELDER,
                                    PlayerClass.WARCRYER)),
                    arguments(KEY_TARGETS, Set.of(PlayerClass.OVERLORD, PlayerClass.WARSMITH)));
        }

        private static List<PlayerClass> withTheThird(Set<PlayerClass> classes) {
            return Arrays.stream(PlayerClass.values())
                    .filter(each -> classes.stream().anyMatch(each::equalsOrChildOf))
                    .toList();
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("hunts")
        void death_shouldCountInTheHuntOfTheClass_andInNoOther(String hunt, Set<PlayerClass> classes) {
            for (PlayerClass fallenClass : withTheThird(classes)) {
                final Player killer = fighter(OWN);
                final Player fallen = fighter(ENEMY);
                when(fallen.getPlayerClass()).thenReturn(fallenClass);

                fall(fallen, killer);

                assertThat(questsOf(killer)).as(fallenClass.name()).containsExactly(hunt);
            }
        }

        /** One in none of the tables would count for nobody. */
        @Test
        void hunts_shouldNameEveryClassOfTheSecondAndTheThirdTransfer() {
            final List<PlayerClass> hunted = hunts().flatMap(
                            hunt -> withTheThird((Set<PlayerClass>) hunt.get()[1]).stream())
                    .toList();

            assertThat(hunted)
                    .containsExactlyInAnyOrderElementsOf(Arrays.stream(PlayerClass.values())
                            .filter(each -> each.level() >= 2)
                            .toList());
        }

        @Test
        void death_shouldCountTheClassOfThatMoment() {
            final Player fallen = fighter(ENEMY);
            fightersAre(fallen);
            play.happens(new TerritoryWarBegan());
            when(fallen.getPlayerClass()).thenReturn(PlayerClass.CARDINAL);

            fall(fallen, player);

            assertThat(questsOf(player)).containsExactly(HEALERS);
        }

        private void counts(Player fighter, boolean point, boolean enemy) {
            verify(manager, times(point ? 1 : 0)).givePoint(fighter, WarPoint.PLAYER_KILL);
            assertThat(questsOf(fighter)).hasSize(enemy ? 1 : 0);
        }

        @ParameterizedTest(name = "the killer of {0}, the fallen one of {1} and level {2}, a war: {3}")
        @CsvSource({
            "81, 82, 61, true, true",
            "81, 82, 60, true, false",
            "81, 81, 61, true, false",
            "81, 0, 61, true, false",
            "0, 82, 61, true, false",
            "81, 82, 61, false, false"
        })
        void death_shouldCountForAnEnemyOfLevel61_inAWar(
                int territory, int territoryOfTheFallen, int level, boolean war, boolean counts) {
            fightsFor(player, territory);
            final Player fallen = fighter(territoryOfTheFallen);
            when(fallen.getLevel()).thenReturn(level);
            when(manager.isTWInProgress()).thenReturn(war);

            fall(fallen, player);

            counts(player, counts, counts);
        }

        @Test
        void death_shouldCountForNobody_byAnNpcByNobodyAndByItself() {
            final Player fallen = fighter(ENEMY);
            // A member of another side alone is no reason to count it.
            inAPartyWith(fallen, player);

            fall(fallen, play.npc(36511));
            fall(fallen, null);
            fall(fallen, fallen);

            counts(player, false, false);
        }

        @Test
        void death_shouldCountOnlyThatOfAPlayer() {
            final Player master = fighter(ENEMY);
            final Servitor servitor = mock(Servitor.class);
            when(servitor.controller()).thenReturn(master);
            when(servitor.getLevel()).thenReturn(80);

            fall(servitor, player);
            fall(play.npc(36511), player);

            counts(player, false, false);
        }

        @Test
        void death_shouldCountForThoseOfThePartyNearby_whoFightForAnotherTerritory() {
            final Player near = fighter(OWN);
            final Player far = fighter(OWN);
            when(far.getX()).thenReturn(2_001);
            final Player ofTheFallen = fighter(ENEMY);
            final Player stranger = fighter(NOBODY);
            inAPartyWith(player, near, far, ofTheFallen, stranger);

            fall(fighter(ENEMY), player);

            counts(player, true, true);
            counts(near, true, true);
            counts(far, false, false);
            counts(ofTheFallen, false, false);
            counts(stranger, false, false);
        }

        /** An enemy of the fallen one wins the victory, for itself and its party. */
        @ParameterizedTest(name = "the killer fights for {0}")
        @ValueSource(ints = {ENEMY, NOBODY})
        void death_shouldCountForNobody_whenTheKillerIsNoEnemyOfTheFallenOne(int territory) {
            fightsFor(player, territory);
            final Player near = fighter(OWN);
            inAPartyWith(player, near);

            fall(fighter(ENEMY), player);

            counts(player, false, false);
            counts(near, false, false);
        }

        @Test
        void death_shouldCountForNobody_whenTheFallenOneIsOfThePartyOfTheKiller() {
            final Player fallen = fighter(ENEMY);
            final Player near = fighter(OWN);
            inAPartyWith(player, near, fallen);

            fall(fallen, player);

            counts(player, false, false);
            counts(near, false, false);
        }

        /** As with any other victory over a player. */
        @Test
        void death_shouldNotCount_whenTheFallenOneDiedJustBefore() {
            final Player fallen = fighter(ENEMY);
            final GameClient client = mock(GameClient.class);
            when(fallen.getObjectId()).thenReturn(7);
            when(fallen.getClient()).thenReturn(client);

            try (ChangedSetting<PvpSettings> _ = ChangedSetting.of(
                    GameSettings.PVP,
                    "anti-feed.enabled=true",
                    "anti-feed.same-address=false",
                    "anti-feed.interval=2m")) {
                WorldLoopExtension.runInPass(
                        () -> AntiFeedManager.getInstance().setLastDeathTime(fallen.getObjectId()));
                fall(fallen, player);
                counts(player, false, false);

                clock.advance(Duration.ofMinutes(2));
                fall(fallen, player);
                counts(player, true, true);
            }
        }

        /** The point is for who is near the player, the enemy for who is near the one that has struck. */
        @Test
        void death_shouldMeasureTheEnemyFromTheServitor_andThePointFromItsMaster() {
            final Servitor servitor = mock(Servitor.class);
            when(servitor.controller()).thenReturn(player);
            when(servitor.getX()).thenReturn(5_000);
            final Player nearTheServitor = fighter(OWN);
            when(nearTheServitor.getX()).thenReturn(5_000);
            inAPartyWith(player, nearTheServitor);

            fall(fighter(ENEMY), servitor);

            counts(player, true, false);
            counts(nearTheServitor, false, true);
        }

        @Test
        void death_shouldCountForTheMasterOfAServitor_whoIsAlone() {
            final Servitor servitor = mock(Servitor.class);
            when(servitor.controller()).thenReturn(player);

            fall(fighter(ENEMY), servitor);

            counts(player, true, true);
        }
    }

    @Nested
    class AHunt {
        private static final int LEAST_KNIGHTS = 10;

        @ParameterizedTest(name = "{0}: {1}, the most are drawn: {2}, {3}")
        @CsvSource({
            "PALADIN, Q00734_PierceThroughAShield, false, 10, YOU_HAVE_DEFEATED_S2_OF_S1_KNIGHTS, YOU_WEAKENED_THE_ENEMY_S_DEFENSE",
            "PALADIN, Q00734_PierceThroughAShield, true, 15, YOU_HAVE_DEFEATED_S2_OF_S1_KNIGHTS, YOU_WEAKENED_THE_ENEMY_S_DEFENSE",
            "WARLORD, Q00735_MakeSpearsDull, false, 15, YOU_HAVE_DEFEATED_S2_OF_S1_WARRIORS_AND_ROGUES, YOU_WEAKENED_THE_ENEMY_S_ATTACK",
            "WARLORD, Q00735_MakeSpearsDull, true, 20, YOU_HAVE_DEFEATED_S2_OF_S1_WARRIORS_AND_ROGUES, YOU_WEAKENED_THE_ENEMY_S_ATTACK",
            "SORCERER, Q00736_WeakenTheMagic, false, 10, YOU_HAVE_DEFEATED_S2_OF_S1_ENEMIES, YOU_WEAKENED_THE_ENEMY_S_MAGIC",
            "SORCERER, Q00736_WeakenTheMagic, true, 15, YOU_HAVE_DEFEATED_S2_OF_S1_ENEMIES, YOU_WEAKENED_THE_ENEMY_S_MAGIC",
            "BISHOP, Q00737_DenyBlessings, false, 3, YOU_HAVE_DEFEATED_S2_OF_S1_HEALERS_AND_BUFFERS, YOU_HAVE_WEAKENED_THE_ENEMY_S_SUPPORT",
            "BISHOP, Q00737_DenyBlessings, true, 8, YOU_HAVE_DEFEATED_S2_OF_S1_HEALERS_AND_BUFFERS, YOU_HAVE_WEAKENED_THE_ENEMY_S_SUPPORT",
            "OVERLORD, Q00738_DestroyKeyTargets, false, 3, YOU_HAVE_DEFEATED_S2_OF_S1_WARSMITHS_AND_OVERLORDS, YOU_DESTROYED_THE_ENEMY_S_PROFESSIONALS",
            "OVERLORD, Q00738_DestroyKeyTargets, true, 8, YOU_HAVE_DEFEATED_S2_OF_S1_WARSMITHS_AND_OVERLORDS, YOU_DESTROYED_THE_ENEMY_S_PROFESSIONALS"
        })
        void hunt_shouldTellEachKill_andRewardTheLastOfTheNumberDrawn(
                PlayerClass fallenClass,
                String hunt,
                boolean most,
                int enemies,
                NpcStringId lineOfAKill,
                NpcStringId lineOfTheLast) {
            mostAreDrawn = most;
            final Player fallen = fighter(ENEMY);
            when(fallen.getPlayerClass()).thenReturn(fallenClass);

            for (int slain = 1; slain < enemies; slain++) {
                fall(fallen, player);

                verify(player).tell(line(lineOfAKill, String.valueOf(enemies), String.valueOf(slain)));
            }
            assertThat(questsOf(player)).containsExactly(hunt);
            isRewarded(0);

            fall(fallen, player);

            verify(player).tell(line(lineOfTheLast));
            WorldLoopExtension.runInPass(
                    () -> assertThat(QuestLog.has(player, hunt)).isFalse());
            isRewarded(1);
            verify(player, never()).tell(any(SoundPlayed.class));
        }

        private void isRewarded(int times) {
            verify(quests, times(times)).rewardExperience(player, 534_000, 51_000);
            verify(manager, times(times)).givePoint(player, WarPoint.QUEST);
        }

        @Test
        void hunt_shouldBeginAgain_onTheDayAfterItsReward() {
            slay(player, LEAST_KNIGHTS);
            isRewarded(1);

            clock.advance(Duration.ofHours(12).minusSeconds(1));
            slay(player, LEAST_KNIGHTS);
            isRewarded(1);
            assertThat(questsOf(player)).isEmpty();
            verify(manager, times(2 * LEAST_KNIGHTS)).givePoint(player, WarPoint.PLAYER_KILL);

            clock.advance(Duration.ofSeconds(1));
            slay(player, LEAST_KNIGHTS);
            isRewarded(2);
        }

        @Test
        void hunt_shouldLeaveTheLog_whenThePlayerGivesItUp_andGoOnWithTheNextEnemy() {
            slay(player, 2);
            mostAreDrawn = true;

            WorldLoopExtension.runInPass(() -> QuestLog.abandon(player, 734));
            assertThat(questsOf(player)).isEmpty();
            slay(player, 1);

            assertThat(questsOf(player)).containsExactly(KNIGHTS);
            verify(player).tell(line(NpcStringId.YOU_HAVE_DEFEATED_S2_OF_S1_KNIGHTS, "10", "3"));
        }

        @Test
        void hunt_shouldCountOfEachClassByItself() {
            slay(player, LEAST_KNIGHTS);
            final Player healer = fighter(ENEMY);
            when(healer.getPlayerClass()).thenReturn(PlayerClass.BISHOP);

            fall(healer, player);

            assertThat(questsOf(player)).containsExactly(HEALERS);
        }
    }

    /** One row for each territory: its catapult, its military, religious and economic leader, its safe and its guards. */
    private static final int[][] NPCS = {
        {81, 36499, 36508, 36510, 36513, 36591, 36509, 36511, 36512},
        {82, 36500, 36514, 36516, 36519, 36592, 36515, 36517, 36518},
        {83, 36501, 36520, 36522, 36525, 36593, 36521, 36523, 36524},
        {84, 36502, 36526, 36528, 36531, 36594, 36527, 36529, 36530},
        {85, 36503, 36532, 36534, 36537, 36595, 36533, 36535, 36536},
        {86, 36504, 36538, 36540, 36543, 36596, 36539, 36541, 36542},
        {87, 36505, 36544, 36546, 36549, 36597, 36545, 36547, 36548},
        {88, 36506, 36550, 36552, 36555, 36598, 36551, 36553, 36554},
        {89, 36507, 36556, 36558, 36561, 36599, 36557, 36559, 36560}
    };

    @Nested
    class AnNpcOfATerritory {
        private static Stream<Arguments> protectedOnes() {
            return Arrays.stream(NPCS)
                    .flatMap(row -> Stream.of(
                            arguments(row[1], row[0], PROTECT_CATAPULT),
                            arguments(row[2], row[0], PROTECT_MILITARY),
                            arguments(row[3], row[0], PROTECT_RELIGIOUS),
                            arguments(row[4], row[0], PROTECT_ECONOMIC),
                            arguments(row[5], row[0], PROTECT_SAFE)));
        }

        @ParameterizedTest(name = "{0} of {1}: {2}")
        @MethodSource("protectedOnes")
        void firstBlow_shouldCallTheFightersOfItsTerritoryOnly(int npcId, int territory, String quest) {
            final Player defender = fighter(territory);
            final Player other = fighter(territory == 81 ? 82 : 81);
            fightersAre(defender, other);

            play.attack(other, play.npc(npcId), false);

            assertThat(questsOf(defender)).containsExactly(quest);
            assertThat(play.stepOf(defender, quest)).isEqualTo(1);
            assertThat(questsOf(other)).isEmpty();
        }

        @Test
        void firstBlow_shouldCallInTurns() {
            fightersAre(player);

            try (BusyMassWork others = new BusyMassWork()) {
                play.attack(fighter(ENEMY), play.npc(36499), true);
                assertThat(questsOf(player)).isEmpty();

                others.end();
            }

            assertThat(questsOf(player)).containsExactly(PROTECT_CATAPULT);
            verify(player, never()).tell(any(SoundPlayed.class));
        }

        @Test
        void firstBlow_shouldNotCall_whoHasChangedTheSideBeforeTheirTurn() {
            fightersAre(player);

            try (BusyMassWork others = new BusyMassWork()) {
                play.attack(fighter(ENEMY), play.npc(36499), false);
                fightsFor(player, ENEMY);
                others.end();
            }

            assertThat(questsOf(player)).isEmpty();
        }

        @Test
        void blow_shouldCallNobodyAgain_alsoAfterTheNpcWasHealed_untilAnotherOneStandsThere() {
            final Player enemy = fighter(ENEMY);
            final Attackable catapult = play.npc(36499);
            when(catapult.getMaxHp()).thenReturn(100);
            when(catapult.getCurrentHp()).thenReturn(99.0);
            fightersAre();
            play.attack(enemy, catapult, false);
            fightersAre(player);

            when(catapult.getCurrentHp()).thenReturn(100.0);
            play.attack(enemy, catapult, false);
            assertThat(questsOf(player)).isEmpty();

            play.attack(enemy, play.npc(36499), false);
            assertThat(questsOf(player)).containsExactly(PROTECT_CATAPULT);
        }

        /** What an NPC suffers is told a moment later. */
        @Test
        void blow_shouldCallNobody_whenItIsToldAfterTheEnd() {
            fightersAre(player);
            when(manager.isTWInProgress()).thenReturn(false);
            play.happens(new TerritoryWarEnded());

            play.attack(fighter(ENEMY), play.npc(36499), false);

            assertThat(questsOf(player)).isEmpty();
        }

        @Test
        void blow_shouldCallNobody_whenTheNpcIsGone() {
            fightersAre(player);
            final Attackable catapult = play.npc(36499);
            when(catapult.isDecayed()).thenReturn(true);

            play.attack(fighter(ENEMY), catapult, false);

            assertThat(questsOf(player)).isEmpty();
        }

        private static Stream<Arguments> catapults() {
            return Stream.of(
                    arguments(81, NpcStringId.THE_CATAPULT_OF_GLUDIO_HAS_BEEN_DESTROYED),
                    arguments(82, NpcStringId.THE_CATAPULT_OF_DION_HAS_BEEN_DESTROYED),
                    arguments(83, NpcStringId.THE_CATAPULT_OF_GIRAN_HAS_BEEN_DESTROYED),
                    arguments(84, NpcStringId.THE_CATAPULT_OF_OREN_HAS_BEEN_DESTROYED),
                    arguments(85, NpcStringId.THE_CATAPULT_OF_ADEN_HAS_BEEN_DESTROYED),
                    arguments(86, NpcStringId.THE_CATAPULT_OF_INNADRIL_HAS_BEEN_DESTROYED),
                    arguments(87, NpcStringId.THE_CATAPULT_OF_GODDARD_HAS_BEEN_DESTROYED),
                    arguments(88, NpcStringId.THE_CATAPULT_OF_RUNE_HAS_BEEN_DESTROYED),
                    arguments(89, NpcStringId.THE_CATAPULT_OF_SCHUTTGART_HAS_BEEN_DESTROYED));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("catapults")
        void kill_ofACatapult_shouldOpenTheCastle_andRewardAllFighters(int territory, NpcStringId text) {
            final Player killer = fighter(territory == 81 ? 82 : 81);

            final Attackable catapult = play.npc(NPCS[territory - 81][1]);

            play.kill(killer, catapult);

            final InOrder order = inOrder(manager);
            order.verify(manager).territoryCatapultDestroyed(territory - 80);
            order.verify(manager).givePoint(killer, WarPoint.CATAPULT_KILL);
            order.verify(manager).announceToParticipants(line(text), 135_000, 13_500);
            order.verify(manager).countFallen(killer, catapult, territory);
            verify(manager, times(1)).givePoint(any(), any());
        }

        /** It fell in the war all the same. */
        @Test
        void kill_ofACatapult_shouldCount_andLeaveTheCastleShut_whenItIsToldAfterTheEnd() {
            final Player killer = fighter(ENEMY);
            play.startQuest(killer, ELITE_MERCENARY, 1);
            when(manager.isTWInProgress()).thenReturn(false);
            final Attackable catapult = play.npc(36499);

            play.kill(killer, catapult);

            verify(manager, never()).territoryCatapultDestroyed(anyInt());
            verify(manager).givePoint(killer, WarPoint.CATAPULT_KILL);
            verify(manager)
                    .announceToParticipants(
                            line(NpcStringId.THE_CATAPULT_OF_GLUDIO_HAS_BEEN_DESTROYED), 135_000, 13_500);
            verify(manager).countFallen(killer, catapult, OWN);
            assertThat(play.stepOf(killer, ELITE_MERCENARY)).isEqualTo(3);
        }

        private static Stream<Arguments> leadersAndSafes() {
            return Arrays.stream(NPCS)
                    .flatMap(row -> IntStream.rangeClosed(2, 5).mapToObj(column -> arguments(row[column], row[0])));
        }

        @ParameterizedTest(name = "{0} of {1}")
        @MethodSource("leadersAndSafes")
        void kill_ofALeaderOrASafe_shouldGiveAPointToThePartyNearby(int npcId, int territory) {
            final int enemy = territory == 81 ? 82 : 81;
            final Player killer = fighter(enemy);
            final Player near = fighter(enemy);
            final Player far = fighter(enemy);
            when(far.getX()).thenReturn(2_001);
            inAPartyWith(killer, near, far);
            final Attackable fallen = play.npc(npcId);

            play.kill(killer, fallen);

            verify(manager).givePoint(killer, WarPoint.NPC_KILL);
            verify(manager).givePoint(near, WarPoint.NPC_KILL);
            verify(manager, times(2)).givePoint(any(), any());
            verify(manager).countFallen(killer, fallen, territory);
            verify(manager, never()).territoryCatapultDestroyed(anyInt());
        }

        private static Stream<Arguments> guards() {
            return Arrays.stream(NPCS)
                    .flatMap(row -> IntStream.rangeClosed(6, 8).mapToObj(column -> arguments(row[column], row[0])));
        }

        @ParameterizedTest(name = "{0} of {1}")
        @MethodSource("guards")
        void kill_ofAGuard_shouldOnlyBeCounted(int npcId, int territory) {
            final Attackable guard = play.npc(npcId);

            play.kill(player, guard);

            verify(manager).countFallen(player, guard, territory);
            verify(manager, never()).givePoint(any(), any());
        }

        @Test
        void kill_shouldGiveNoPoint_toTheOwnSide() {
            play.kill(player, 36499);
            play.kill(player, 36508);

            verify(manager, never()).givePoint(any(), any());
        }
    }

    @Nested
    class AnOutpost {
        private static final int WARD_TRANSPORT = 847;
        private static final int OUTPOST_DEMOLITION = 845;

        private final Npc outpost = play.npc(36590);

        private static Skill skill(int id) {
            final Skill skill = mock(Skill.class);
            when(skill.getId()).thenReturn(id);
            return skill;
        }

        @Test
        void wardTransport_shouldBringTheWardHome() {
            play.cast(player, outpost, skill(WARD_TRANSPORT));

            verify(manager).bringWardHome(player, outpost);
        }

        @Test
        void wardTransport_shouldDoNothing_whenItIsMeantForAnother() {
            play.castBeside(player, outpost, play.npc(36590), skill(WARD_TRANSPORT));

            verify(manager, never()).bringWardHome(any(), any());
        }

        @Test
        void anotherSkill_shouldDoNothing() {
            play.cast(player, outpost, skill(OUTPOST_DEMOLITION));

            verify(manager, never()).bringWardHome(any(), any());
        }
    }
}
