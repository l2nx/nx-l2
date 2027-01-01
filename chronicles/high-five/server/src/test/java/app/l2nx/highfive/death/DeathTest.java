/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.death;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.clan.ClanSettings;
import app.l2nx.highfive.combat.DeathPenalty;
import app.l2nx.highfive.combat.FakeDeaths;
import app.l2nx.highfive.combat.LostExp;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.custom.FakePlayersConfig;
import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.data.xml.ExperienceData;
import app.l2nx.highfive.data.xml.ExperienceLossData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Cubic;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.loot.DeathDrops;
import app.l2nx.highfive.managers.AntiFeedManager;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.sevensigns.DimensionalRift;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.TerritoryWard;
import app.l2nx.highfive.mechanics.skill.SkillChannelized;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.movement.Breath;
import app.l2nx.highfive.movement.Perils;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.pet.Agathions;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.pvp.PvpSettings;
import app.l2nx.highfive.siege.CombatFlags;
import app.l2nx.highfive.siege.FortSiegeManager;
import app.l2nx.highfive.skill.Cubics;
import app.l2nx.highfive.taskmanagers.DecayTaskManager;
import app.l2nx.highfive.vitality.Nevit;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("FakePlayersConfig")
@ResourceLock("GameSettings.PVP")
@ResourceLock("GameSettings.DEATH")
@ResourceLock("GameSettings.CLAN")
class DeathTest {
    private final ChangedSetting<DeathSettings> settings = ChangedSetting.of(GameSettings.DEATH, "costs-xp=false");
    private final ChangedSetting<PvpSettings> fights = ChangedSetting.of(GameSettings.PVP);
    private final boolean fakeKarma = FakePlayersConfig.FAKE_PLAYER_KILL_KARMA;

    private final Player dead = WorldTestObjects.player(1);
    private final Player killer = WorldTestObjects.player(2);
    private final Monster monster = mock(Monster.class);
    private final AntiFeedManager feeding = mock(AntiFeedManager.class);
    private final DecayTaskManager decay = mock(DecayTaskManager.class);
    private final List<Integer> karmaOfTheDrop = new ArrayList<>();
    private final List<Integer> karmaOfThePenalty = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private MockedStatic<World> world;
    private MockedStatic<KillRewards> rewards;
    private MockedStatic<FakeDeaths> fakeDeaths;

    @BeforeEach
    void setUp() {
        FakePlayersConfig.FAKE_PLAYER_KILL_KARMA = true;
        when(dead.getName()).thenReturn("Dead");
        when(killer.getName()).thenReturn("Killer");
        world = open(World.class);
        rewards = open(KillRewards.class);
        fakeDeaths = open(FakeDeaths.class);
        open(DeathDrops.class).when(() -> DeathDrops.takeFrom(any(), any())).thenAnswer(_ -> {
            karmaOfTheDrop.add(Karma.of(dead));
            return null;
        });
        open(DeathPenalty.class).when(() -> DeathPenalty.risk(any(), any())).thenAnswer(_ -> {
            karmaOfThePenalty.add(Karma.of(dead));
            return null;
        });
        open(AntiFeedManager.class).when(AntiFeedManager::getInstance).thenReturn(feeding);
        open(DecayTaskManager.class).when(DecayTaskManager::getInstance).thenReturn(decay);
    }

    @AfterEach
    void restore() {
        statics.forEach(MockedStatic::close);
        settings.close();
        fights.close();
        FakePlayersConfig.FAKE_PLAYER_KILL_KARMA = fakeKarma;
    }

    private <T> MockedStatic<T> open(Class<T> type) {
        final MockedStatic<T> opened = mockStatic(type);
        statics.add(opened);
        return opened;
    }

    private static int karmaOf(Creature creature) {
        return WorldLoopExtension.callInPass(() -> Karma.of(creature));
    }

    private void die(Creature killer) {
        WorldLoopExtension.runInPass(() -> Death.of(dead, killer));
    }

