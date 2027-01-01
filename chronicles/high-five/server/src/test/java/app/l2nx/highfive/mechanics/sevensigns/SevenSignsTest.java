/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.sevensigns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.sevensigns.SevenSignsFestivalScoreRepository;
import app.l2nx.highfive.repository.sevensigns.SevenSignsParticipantRepository;
import app.l2nx.highfive.repository.sevensigns.SevenSignsStatusRepository;
import app.l2nx.highfive.repository.sevensigns.model.Cabal;
import app.l2nx.highfive.repository.sevensigns.model.Seal;
import app.l2nx.highfive.repository.sevensigns.model.SevenSignsParticipant;
import app.l2nx.highfive.repository.sevensigns.model.SevenSignsPeriod;
import app.l2nx.highfive.repository.sevensigns.model.SevenSignsStatus;
import app.l2nx.highfive.sevensigns.SevenSignsDungeon;
import app.l2nx.highfive.sevensigns.SevenSignsSky;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.jdbc.core.convert.DataAccessStrategy;
import org.springframework.data.util.Streamable;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.SEVEN_SIGNS")
@ResourceLock("SevenSigns")
class SevenSignsTest {
    private static final int PARTICIPANT = 0x10000001;
    private static final UUID PARTICIPANT_ID = UUID.randomUUID();
    private static final UUID SEVEN_SIGNS_ID = AggregateIds.named(SevenSignsAggregate.TYPE);

    private final SevenSignsParticipantRepository participants = mock(SevenSignsParticipantRepository.class);
    private final SevenSignsStatusRepository statuses = mock(SevenSignsStatusRepository.class);
    private final IdManager ids = mock(IdManager.class);
    private MockedStatic<IdManager> idBridge;
    private SevenSigns signs;

    @BeforeEach
    void restore() {
        idBridge = mockStatic(IdManager.class);
        idBridge.when(IdManager::getInstance).thenReturn(ids);
        when(ids.handleOf(PARTICIPANT_ID)).thenReturn(PARTICIPANT);
        when(ids.findId(PARTICIPANT)).thenReturn(Optional.of(PARTICIPANT_ID));
        when(participants.findAll())
                .thenReturn(List.of(SevenSignsParticipant.builder()
                        .characterId(PARTICIPANT_ID)
                        .cabal(Cabal.DAWN)
                        .seal(Seal.GNOSIS)
                        .build()));
        when(statuses.findById(0))
                .thenReturn(Optional.of(SevenSignsStatus.builder()
                        .id(0)
                        .currentCycle(1)
                        .festivalCycle(1)
                        .activePeriod(SevenSignsPeriod.COMPETITION)
                        .build()));
        // The linked save of a test writes through it and leaves nothing linked for the next one.
        final JdbcAggregateOperations template = mock(JdbcAggregateOperations.class);
        when(template.insertAll(any()))
                .thenAnswer(
                        call -> Streamable.of(call.<Iterable<?>>getArgument(0)).toList());
        final DataAccessStrategy updates = mock(DataAccessStrategy.class);
        when(template.getDataAccessStrategy()).thenReturn(updates);
        when(updates.update(any(), any())).thenReturn(true);
        signs = new SevenSigns(participants, statuses, template);
        final SevenSignsFestival festival = new SevenSignsFestival(
                mock(SevenSignsFestivalScoreRepository.class), mock(JdbcAggregateOperations.class));
        WorldLoopExtension.runInPass(() -> festival.restoreFestivalData(signs.restoreSevenSignsData()));
    }

    @AfterEach
    void restoreConfig() {
        idBridge.close();
    }

    @Nested
    class Sky {
        @ParameterizedTest(name = "{0}, dawn {1} : dusk {2}")
        @CsvSource({
            "SEAL_VALIDATION, 5, 3, DAWN",
            "SEAL_VALIDATION, 3, 5, DUSK",
            "SEAL_VALIDATION, 4, 4, NORMAL",
            "COMPETITION, 5, 3, NORMAL"
        })
        void sky_shouldShowTheWinnerWhileTheSealsAreValidated(
                SevenSignsPeriod period, int dawn, int dusk, SevenSignsSky expected) {
            when(statuses.findById(0))
                    .thenReturn(Optional.of(SevenSignsStatus.builder()
                            .id(0)
                            .activePeriod(period)
                            .dawnFestivalScore(dawn)
                            .duskFestivalScore(dusk)
                            .build()));

            final SevenSignsSky actual = WorldLoopExtension.callInPass(() -> {
                signs.restoreSevenSignsData();
                return signs.sky();
            });

            assertThat(actual).isEqualTo(expected);
        }
    }

