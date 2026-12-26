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
import java.io.File;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;

class CrystalCavernsTemplateTest {
    private static final int TEMPLATE_ID = 10;

    private static InstanceTemplate template;

    @BeforeAll
    static void readTheShippedFile() {
        final InstanceTemplates templates = new InstanceTemplates();
        templates.parseFile(new File("data/instances/CrystalCaverns.xml"));
        final Instance instance = mock(Instance.class);
        assertThat(templates.applyTo(instance, TEMPLATE_ID)).isTrue();
        final ArgumentCaptor<InstanceTemplate> applied = ArgumentCaptor.forClass(InstanceTemplate.class);
        verify(instance).apply(applied.capture());
        template = applied.getValue();
    }

    @Test
    void run_shouldKeepItsTimesItsExitAndItsDoors() {
        final InstanceTemplate expected = InstanceTemplate.NONE.toBuilder()
                .id(TEMPLATE_ID)
                .activityMinutes(90)
                .summonAllowed(false)
                .emptyMillis(1_200_000)
                .exit(new Location(149442, 173520, -5024))
                .reenterType(InstanceReenterType.ON_ENTER)
                .reenterTime(new InstanceReenterTimeHolder(86_400_000))
                .doorIds(IntStream.concat(IntStream.rangeClosed(24220001, 24220026), IntStream.of(24220061))
                        .boxed()
                        .toList())
                .build();

        assertThat(template).usingRecursiveComparison().ignoringFields("npcs").isEqualTo(expected);
    }

    /** None is called {@code general}: nobody appears before a script asks. */
    @Test
    void groups_shouldBeThoseTheScriptsAskFor() {
        assertThat(template.npcs().stream().map(InstanceNpc::group).distinct())
                .containsExactly(
                        "beforeTheGates",
                        "square",
                        "secretRoom1",
                        "secretRoom2",
                        "secretRoom3",
                        "secretRoom4",
                        "corridor1",
                        "corridor2",
                        "corridor3",
                        "corridor4",
                        "oracles1",
                        "oracles2",
                        "oracles3");
    }

    @Test
    void npcs_shouldWanderAndStayDead() {
        assertThat(template.npcs()).isNotEmpty().allMatch(npc -> npc.randomWalk() && (npc.respawn() == 0));
    }