    @Nested
    class KarmaOfTheDead {
        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource({"100, 0", "199, 0", "200, 150", "1001, 751"})
        void of_shouldTakeAQuarter_orAllOfALittle(int before, int after) {
            WorldLoopExtension.runInPass(() -> Karma.set(dead, before));

            die(null);

            assertThat(karmaOf(dead)).isEqualTo(after);
        }

        @Test
        void of_shouldLeaveWhoHasNoneAlone() {
            die(null);

            assertThat(karmaOf(dead)).isZero();
        }

        @Test
        void of_shouldReckonTheDropAndThePenaltyFromTheKarmaBefore() {
            WorldLoopExtension.runInPass(() -> Karma.set(dead, 1_000));

            die(monster);

            assertThat(karmaOfTheDrop).containsExactly(1_000);
            assertThat(karmaOfThePenalty).containsExactly(1_000);
        }

        @ParameterizedTest(name = "the dead flagged {0}, with karma {1}: {2}")
        @CsvSource({"0, 0, 200", "1, 0, 50", "0, 100, 50"})
        void of_shouldGiveKarmaToAFakePlayer_onlyForAMurder(int flag, int karma, int after) {
            final Npc fake = fakePlayer();
            WorldLoopExtension.runInPass(() -> Karma.set(fake, 50));
            WorldLoopExtension.runInPass(() -> PvpFlag.set(dead, flag));
            WorldLoopExtension.runInPass(() -> Karma.set(dead, karma));

            die(fake);

            assertThat(karmaOf(fake)).isEqualTo(after);
        }
    }

    @Nested
    class TheKiller {
        @ParameterizedTest(name = "the dead flagged {0}: a murder {1}")
        @CsvSource({"0, true", "1, false"})
        void of_shouldRewardTheOwner_whenItsServitorHasKilled(int flag, boolean murder) {
            WorldLoopExtension.runInPass(() -> PvpFlag.set(dead, flag));
            final Servitor servitor = mock(Servitor.class);
            when(servitor.controller()).thenReturn(killer);

            die(servitor);

            rewards.verify(() -> KillRewards.give(killer, dead, murder));
        }

        @Test
        void of_shouldRewardNobody_whenAMonsterHasKilled() {
            die(monster);

            rewards.verifyNoInteractions();
        }

        @ParameterizedTest(name = "the dead flagged {0}: {1}")
        @CsvSource({"0, Killer has slaughtered Dead", "1, Killer has defeated Dead"})
        void of_shouldTellEverybodyWhoHasKilledWhom(int flag, String text) {
            fights.to("announcements.enabled=true", "announcements.as-system-message=false");
            WorldLoopExtension.runInPass(() -> PvpFlag.set(dead, flag));

            die(killer);

            world.verify(() -> World.broadcastToAllOnlinePlayers(text, false));
        }

        @ParameterizedTest(name = "the dead flagged {0}: {1}")
        @CsvSource({"0, Killer has slaughtered Dead", "1, Killer has defeated Dead"})
        void of_shouldNameTheOwner_whenItsServitorHasKilled(int flag, String text) {
            fights.to("announcements.enabled=true", "announcements.as-system-message=false");
            WorldLoopExtension.runInPass(() -> PvpFlag.set(dead, flag));
            final Servitor servitor = mock(Servitor.class);
            when(servitor.controller()).thenReturn(killer);
            when(servitor.getName()).thenReturn("Servitor");

            die(servitor);

            world.verify(() -> World.broadcastToAllOnlinePlayers(text, false));
        }

        @Test
        void of_shouldTellEverybodyOfAFakePlayer() {
            fights.to("announcements.enabled=true", "announcements.as-system-message=false");

            die(fakePlayer());

            world.verify(() -> World.broadcastToAllOnlinePlayers("Fake has slaughtered Dead", false));
        }

