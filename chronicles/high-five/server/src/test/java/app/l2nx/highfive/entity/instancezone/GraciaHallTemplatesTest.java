/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.instancezone;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.data.holders.InstanceReenterTimeHolder;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.instancezone.InstanceTemplate.InstanceNpc;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathFactory;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

class GraciaHallTemplatesTest {
    private static final List<String> ROOMS_TWINS_AND_TEPIOS =
            List.of("room1", "room2", "room3", "room4", "room5", "twins", "tepios");

    private static final String UNDEAD = """
            22516 -180364 211944 -12019 0 60
            22516 -181616 211413 -12015 0 60
            22520 -181404 211042 -12023 0 60
            22522 -181558 212227 -12035 0 60
            22522 -180459 212322 -12018 0 60
            22524 -180428 211180 -12014 0 60
            22524 -180718 212162 -12028 0 60
            22532 -183114 209397 -11923 0 60
            22532 -182917 210495 -11925 0 60
            22516 -183918 210225 -11934 0 60
            22532 -183862 209909 -11932 0 60
            22532 -183246 210631 -11923 0 60
            22522 -182971 210522 -11924 0 60
            22522 -183485 209406 -11921 0 60
            22516 -183032 208822 -11923 0 60
            22516 -182709 207817 -11929 0 60
            22520 -182964 207746 -11924 0 60
            22520 -183385 208847 -11922 0 60
            22526 -183684 208847 -11926 0 60
            22526 -183530 208725 -11926 0 60
            22532 -183968 207603 -11928 0 60
            22532 -183608 208567 -11926 0 60
            22526 -181471 207159 -12020 0 60
            22526 -180213 207042 -12013 0 60
            22532 -180213 206506 -12010 0 60
            22532 -181720 206643 -12016 0 60
            22516 -181743 206643 -12018 0 60
            22516 -181028 205739 -12030 0 60
            22520 -181431 205980 -12040 0 60
            22524 -178964 207168 -12014 0 60
            22524 -177658 207037 -12019 0 60
            22522 -177730 206558 -12016 0 60
            22522 -179132 206650 -12011 0 60
            22526 -179132 206155 -12017 0 60
            22526 -178277 205754 -12031 0 60
            22516 -178716 205802 -12020 0 60
            22532 -176565 207839 -11929 0 60
            22532 -176281 208822 -11923 0 60
            22520 -175791 208804 -11923 0 60
            22520 -176259 207689 -11923 0 60
            22526 -175849 207508 -11929 0 60
            22526 -175453 208250 -11930 0 60
            22524 -175738 207914 -11946 0 60
            22526 -176339 209425 -11923 0 60
            22526 -176586 210424 -11928 0 60
            22516 -176586 210546 -11923 0 60
            22516 -175847 209365 -11922 0 60
            22520 -175496 209498 -11924 0 60
            22520 -175538 210252 -11940 0 60
            22524 -175527 209744 -11928 0 60
            22520 -177940 210876 -12005 0 60
            22520 -178935 210903 -12018 0 60
            22522 -179331 211365 -12013 0 60
            22522 -177637 211579 -12015 0 60
            22526 -177837 212356 -12037 0 60
            22526 -179030 212261 -12018 0 60
            22532 -178367 212328 -12031 0 60
            """;

    static Stream<Arguments> halls() {
        final Location suffering = new Location(-183292, 206063, -12888);
        final Location erosion = new Location(-183245, 206006, -12901);
        return Stream.of(
                arguments("HallOfSufferingAttack", 115, 60, 300_000, suffering, ROOMS_TWINS_AND_TEPIOS),
                arguments("HallOfSufferingDefence", 116, 60, 300_000, suffering, ROOMS_TWINS_AND_TEPIOS),
                arguments("HallOfErosionAttack", 119, 40, 900_000, erosion, List.of("hall")),
                arguments("HallOfErosionDefence", 120, 40, 900_000, erosion, List.of("hall", "tumors")));
    }

