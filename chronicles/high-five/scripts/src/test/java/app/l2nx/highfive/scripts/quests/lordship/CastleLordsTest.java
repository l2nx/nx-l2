/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.lordship;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;
import lombok.Builder;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** The begin and the end of the nine quests: only for the lord of that castle, at that moment. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class CastleLordsTest {
    /**
     * @param items what leaves the player with the end of the quest
     * @param lastPage of the last talk
     * @param crown the link on it, {@code null} where the talk itself is the end
     */
    @Builder(toBuilder = true)
    private record Path(
            Supplier<LordPlay> castle,
            int castleId,
            List<Integer> items,
            int chamberlain,
            String yes,
            int lastStep,
            String lastPage,
            String crown,
            NpcStringId line) {
        @Override
        public String toString() {
            return "castle " + castleId;
        }

        private LordPlay play() {
            return castle.get();
        }
    }

    static Stream<Path> paths() {
        return Stream.of(
                Path.builder()
                        .castle(LordPlay::gludio)
                        .castleId(1)
                        .items(List.of(13848))
                        .chamberlain(35100)
                        .yes("35100-03.html")
                        .lastStep(9)
                        .lastPage("35100-11.html")
                        .crown("35100-12.html")
                        .line(NpcStringId.S1_HAS_BECOME_LORD_OF_THE_TOWN_OF_GLUDIO_LONG_MAY_HE_REIGN)
                        .build(),
                Path.builder()
                        .castle(LordPlay::dion)
                        .castleId(2)
                        .items(List.of(13849, 13850))
                        .chamberlain(35142)
                        .yes("35142-03.html")
                        .lastStep(9)
                        .lastPage("35142-09.html")
                        .crown("35142-10.html")
                        .line(NpcStringId.S1_HAS_BECOME_LORD_OF_THE_TOWN_OF_DION_LONG_MAY_HE_REIGN)
                        .build(),
                Path.builder()
                        .castle(LordPlay::giran)
                        .castleId(3)
                        .items(List.of(13013, 13014))
                        .chamberlain(35184)
                        .yes("35184-03.html")
                        .lastStep(9)
                        .lastPage("35184-06.html")
                        .crown("35184-07.html")
                        .line(
                                NpcStringId
                                        .S1_HAS_BECOME_THE_LORD_OF_THE_TOWN_OF_GIRAN_MAY_THERE_BE_GLORY_IN_THE_TERRITORY_OF_GIRAN)
                        .build(),
                Path.builder()
                        .castle(LordPlay::innadril)
                        .castleId(6)
                        .items(List.of())
                        .chamberlain(35316)
                        .yes("35316-03.html")
                        .lastStep(6)
                        .lastPage("35316-11.html")
                        .crown("35316-12.html")
                        .line(
                                NpcStringId
                                        .S1_HAS_BECOME_THE_LORD_OF_THE_TOWN_OF_INNADRIL_MAY_THERE_BE_GLORY_IN_THE_TERRITORY_OF_INNADRIL)
                        .build(),
                Path.builder()
                        .castle(LordPlay::oren)
                        .castleId(4)
                        .items(List.of(13851))
                        .chamberlain(35226)
                        .yes("35226-03.html")
                        .lastStep(8)
                        .lastPage("35226-05.html")
                        .crown("35226-06.html")
                        .line(
                                NpcStringId
                                        .S1_HAS_BECOME_THE_LORD_OF_THE_TOWN_OF_OREN_MAY_THERE_BE_GLORY_IN_THE_TERRITORY_OF_OREN)
                        .build(),
                Path.builder()
                        .castle(LordPlay::aden)
                        .castleId(5)
                        .items(List.of())
                        .chamberlain(35274)
                        .yes("35274-02.html")
                        .lastStep(7)
                        .lastPage("35274-04.html")
                        .crown("35274-05.html")
                        .line(
                                NpcStringId
                                        .S1_HAS_BECOME_THE_LORD_OF_THE_TOWN_OF_ADEN_MAY_THERE_BE_GLORY_IN_THE_TERRITORY_OF_ADEN)
                        .build(),
                Path.builder()
                        .castle(LordPlay::schuttgart)
                        .castleId(9)
                        .items(List.of(17162))
                        .chamberlain(35555)
                        .yes("35555-03.html")
                        .lastStep(7)
                        .lastPage("35555-07.html")
                        .crown("35555-08.html")
                        .line(
                                NpcStringId
                                        .S1_HAS_BECOME_THE_LORD_OF_THE_TOWN_OF_SCHUTTGART_MAY_THERE_BE_GLORY_IN_THE_TERRITORY_OF_SCHUTTGART)
                        .build(),
                Path.builder()
                        .castle(LordPlay::goddard)
                        .castleId(7)
                        .items(List.of())
                        .chamberlain(35363)
                        .yes("35363-03.html")
                        .lastStep(9)
                        .lastPage("35363-07.html")
                        .crown("35363-08.html")
                        .line(
                                NpcStringId
                                        .S1_HAS_BECOME_THE_LORD_OF_THE_TOWN_OF_GODDARD_MAY_THERE_BE_GLORY_IN_THE_TERRITORY_OF_GODDARD)
                        .build(),
                Path.builder()
                        .castle(LordPlay::rune)
                        .castleId(8)
                        .items(List.of())
                        .chamberlain(35509)
                        .yes("35509-03.html")
                        .lastStep(8)
                        .lastPage("35509-12.html")
                        .line(
                                NpcStringId
                                        .S1_HAS_BECOME_THE_LORD_OF_THE_TOWN_OF_RUNE_MAY_THERE_BE_GLORY_IN_THE_TERRITORY_OF_RUNE)
                        .build());
    }

    @ParameterizedTest
    @MethodSource("paths")
    void offer_shouldBeForTheLordAlone(Path path) {
        try (LordPlay castle = path.play()) {
            castle.play.talk(castle.first, path.chamberlain());
            castle.play.talk(castle.stranger, path.chamberlain());
            castle.play.click(castle.first, path.chamberlain(), path.yes());
            castle.play.talk(castle.lord, path.chamberlain());
            castle.play.click(castle.lord, path.chamberlain(), path.yes());

            final String refusal = path.chamberlain() + "-00a.html";
            assertThat(castle.play.pagesOf(castle.first)).containsExactly(refusal, refusal);
            assertThat(castle.play.pagesOf(castle.stranger)).containsExactly(refusal);
            assertThat(castle.play.pagesOf(castle.lord)).containsExactly(path.chamberlain() + "-01.html", path.yes());
            assertThat(castle.step()).isEqualTo(1);
        }
    }

    @ParameterizedTest
    @MethodSource("paths")
    void offer_shouldBeRefused_whileAFortressIsBoundToTheCastle(Path path) {
        try (LordPlay castle = path.play()) {
            castle.play.talk(castle.lord, path.chamberlain());
            castle.bindAFortress();
            castle.play.click(castle.lord, path.chamberlain(), path.yes());
            castle.play.talk(castle.lord, path.chamberlain());

            assertThat(castle.play.pagesOf(castle.lord))
                    .containsExactly(
                            path.chamberlain() + "-01.html",
                            path.chamberlain() + "-00.html",
                            path.chamberlain() + "-00.html");
        }
    }

    @ParameterizedTest
    @MethodSource("paths")
    void chamberlain_shouldHaveNothing_whileNobodyOwnsTheCastle(Path path) {
        try (LordPlay castle = path.play()) {
            castle.castleGoesTo(null);
            castle.play.talk(castle.lord, path.chamberlain());
            castle.lordStandsAt(path.lastStep());
            castle.play.talk(castle.lord, path.chamberlain());

            assertThat(castle.play.pagesOf(castle.lord)).containsExactly(LordPlay.NOTHING_HERE, LordPlay.NOTHING_HERE);
            castle.verifyNoShout();
        }
    }

    @ParameterizedTest
    @MethodSource("paths")
    void end_shouldWaitForWhoHasLostTheCastle_untilTheyHaveItBack(Path path) {
        try (LordPlay castle = path.play()) {
            castle.lordStandsAt(path.lastStep());
            castle.castleGoesTo(mock(Clan.class));
            castle.play.talk(castle.lord, path.chamberlain());
            if (path.crown() != null) {
                castle.play.click(castle.lord, path.chamberlain(), path.crown());
                assertThat(castle.play.pagesOf(castle.lord))
                        .containsExactly(path.chamberlain() + "-00a.html", LordPlay.NOTHING_HERE);
            }
            castle.verifyNoShout();
            assertThat(castle.step()).isEqualTo(path.lastStep());

            castle.castleComesBack();
            castle.play.talk(castle.lord, path.chamberlain());
            assertThat(castle.play.pagesOf(castle.lord)).endsWith(path.lastPage());
            if (path.crown() != null) {
                castle.play.click(castle.lord, path.chamberlain(), path.crown());
                castle.play.click(castle.lord, path.chamberlain(), path.crown());
                assertThat(castle.play.pagesOf(castle.lord)).endsWith(path.lastPage(), path.crown());
            }
            castle.verifyCrowned(path.line());

            castle.play.talk(castle.lord, path.chamberlain());
            assertThat(castle.play.pagesOf(castle.lord)).endsWith(path.chamberlain() + "-01.html");
        }
    }

    @ParameterizedTest
    @MethodSource("paths")
    void memberWhoOnceHelped_shouldBeAbleToBeginAsTheLord(Path path) {
        try (LordPlay castle = path.play()) {
            castle.hasTheQuestWithoutAStep(castle.lord);

            castle.play.talk(castle.lord, path.chamberlain());
            castle.play.talk(castle.lord, path.chamberlain());

            assertThat(castle.play.pagesOf(castle.lord))
                    .containsExactly(LordPlay.NOTHING_HERE, path.chamberlain() + "-01.html");
        }
    }

    @ParameterizedTest
    @MethodSource("paths")
    void end_shouldTakeEveryItemOfTheQuest(Path path) {
        try (LordPlay castle = path.play()) {
            assertThat(castle.itemsOfTheQuest()).containsExactlyInAnyOrderElementsOf(path.items());
        }
    }
}