        @ParameterizedTest(name = "killed by a game master: {0}")
        @ValueSource(booleans = {true, false})
        void of_shouldTellNobody_whenAGameMasterOrAMonsterHasKilled(boolean gameMaster) {
            fights.to("announcements.enabled=true", "announcements.as-system-message=false");
            when(killer.isGM()).thenReturn(true);

            die(gameMaster ? killer : monster);

            world.verify(() -> World.broadcastToAllOnlinePlayers(anyString(), anyBoolean()), never());
        }
    }

    @Nested
    class WhatEndsWithIt {
        @Test
        void of_shouldForgetWhatTheDeathBeforeHasCost_alsoWhenNobodyHasKilled() {
            WorldLoopExtension.runInPass(() -> LostExp.load(dead, 1_000));

            die(null);

            assertThat(WorldLoopExtension.<Long>callInPass(() -> LostExp.before(dead)))
                    .isZero();
        }

        @Test
        void of_shouldRiskNoPenalty_whenNobodyHasKilled() {
            die(null);

            assertThat(karmaOfThePenalty).isEmpty();
            assertThat(karmaOfTheDrop).isEmpty();
        }

        @ParameterizedTest(name = "lying as if dead: {0}")
        @ValueSource(booleans = {true, false})
        void of_shouldEndAFeignedDeath(boolean lying) {
            fakeDeaths.when(() -> FakeDeaths.isLying(dead)).thenReturn(lying);

            die(null);

            fakeDeaths.verify(() -> FakeDeaths.getUp(dead), times(lying ? 1 : 0));
        }

        @Test
        void of_shouldEndWhatServedThePlayer() {
            final SkillChannelized channel = mock(SkillChannelized.class);
            when(dead.isChannelized()).thenReturn(true);
            when(dead.getSkillChannelized()).thenReturn(channel);
            WorldLoopExtension.runInPass(() -> {
                Cubics.summon(dead, mock(Cubic.class));
                Agathions.call(dead, 16_032);
                Perils.holdBreath(dead);
            });

            try (MockedStatic<Mounts> mounts = mockStatic(Mounts.class)) {
                die(null);

                mounts.verify(() -> Mounts.stopEating(dead));
                mounts.verify(() -> Mounts.endRent(dead));
            }

            assertThat(WorldLoopExtension.<List<Cubic>>callInPass(() -> Cubics.of(dead)))
                    .isEmpty();
            assertThat(WorldLoopExtension.<Boolean>callInPass(() -> Breath.isHeld(dead)))
                    .isFalse();
            assertThat(WorldLoopExtension.<Integer>callInPass(() -> Agathions.of(dead)))
                    .isZero();
            verify(channel).abortChannelization();
        }

        @Test
        void of_shouldTellTheDimensionalRiftOfTheParty() {
            final Party party = mock(Party.class);
            final DimensionalRift rift = mock(DimensionalRift.class);
            when(dead.isInParty()).thenReturn(true);
            when(dead.getParty()).thenReturn(party);
            when(party.isInDimensionalRift()).thenReturn(true);
            when(party.getDimensionalRift()).thenReturn(rift);

            die(null);

            verify(rift).memberDead(dead);
        }

        @ParameterizedTest(name = "betrayed: {0}")
        @ValueSource(booleans = {true, false})
        void of_shouldLeaveTheServitorWithoutOrders(boolean betrayed) {
            final Servitor servitor = mock(Servitor.class);
            when(servitor.isBetrayed()).thenReturn(betrayed);
            when(dead.hasSummon()).thenReturn(true);
            when(dead.getSummon()).thenReturn(servitor);

            die(null);

            verify(servitor).cancelAction();
            verify(dead, times(betrayed ? 1 : 0))
                    .tell(MessageKey.YOUR_PET_SERVITOR_IS_UNRESPONSIVE_AND_WILL_NOT_OBEY_ANY_ORDERS);
        }