    /** One participant is of Dawn, none of Dusk: a vote is all of a side. */
    @Nested
    class CalcNewSealOwners {
        @ParameterizedTest(name = "owner {0}, winner {1}, dusk {2}, dawn {3}: {4}")
        @CsvSource({
            "DUSK, DAWN, 1, 0, DUSK",
            "DUSK, DAWN, 1, 1, DAWN",
            "DAWN, DUSK, 0, 1, DAWN",
            "DAWN, DUSK, 1, 1, DUSK",
            "DAWN, DUSK, 0, 0,"
        })
        void calcNewSealOwners_shouldAwardTheSeal_byTheVotesOfEachSide(
                Cabal owner, Cabal winner, int dusk, int dawn, Cabal expected) {
            when(statuses.findById(0))
                    .thenReturn(Optional.of(SevenSignsStatus.builder()
                            .id(0)
                            .activePeriod(SevenSignsPeriod.COMP_RESULTS)
                            .dawnFestivalScore(winner == Cabal.DAWN ? 1 : 0)
                            .duskFestivalScore(winner == Cabal.DUSK ? 1 : 0)
                            .avariceOwner(owner)
                            .avariceDuskScore(dusk)
                            .avariceDawnScore(dawn)
                            .build()));

            try (MockedStatic<CastleManager> castles = mockStatic(CastleManager.class)) {
                castles.when(CastleManager::getInstance).thenReturn(mock(CastleManager.class));
                final int actual = WorldLoopExtension.callInPass(() -> {
                    signs.restoreSevenSignsData();
                    signs.calcNewSealOwners();
                    return signs.getSealOwner(SevenSigns.SEAL_AVARICE);
                });

                assertThat(actual)
                        .isEqualTo(
                                expected == null
                                        ? SevenSigns.CABAL_NULL
                                        : expected == Cabal.DAWN ? SevenSigns.CABAL_DAWN : SevenSigns.CABAL_DUSK);
            }
        }
    }

    @Nested
    class ValueChange {
        @ParameterizedTest(name = "{0}")
        @MethodSource("app.l2nx.highfive.mechanics.sevensigns.SevenSignsTest#valueChanges")
        void valueChange_shouldLinkTheSevenSignsToTheMove_whenMadeInsideOne(Consumer<SevenSigns> change) {
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                WorldPartition.writeBehind().move(() -> {
                    WorldPartition.writeBehind().link(List.of(UUID.randomUUID()), List.of());
                    change.accept(signs);
                });
                return WorldPartition.writeBehind().isLinked(SEVEN_SIGNS_ID);
            });

