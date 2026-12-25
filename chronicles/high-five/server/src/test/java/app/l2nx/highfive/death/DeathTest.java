/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.death;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.combat.DeathPenalty;
import app.l2nx.highfive.combat.FakeDeaths;
import app.l2nx.highfive.combat.LostExp;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.custom.FakePlayersConfig;
import app.l2nx.highfive.config.custom.PvpAnnounceConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Cubic;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.loot.DeathDrops;
import app.l2nx.highfive.managers.AntiFeedManager;
import app.l2nx.highfive.mechanics.sevensigns.DimensionalRift;
import app.l2nx.highfive.mechanics.skill.SkillChannelized;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.movement.Breath;
import app.l2nx.highfive.movement.Perils;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.pet.Agathions;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.skill.Cubics;
import app.l2nx.highfive.taskmanagers.DecayTaskManager;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("PlayerConfig")
@ResourceLock("FakePlayersConfig")
@ResourceLock("PvpAnnounceConfig")
@ResourceLock("GameSettings.DEATH")
class DeathTest {
    private final boolean losesExp = PlayerConfig.PLAYER_DELEVEL;
    private final ChangedSetting<DeathSettings> leavesTheGame =
            ChangedSetting.of(GameSettings.DEATH, "disconnects-after-an-hour=false");
    private final boolean fakeKarma = FakePlayersConfig.FAKE_PLAYER_KILL_KARMA;
    private final boolean announced = PvpAnnounceConfig.ANNOUNCE_PK_PVP;
    private final boolean announcedAsAMessage = PvpAnnounceConfig.ANNOUNCE_PK_PVP_NORMAL_MESSAGE;
    private final String murderText = PvpAnnounceConfig.ANNOUNCE_PK_MSG;
    private final String fightText = PvpAnnounceConfig.ANNOUNCE_PVP_MSG;

    private final Player dead = WorldTestObjects.player(1);
    private final Player killer = WorldTestObjects.player(2);
    private final Monster monster = mock(Monster.class);
    private final AntiFeedManager feeding = mock(AntiFeedManager.class);
    private final DecayTaskManager decay = mock(DecayTaskManager.class);
    /** The karma each step has found. */
    private final List<Integer> karmaOfTheDrop = new ArrayList<>();

    private final List<Integer> karmaOfThePenalty = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private MockedStatic<World> world;
    private MockedStatic<KillRewards> rewards;
    private MockedStatic<FakeDeaths> fakeDeaths;

    @BeforeEach
    void setUp() {
        PlayerConfig.PLAYER_DELEVEL = false;
        FakePlayersConfig.FAKE_PLAYER_KILL_KARMA = true;
        PvpAnnounceConfig.ANNOUNCE_PK_PVP = false;
        PvpAnnounceConfig.ANNOUNCE_PK_PVP_NORMAL_MESSAGE = false;
        PvpAnnounceConfig.ANNOUNCE_PK_MSG = "$killer has murdered $target";
        PvpAnnounceConfig.ANNOUNCE_PVP_MSG = "$killer has defeated $target";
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
        PlayerConfig.PLAYER_DELEVEL = losesExp;
        leavesTheGame.close();
        FakePlayersConfig.FAKE_PLAYER_KILL_KARMA = fakeKarma;
        PvpAnnounceConfig.ANNOUNCE_PK_PVP = announced;
        PvpAnnounceConfig.ANNOUNCE_PK_PVP_NORMAL_MESSAGE = announcedAsAMessage;
        PvpAnnounceConfig.ANNOUNCE_PK_MSG = murderText;
        PvpAnnounceConfig.ANNOUNCE_PVP_MSG = fightText;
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

        /** Else a murderer would pay as if it had less of it. */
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
        @CsvSource({"0, Killer has murdered Dead", "1, Killer has defeated Dead"})
        void of_shouldTellEverybodyWhoHasKilledWhom(int flag, String text) {
            PvpAnnounceConfig.ANNOUNCE_PK_PVP = true;
            WorldLoopExtension.runInPass(() -> PvpFlag.set(dead, flag));

            die(killer);

            world.verify(() -> World.broadcastToAllOnlinePlayers(text, false));
        }

        @Test
        void of_shouldTellEverybodyOfAFakePlayer() {
            PvpAnnounceConfig.ANNOUNCE_PK_PVP = true;

            die(fakePlayer());

            world.verify(() -> World.broadcastToAllOnlinePlayers("Fake has murdered Dead", false));
        }

        @ParameterizedTest(name = "killed by a game master: {0}")
        @ValueSource(booleans = {true, false})
        void of_shouldTellNobody_whenAGameMasterOrAMonsterHasKilled(boolean gameMaster) {
            PvpAnnounceConfig.ANNOUNCE_PK_PVP = true;
            when(killer.isGM()).thenReturn(true);

            die(gameMaster ? killer : monster);

            world.verify(() -> World.broadcastToAllOnlinePlayers(anyString(), anyBoolean()), never());
        }
    }

    @Nested
    class WhatEndsWithIt {
        /** Else a resurrection would give back what an earlier death has cost. */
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
            leavesTheGame.to("disconnects-after-an-hour=" + set);

            die(null);

            verify(decay, times(set ? 1 : 0)).add(dead);
        }

        /** Two who kill each other in turn for the reward are told by the time between the deaths. */
        @Test
        void of_shouldNoteTheTimeOfTheDeath() {
            die(null);

            verify(feeding).setLastDeathTime(dead.getObjectId());
        }
    }

    private static Npc fakePlayer() {
        final Npc fake = mock(Npc.class);
        when(fake.isFakePlayer()).thenReturn(true);
        when(fake.getName()).thenReturn("Fake");
        return fake;
    }
}