        @ParameterizedTest(name = "the server sends the dead away: {0}")
        @ValueSource(booleans = {true, false})
        void of_shouldSendTheDeadAway_onlyWhenTheServerSaysSo(boolean set) {
            settings.to("disconnects-after-an-hour=" + set);

            die(null);

            verify(decay, times(set ? 1 : 0)).add(dead);
        }

        @Test
        void of_shouldNoteTheTimeOfTheDeath() {
            die(null);

            verify(feeding).setLastDeathTime(dead.getObjectId());
        }
    }

    @Nested
    class ThePrice {
        private static final int CURSED_WEAPON = 8_190;
        private static final int COMBAT_FLAG = 9_819;
        private static final int FORT = 101;
        private static final int LEVEL = 40;
        private static final int EXP = 150_000;
        private static final int REPUTATION = 100;
        private static final int REPUTATION_OF_A_KILL = 10;

        private final ChangedSetting<ClanSettings> clans =
                ChangedSetting.of(GameSettings.CLAN, "reputation.kill=" + REPUTATION_OF_A_KILL);
        private final Clan loser = new Clan(11, EntityIds.next(), "Loser");
        private final Clan winner = new Clan(12, EntityIds.next(), "Winner");
        private final CursedWeaponsManager cursedWeapons = mock(CursedWeaponsManager.class);
        private long exp = EXP;

        @BeforeEach
        void setUp() {
            settings.to("costs-xp=true");
            open(CursedWeaponsManager.class)
                    .when(CursedWeaponsManager::getInstance)
                    .thenReturn(cursedWeapons);
            when(feeding.check(any(), any())).thenReturn(true);
            fourPercentOfALevel();
            when(dead.getClan()).thenReturn(loser);
            when(killer.getClan()).thenReturn(winner);
            when(dead.isAtWarWith(killer)).thenReturn(true);
            WorldLoopExtension.runInPass(() -> {
                loser.setLevel(5);
                winner.setLevel(5);
                loser.addReputationScore(REPUTATION);
                winner.addReputationScore(REPUTATION);
                loser.setEnemyClan(winner);
                winner.setEnemyClan(loser);
            });
        }

        @AfterEach
        void restore() {
            clans.close();
        }

        private void fourPercentOfALevel() {
            final ExperienceData levels = mock(ExperienceData.class);
            when(levels.getMaxLevel()).thenReturn((byte) 85);
            open(ExperienceData.class).when(ExperienceData::getInstance).thenReturn(levels);
            final ExperienceLossData losses = mock(ExperienceLossData.class);
            when(losses.getPercentLost(LEVEL)).thenReturn(4.0);
            open(ExperienceLossData.class).when(ExperienceLossData::getInstance).thenReturn(losses);
            final PlayerStat stat = mock(PlayerStat.class);
            when(stat.getExpForLevel(LEVEL)).thenReturn(100_000L);
            when(stat.getExpForLevel(LEVEL + 1)).thenReturn(200_000L);
            when(stat.removeExp(anyLong())).thenAnswer(call -> {
                exp -= call.<Long>getArgument(0);
                return true;
            });
            when(dead.getStat()).thenReturn(stat);
            when(dead.getLevel()).thenReturn(LEVEL);
            when(dead.getExp()).thenAnswer(_ -> exp);
            when(dead.calcStat(any(), anyDouble())).thenAnswer(call -> call.getArgument(1));
        }

        private static int reputationOf(Clan clan) {
            return WorldLoopExtension.callInPass(clan::getReputationScore);
        }

        private void assertNoReputationMoved() {
            assertThat(reputationOf(winner)).as("reputation of the winner").isEqualTo(REPUTATION);
            assertThat(reputationOf(loser)).as("reputation of the loser").isEqualTo(REPUTATION);
        }

        private void assertNoItemsExperienceOrReputationLost() {
            assertThat(karmaOfTheDrop).as("deaths that risked the bag").isEmpty();
            assertThat(EXP - exp).as("lost experience").isZero();
            assertNoReputationMoved();
        }