    static Stream<Arguments> placesByGroup() {
        return Stream.of(
                arguments("beforeTheGates", """
                        22275 148206 149486 -12140 32308
                        22277 148203 151093 -12140 31100
                        22279 144063 150238 -12132 29654
                        22279 144300 149118 -12135 5520
                        22279 144397 149337 -12132 644
                        22279 144426 150639 -12132 50655
                        22282 145841 151097 -12132 31810
                        22282 144387 149958 -12132 61173
                        22282 145821 149498 -12132 31490
                        22282 146619 149694 -12132 33374
                        22282 146669 149244 -12132 31360
                        22284 144147 151375 -12132 58395
                        22284 144485 151067 -12132 64786
                        22284 144356 149571 -12132 63516
                        22285 144151 150962 -12132 664
                        22285 146657 151365 -12132 33154
                        22285 146623 150857 -12132 28034
                        22285 147046 151089 -12132 32941
                        22285 145704 151255 -12132 32523
                        22285 145359 151101 -12132 32767
                        22285 147785 150817 -12132 27423
                        22285 147727 151375 -12132 37117
                        22285 145428 149494 -12132 890
                        22285 145601 149682 -12132 32442
                        22285 147003 149476 -12132 31554
                        22285 147738 149210 -12132 20971
                        22285 147769 149757 -12132 34980
                        """),
                arguments("square", """
                        22280 144437 143395 -11969 34248
                        22281 149241 143735 -12230 24575
                        22281 147917 146861 -12289 60306
                        22281 144406 147782 -12133 14349
                        22281 144960 146881 -12039 23881
                        22281 144985 147679 -12135 27594
                        22283 147784 143540 -12222 2058
                        22283 149091 143491 -12230 24836
                        22287 144479 147569 -12133 20723
                        22287 145158 146986 -12058 21970
                        22287 145142 147175 -12092 24420
                        22287 145110 147133 -12088 22465
                        22287 144664 146604 -12028 14861
                        22287 144596 146600 -12028 14461
                        22288 143925 146773 -12037 10813
                        22288 144415 147070 -12069 8568
                        22288 143794 145584 -12027 14849
                        22288 143429 146166 -12030 4078
                        22288 144477 147009 -12056 8752
                        22289 142577 145319 -12029 5403
                        22289 143831 146902 -12051 9717
                        22289 143714 146705 -12028 10044
                        22289 143937 147134 -12078 7517
                        22293 143356 145287 -12027 8126
                        22293 143462 144352 -12008 25905
                        22293 143745 142529 -11882 17102
                        22293 144574 144032 -12005 34668
                        22295 143992 142419 -11884 19697
                        22295 144671 143966 -12004 32088
                        22295 144440 143269 -11957 34169
                        22295 142642 146362 -12028 281
                        22295 143865 142707 -11881 21326
                        22295 143573 142530 -11879 16141
                        22295 143148 146039 -12031 65014
                        22295 143001 144853 -12014 0
                        22296 147505 146580 -12260 59041
                        22296 149366 146932 -12358 39407
                        22296 149284 147029 -12352 41120
                        22296 149439 143940 -12230 23189
                        22296 147698 143995 -12220 27028
                        22296 141885 144969 -12007 2526
                        22296 147843 143763 -12220 28386
                        22296 144753 143650 -11982 35429
                        22296 147613 146760 -12271 56296
                        """),
                arguments("secretRoom1", """
                        22288 143114 140027 -11888 15025
                        22288 142173 140973 -11888 55698
                        22289 143210 140577 -11888 17164
                        22289 142638 140107 -11888 6571
                        22297 142547 140938 -11888 48556
                        22298 142690 140479 -11887 7663
                        """),
                arguments("secretRoom2", """
                        22303 146276 141483 -11880 34643
                        22287 145707 142161 -11880 28799
                        22288 146857 142129 -11880 33647
                        22288 146869 142000 -11880 31215
                        22289 146897 140880 -11880 19210
                        """),
                arguments("secretRoom3", """
                        22302 145123 143713 -12808 65323
                        22294 145188 143331 -12808 496
                        22294 145181 144104 -12808 64415
                        22293 144994 143431 -12808 65431
                        22293 144976 143915 -12808 61461
                        """),
                arguments("secretRoom4", """
                        22304 150563 142240 -12108 16454
                        22294 150769 142495 -12108 16870
                        22281 150783 141995 -12108 20033
                        22283 150273 141983 -12108 16043
                        22294 150276 142492 -12108 13540
                        """),
                arguments("corridor1", """
                        22305 145260 152387 -12165 32767
                        22305 144967 152390 -12165 30464
                        22305 145610 152586 -12165 17107
                        22305 145620 152397 -12165 8191
                        22418 146081 152847 -12165 31396
                        22418 146795 152641 -12165 33850
                        """),
                arguments("corridor2", """
                        22306 147740 152767 -12165 65043
                        22306 148215 152828 -12165 970
                        22306 147743 152846 -12165 64147
                        22418 148207 152725 -12165 61801
                        22419 149058 152828 -12165 64564
                        """),
                arguments("corridor3", """
                        22307 150735 152316 -12145 31930
                        22307 150725 152467 -12165 33635
                        22307 151058 152316 -12146 65342
                        22307 151057 152461 -12165 2171
                        """),
                arguments("corridor4", """
                        22416 151636 150280 -12142 36869
                        22416 149893 150232 -12165 64258
                        22416 149864 150110 -12165 65054
                        22416 151926 150218 -12165 31613
                        22420 149986 150051 -12165 105
                        22420 151970 149997 -12165 32170
                        22420 150744 150006 -12165 63
                        """),
                arguments("oracles1", """
                        32274 147090 152505 -12169 31613
                        32275 147090 152575 -12169 31613
                        32274 147090 152645 -12169 31613
                        32274 147090 152715 -12169 31613
                        """),
                arguments("oracles2", """
                        32274 149783 152505 -12169 31613
                        32274 149783 152645 -12169 31613
                        32276 149783 152715 -12169 31613
                        """),
                arguments("oracles3", """
                        32274 152461 152505 -12169 31613
                        32277 152461 152645 -12169 31613
                        """));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("placesByGroup")
    void group_shouldStandAtItsPlaces(String group, String expected) {
        final String actual = template.npcs().stream()
                .filter(npc -> npc.group().equals(group))
                .map(npc -> "%d %d %d %d %d\n".formatted(npc.npcId(), npc.x(), npc.y(), npc.z(), npc.heading()))
                .collect(Collectors.joining());

        assertThat(actual).isEqualTo(expected);
    }
}