            assertThat(actual).isTrue();
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("app.l2nx.highfive.mechanics.sevensigns.SevenSignsTest#valueChanges")
        void valueChange_shouldLeaveTheSevenSignsToTheirWindow_whenMadeOutsideAMove(Consumer<SevenSigns> change) {
            final boolean actual = WorldLoopExtension.callInPass(() -> {
                change.accept(signs);
                return WorldPartition.writeBehind().isLinked(SEVEN_SIGNS_ID);
            });

            assertThat(actual).isFalse();
        }
    }

    /** The participant is of Dawn. */
    @Nested
    class PeriodChange {
        private final Player participant = player(PARTICIPANT);
        private final Player stranger = player(0x10000002);

        private Player player(int handle) {
            final Player player = mock(Player.class);
            when(player.getObjectId()).thenReturn(handle);
            when(player.isPlayer()).thenReturn(true);
            when(player.isOnline()).thenReturn(true);
            WorldLoopExtension.runInPass(() -> SevenSignsDungeon.setInside(player, true));
            return player;
        }

        private Set<Integer> knownSkills(Player player) {
            return WorldLoopExtension.callInPass(() -> Skills.all(player)).keySet();
        }

        private MockedStatic<SkillData> skills() {
            final SkillData skills = mock(SkillData.class);
            when(skills.getSkill(anyInt(), anyInt())).thenAnswer(call -> {
                final int id = call.getArgument(0);
                final Skill skill = mock(Skill.class);
                when(skill.getId()).thenReturn(id);
                return skill;
            });
            final MockedStatic<SkillData> data = mockStatic(SkillData.class);
            data.when(SkillData::getInstance).thenReturn(skills);
            return data;
        }

        private void period(SevenSignsPeriod period) {
            when(statuses.findById(0))
                    .thenReturn(Optional.of(SevenSignsStatus.builder()
                            .id(0)
                            .activePeriod(period)
                            .build()));
            WorldLoopExtension.runInPass(signs::restoreSevenSignsData);
        }

        private void inTheWorld(Runnable change) {
            WorldLoopExtension.runInPass(() -> List.of(participant, stranger).forEach(World::addObject));
            try {
                change.run();
            } finally {
                WorldLoopExtension.runInPass(
                        () -> List.of(participant, stranger).forEach(World::removeObject));
            }
        }

        @ParameterizedTest(name = "{0}, won by {1}: the participant goes {2}")
        @CsvSource({"SEAL_VALIDATION, dawn, false", "SEAL_VALIDATION, dusk, true", "COMPETITION, dusk, false"})
        void teleLosingCabal_shouldSendOutTheLosers_andWhoHasNoCabal(
                SevenSignsPeriod period, String winner, boolean participantGoes) {
            period(period);

            inTheWorld(() -> WorldLoopExtension.runInPass(() -> signs.teleLosingCabalFromDungeons(winner)));

            verify(participant, times(participantGoes ? 1 : 0)).teleToLocation(TeleportWhereType.TOWN);
            verify(stranger).teleToLocation(TeleportWhereType.TOWN);
        }

        @Test
        void removeCPMult_shouldTakeTheSkillsFromWhoLeavesBeforeItsTurn() {
            try (MockedStatic<SkillData> data = skills()) {
                inTheWorld(() -> {
                    try (BusyMassWork others = new BusyMassWork()) {
                        WorldLoopExtension.runInPass(() -> {
                            Skills.add(participant, SkillSource.SEVEN_SIGNS, CommonSkill.THE_VICTOR_OF_WAR.getSkill());
                            signs.removeCPMult();
                        });
                        assertThat(knownSkills(participant)).isNotEmpty();

                        WorldLoopExtension.runInPass(() -> MassWork.finish(participant));
                        assertThat(knownSkills(participant)).isEmpty();
                        others.end();
                    }
                });
            }
        }

        @ParameterizedTest(name = "the seal belongs to {0}: skill {1}")
        @CsvSource({"DAWN, THE_VICTOR_OF_WAR", "DUSK, THE_VANQUISHED_OF_WAR"})
        void giveCPMult_shouldGiveTheSkillOfItsCabal_evenToWhoLeavesBeforeItsTurn(Cabal owner, CommonSkill expected) {
            final int strifeOwner = owner == Cabal.DAWN ? SevenSigns.CABAL_DAWN : SevenSigns.CABAL_DUSK;
            try (MockedStatic<SkillData> data = skills()) {
                inTheWorld(() -> {
                    try (BusyMassWork others = new BusyMassWork()) {
                        WorldLoopExtension.runInPass(() -> {
                            signs.giveCPMult(strifeOwner);
                            assertThat(Skills.all(participant)).isEmpty();
                            MassWork.finish(participant);
                        });
                        assertThat(knownSkills(participant)).containsOnly(expected.getId());
                        others.end();
                    }
                });
            }
            assertThat(knownSkills(stranger)).isEmpty();
        }

        @Test
        void giveCPMult_shouldGiveNobodyASkill_whenTheSealHasNoOwner() {
            try (MockedStatic<SkillData> data = skills()) {
                inTheWorld(() -> {
                    WorldLoopExtension.runInPass(() -> {
                        signs.giveCPMult(SevenSigns.CABAL_NULL);
                        MassWork.finish(participant);
                    });
                    assertThat(knownSkills(participant)).isEmpty();
                });
            }
        }

        @Test
        void teleLosingCabal_shouldLeaveOutWhoLeftTheDungeonBeforeItsTurn() {
            period(SevenSignsPeriod.SEAL_VALIDATION);

            inTheWorld(() -> {
                try (BusyMassWork others = new BusyMassWork()) {
                    WorldLoopExtension.runInPass(() -> signs.teleLosingCabalFromDungeons("dusk"));
                    WorldLoopExtension.runInPass(() -> SevenSignsDungeon.setInside(participant, false));
                    others.end();
                }
            });

            verify(participant, never()).teleToLocation(any(TeleportWhereType.class));
            verify(stranger).teleToLocation(TeleportWhereType.TOWN);
        }
    }

    static Stream<Named<Consumer<SevenSigns>>> valueChanges() {
        return Stream.of(
                Named.of("stone contribution", signs -> signs.addPlayerStoneContrib(PARTICIPANT, 1, 0, 0)),
                Named.of("reward taken", signs -> signs.getAncientAdenaReward(PARTICIPANT, true)),
                Named.of(
                        "cabal chosen for a fee",
                        signs -> signs.setPlayerInfo(PARTICIPANT, SevenSigns.CABAL_DUSK, SevenSigns.SEAL_AVARICE)));
    }
}