        @Test
        void of_shouldTakeOnlyTheCursedWeapon_fromItsHolder() {
            WorldLoopExtension.runInPass(() -> CursedHolders.take(dead, CURSED_WEAPON));

            die(killer);

            verify(cursedWeapons).drop(CURSED_WEAPON, killer);
            assertNoItemsExperienceOrReputationLost();
        }

        @Test
        void of_shouldTakeNothing_whenTheKillerHoldsACursedWeapon() {
            WorldLoopExtension.runInPass(() -> CursedHolders.take(killer, CURSED_WEAPON));

            die(killer);

            assertNoItemsExperienceOrReputationLost();
        }

        @ParameterizedTest(name = "a ward: {0}, in a fortress: {1}")
        @CsvSource({"true, true", "true, false", "false, true", "false, false"})
        void of_shouldTakeOnlyTheFlag_alsoInATerritoryWar(boolean aWard, boolean inAFortress) {
            final TerritoryWarManager war = mock(TerritoryWarManager.class);
            final FortManager forts = mock(FortManager.class);
            final FortSiegeManager fortSieges = mock(FortSiegeManager.class);
            final Fort fort = mock(Fort.class);
            open(TerritoryWarManager.class)
                    .when(TerritoryWarManager::getInstance)
                    .thenReturn(war);
            open(FortManager.class).when(FortManager::getInstance).thenReturn(forts);
            open(FortSiegeManager.class).when(FortSiegeManager::getInstance).thenReturn(fortSieges);
            when(war.isTWInProgress()).thenReturn(true);
            when(war.getTerritoryWard(dead)).thenReturn(aWard ? mock(TerritoryWard.class) : null);
            when(fort.getResidenceId()).thenReturn(FORT);
            when(forts.getFort(dead)).thenReturn(inAFortress ? fort : null);

            try (HeldItems items = new HeldItems()) {
                items.giveBag(dead, 80, 20, 1_000);
                WorldLoopExtension.runInPass(() -> {
                    items.hold(dead.getInventory(), items.template(COMBAT_FLAG), 1);
                    CombatFlags.take(dead);
                });

                die(killer);

                assertThat(WorldLoopExtension.<Long>callInPass(
                                () -> dead.getInventory().getInventoryItemCount(COMBAT_FLAG, -1)))
                        .as("flags left in the bag")
                        .isEqualTo(aWard || inAFortress ? 1 : 0);
            }

            verify(war, times(aWard ? 1 : 0)).dropCombatFlag(dead, true, false);
            verify(fortSieges, times(!aWard && inAFortress ? 1 : 0)).dropCombatFlag(dead, FORT);
            verifyNoInteractions(cursedWeapons);
            assertNoItemsExperienceOrReputationLost();
        }

        @ParameterizedTest(name = "in an arena: {0}, in the zone of a siege: {1}")
        @CsvSource({"false, false, 4000", "false, true, 4000", "true, true, 4000", "true, false, 0"})
        void of_shouldTakeExperience_exceptInAnArena(boolean inAnArena, boolean inASiege, long lost) {
            when(dead.isInsideZone(ZoneId.PVP)).thenReturn(inAnArena);
            when(dead.isInsideZone(ZoneId.SIEGE)).thenReturn(inASiege);

            die(monster);

            assertThat(EXP - exp).isEqualTo(lost);
        }

        @ParameterizedTest(name = "at war: {0}")
        @CsvSource({"true, 1000", "false, 4000"})
        void of_shouldTakeLessExperience_inAWarWithTheKiller(boolean atWar, long lost) {
            when(dead.isAtWarWith(killer)).thenReturn(atWar);

            die(killer);

            assertThat(EXP - exp).isEqualTo(lost);
        }