    /** No group is called {@code general}: nobody appears before a script asks. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("halls")
    void template_shouldKeepItsTimesAndNameItsGroups(
            String hall, int id, int minutes, long emptyMillis, Location exit, List<String> groups) {
        final InstanceTemplate expected = InstanceTemplate.NONE.toBuilder()
                .id(id)
                .activityMinutes(minutes)
                .summonAllowed(false)
                .emptyMillis(emptyMillis)
                .timerShown(true)
                .exit(exit)
                .reenterTime(new InstanceReenterTimeHolder(null, 6, 30))
                .build();

        final InstanceTemplate actual = shipped(hall, id);

        assertThat(actual).usingRecursiveComparison().ignoringFields("npcs").isEqualTo(expected);
        assertThat(actual.npcs().stream().map(InstanceNpc::group).distinct()).containsExactlyElementsOf(groups);
    }

    /** Npc id, x, y, z, heading, respawn in seconds (0 = never). */
    static Stream<Arguments> placesByGroup() {
        return Stream.of(
                arguments("HallOfSufferingAttack", 115, "room1", """
                        22509 -186296 208200 -9544 0 0
                        22509 -186161 208345 -9544 0 0
                        22509 -186296 208403 -9544 0 0
                        22510 -186107 208113 -9528 0 0
                        22510 -186350 208200 -9544 0 0
                        18704 -186327 208286 -9544 0 0
                        """),
                arguments("HallOfSufferingAttack", 115, "room2", """
                        22511 -184433 210953 -9536 0 0
                        22511 -184406 211301 -9536 0 0
                        22509 -184541 211272 -9544 0 0
                        22510 -184244 211098 -9536 0 0
                        22510 -184352 211243 -9536 0 0
                        22510 -184298 211330 -9528 0 0
                        18704 -184429 211155 -9544 0 0
                        """),
                arguments("HallOfSufferingAttack", 115, "room3", """
                        22512 -182611 213984 -9520 0 0
                        22512 -182908 214071 -9520 0 0
                        22512 -182962 213868 -9512 0 0
                        22509 -182881 213955 -9512 0 0
                        22511 -182827 213781 -9504 0 0
                        22511 -182530 213984 -9528 0 0
                        22510 -182935 213723 -9512 0 0
                        22510 -182557 213868 -9520 0 0
                        18704 -182811 213871 -9496 0 0
                        """),
                arguments("HallOfSufferingAttack", 115, "room4", """
                        22514 -180958 216860 -9544 0 0
                        22514 -181012 216628 -9536 0 0
                        22514 -181120 216715 -9536 0 0
                        22513 -180661 216599 -9536 0 0
                        22513 -181039 216599 -9536 0 0
                        22511 -180715 216599 -9536 0 0
                        22511 -181012 216889 -9536 0 0
                        22512 -180931 216918 -9536 0 0
                        22512 -180742 216628 -9536 0 0
                        18704 -181039 216633 -9528 0 0
                        """),
                arguments("HallOfSufferingAttack", 115, "room5", """
                        22512 -177372 217854 -9536 0 0
                        22512 -177237 218140 -9536 0 0
                        22512 -177021 217647 -9528 0 0
                        22513 -177372 217792 -9544 0 0
                        22513 -177372 218053 -9536 0 0
                        22514 -177291 217734 -9544 0 0
                        22514 -177264 217792 -9544 0 0
                        22514 -177264 218053 -9536 0 0
                        22515 -177156 217792 -9536 0 0
                        22515 -177075 217647 -9528 0 0
                        18704 -177264 217760 -9544 0 0
                        """),
                arguments("HallOfSufferingAttack", 115, "twins", """
                        25665 -173727 218169 -9536 0 0
                        25666 -173727 218049 -9536 0 0
                        """),
                arguments("HallOfSufferingAttack", 115, "tepios", """
                        32530 -173727 218109 -9536 0 0
                        """),
                arguments("HallOfSufferingDefence", 116, "room1", """
                        22509 -173712 217838 -9559 0 0
                        22509 -173489 218281 -9557 0 0
                        22509 -173824 218389 -9558 0 0
                        22510 -174018 217970 -9559 0 0
                        22510 -173382 218198 -9547 0 0
                        18704 -173727 218109 -9536 0 0
                        """),
                arguments("HallOfSufferingDefence", 116, "room2", """
                        22511 -173456 217976 -9556 0 0
                        22511 -173673 217951 -9547 0 0
                        22509 -173622 218233 -9547 0 0
                        22510 -173775 218218 -9545 0 0
                        22510 -173660 217980 -9542 0 0
                        22510 -173712 217838 -9559 0 0
                        18704 -173727 218109 -9536 0 0
                        """),
                arguments("HallOfSufferingDefence", 116, "room3", """
                        22512 -173489 218281 -9557 0 0
                        22512 -173824 218389 -9558 0 0
                        22512 -174018 217970 -9559 0 0
                        22509 -173382 218198 -9547 0 0
                        22511 -173456 217976 -9556 0 0
                        22511 -173673 217951 -9547 0 0
                        22510 -173622 218233 -9547 0 0
                        22510 -173775 218218 -9545 0 0
                        18704 -173727 218109 -9536 0 0
                        """),
                arguments("HallOfSufferingDefence", 116, "room4", """
                        22514 -173660 217980 -9542 0 0
                        22514 -173712 217838 -9559 0 0
                        22514 -173489 218281 -9557 0 0
                        22513 -173824 218389 -9558 0 0
                        22513 -174018 217970 -9559 0 0
                        22511 -173382 218198 -9547 0 0
                        22511 -173456 217976 -9556 0 0
                        22512 -173673 217951 -9547 0 0
                        22512 -173622 218233 -9547 0 0
                        18704 -173727 218109 -9536 0 0
                        """),
                arguments("HallOfSufferingDefence", 116, "room5", """
                        22512 -173775 218218 -9545 0 0
                        22512 -173660 217980 -9542 0 0
                        22512 -173712 217838 -9559 0 0
                        22513 -173489 218281 -9557 0 0
                        22513 -173824 218389 -9558 0 0
                        22514 -174018 217970 -9559 0 0
                        22514 -173382 218198 -9547 0 0
                        22514 -173456 217976 -9556 0 0
                        22515 -173673 217951 -9547 0 0
                        22515 -173622 218233 -9547 0 0
                        18704 -173727 218109 -9536 0 0
                        """),
                arguments("HallOfSufferingDefence", 116, "twins", """
                        25665 -173727 218169 -9536 0 0
                        25666 -173727 218049 -9536 0 0
                        """),
                arguments("HallOfSufferingDefence", 116, "tepios", """
                        32530 -173727 218109 -9536 0 0
                        """),
                arguments("HallOfErosionAttack", 119, "hall", UNDEAD + """
                        18780 -180911 211652 -12029 49151 240
                        18780 -180911 206551 -12029 16384 240
                        18780 -178417 206558 -12032 16384 240
                        18780 -178418 211653 -12029 49151 240
                        18708 -183290 210004 -11948 61439 0
                        18708 -183288 208205 -11948 4096 0
                        18708 -176039 208203 -11948 28672 0
                        18708 -176036 210002 -11948 36863 0
                        18668 -179664 209443 -12476 16384 120
                        18668 -179093 209738 -12480 40279 120
                        18668 -178248 209688 -12479 24320 120
                        18668 -177998 209100 -12480 16304 120
                        18668 -178246 208493 -12480 8968 120
                        18668 -178808 208339 -12480 -1540 120
                        18668 -179663 208738 -12480 0 120
                        18668 -180498 208330 -12467 3208 120
                        18668 -181070 208502 -12467 -7552 120
                        18668 -181310 209097 -12467 -16408 120
                        18668 -181069 209698 -12467 -24792 120
                        18668 -180228 209744 -12467 25920 120
                        """),
                arguments("HallOfErosionDefence", 120, "hall", UNDEAD + """
                        18667 -179664 209443 -12476 16384 120
                        18711 -179093 209738 -12480 40279 120
                        18667 -178248 209688 -12479 24320 120
                        18668 -177998 209100 -12480 16304 120
                        18711 -178246 208493 -12480 8968 120
                        18668 -178808 208339 -12480 -1540 120
                        18711 -179663 208738 -12480 0 120
                        18711 -180498 208330 -12467 3208 120
                        18667 -181070 208502 -12467 -7552 120
                        18668 -181310 209097 -12467 -16408 120
                        18711 -181069 209698 -12467 -24792 120
                        18668 -180228 209744 -12467 25920 120
                        32535 -176036 210002 -11948 36863 0
                        32535 -176039 208203 -11948 28672 0
                        32535 -183288 208205 -11948 4096 0
                        32535 -183290 210004 -11948 61439 0
                        32541 -178418 211653 -12029 49151 0
                        32541 -178417 206558 -12029 16384 0
                        32541 -180911 206551 -12029 16384 0
                        32541 -180911 211652 -12029 49151 0
                        """),
                arguments("HallOfErosionDefence", 120, "tumors", """
                        18708 -176036 210002 -11948 36863 0
                        18708 -176039 208203 -11948 28672 0
                        18708 -183288 208205 -11948 4096 0
                        18708 -183290 210004 -11948 61439 0
                        """));
    }