        @Test
        void of_shouldTakeNoExperience_fromALuckyPlayer() {
            when(dead.isLucky()).thenReturn(true);

            die(monster);

            assertThat(EXP - exp).isZero();
        }

        @Test
        void of_shouldTakeNoExperience_underTheBlessingOfNevit() {
            open(Nevit.class).when(() -> Nevit.isBlessed(dead)).thenReturn(true);

            die(monster);

            assertThat(EXP - exp).isZero();
        }

        @Test
        void of_shouldTakeNoExperience_onAnEvent() {
            WorldLoopExtension.runInPass(() -> EventPlayers.enter(dead));

            die(monster);

            assertThat(EXP - exp).isZero();
        }

        @Test
        void of_shouldTakeNoExperience_whenTheSettingSaysSo() {
            settings.to("costs-xp=false");

            die(monster);

            assertThat(EXP - exp).isZero();
        }

        @ParameterizedTest(name = "the dead: level {0}, score {1}, the killer: score {2}: both move {3}")
        @CsvSource({
            "4, 100, 100, false",
            "5, 100, 100, true",
            "5, 0, 100, true",
            "5, -1, 100, false",
            "5, 100, 0, true",
            "5, 100, -1, true"
        })
        void of_shouldMoveReputationForBothClansOrNeither_byTheLevelAndTheScoreOfTheDead(
                int level, int ofTheLoser, int ofTheWinner, boolean moves) {
            WorldLoopExtension.runInPass(() -> {
                loser.setLevel(level);
                loser.addReputationScore(ofTheLoser - REPUTATION);
                winner.addReputationScore(ofTheWinner - REPUTATION);
            });

            die(killer);

            final int moved = moves ? REPUTATION_OF_A_KILL : 0;
            assertThat(reputationOf(winner)).as("reputation of the winner").isEqualTo(ofTheWinner + moved);
            assertThat(reputationOf(loser)).as("reputation of the loser").isEqualTo(ofTheLoser - moved);
        }

        @ParameterizedTest(name = "declared by the clan of the dead: {0}")
        @ValueSource(booleans = {true, false})
        void of_shouldMoveNoReputation_whenOnlyOneSideHasDeclaredTheWar(boolean byTheLoser) {
            WorldLoopExtension.runInPass(
                    () -> (byTheLoser ? winner : loser).deleteEnemyClan((byTheLoser ? loser : winner).getId()));

            die(killer);

            assertNoReputationMoved();
        }

        @ParameterizedTest(name = "the dead: {0}")
        @ValueSource(booleans = {true, false})
        void of_shouldMoveNoReputation_forAMemberOfAnAcademy(boolean ofTheDead) {
            when((ofTheDead ? dead : killer).isAcademyMember()).thenReturn(true);

            die(killer);

            assertNoReputationMoved();
        }

        @ParameterizedTest(name = "the dead: {0}")
        @ValueSource(booleans = {true, false})
        void of_shouldMoveNoReputation_whenOneOfThemHasNoClan(boolean theDead) {
            when((theDead ? dead : killer).getClan()).thenReturn(null);

            die(killer);

            assertNoReputationMoved();
        }

        @ParameterizedTest
        @EnumSource(
                value = ZoneId.class,
                names = {"PVP", "SIEGE"})
        void of_shouldMoveNoReputation_inAnArenaOrASiege(ZoneId zone) {
            when(dead.isInsideZone(zone)).thenReturn(true);

            die(killer);

            assertNoReputationMoved();
        }

        @Test
        void of_shouldMoveNoReputation_whenTheKillerIsRefusedForKillingTheSamePlayerTooOften() {
            when(feeding.check(killer, dead)).thenReturn(false);

            die(killer);

            assertNoReputationMoved();
        }
    }

    private static Npc fakePlayer() {
        final Npc fake = mock(Npc.class);
        when(fake.isFakePlayer()).thenReturn(true);
        when(fake.getName()).thenReturn("Fake");
        return fake;
    }
}