    @ParameterizedTest(name = "{0}, {2}")
    @MethodSource("placesByGroup")
    void group_shouldStandAtItsPlaces(String hall, int id, String group, String expected) {
        final String actual = shipped(hall, id).npcs().stream()
                .filter(npc -> npc.group().equals(group))
                .map(npc -> "%d %d %d %d %d %d\n"
                        .formatted(npc.npcId(), npc.x(), npc.y(), npc.z(), npc.heading(), npc.respawn()))
                .collect(Collectors.joining());

        assertThat(actual).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(ints = {18667, 18668})
    void ward_shouldNotMove(int npcId) throws Exception {
        final String actual = XPathFactory.newInstance()
                .newXPath()
                .evaluate(
                        "/list/npc[@id='" + npcId + "']/status/@canMove",
                        DocumentBuilderFactory.newInstance()
                                .newDocumentBuilder()
                                .parse(Path.of("data/stats/npcs/18600-18699.xml")
                                        .toFile()));

        assertThat(actual).isEqualTo("false");
    }

    private static InstanceTemplate shipped(String hall, int id) {
        final InstanceTemplates templates = new InstanceTemplates();
        templates.parseFile(Path.of("data/instances", hall + ".xml").toFile());
        final Instance instance = mock(Instance.class);
        assertThat(templates.applyTo(instance, id)).isTrue();
        final ArgumentCaptor<InstanceTemplate> template = ArgumentCaptor.forClass(InstanceTemplate.class);
        verify(instance).apply(template.capture());
        return template.getValue();
    }
}
