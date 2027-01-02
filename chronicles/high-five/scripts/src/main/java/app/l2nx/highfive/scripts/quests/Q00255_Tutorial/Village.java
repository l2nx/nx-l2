/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.scripts.quests.Q00255_Tutorial;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import java.util.List;
import java.util.stream.Stream;
import lombok.Builder;
import org.jspecify.annotations.Nullable;

/**
 * Where a newcomer begins: the Newbie Helper, who wants a Blue Gemstone for a recommendation, and the master who takes the recommendation.
 *
 * @param place of the helper
 * @param helps whom the helper sends to the Gremlins; from then on they serve everybody
 * @param sent the first page
 * @param sentAgain while the gemstone is missing
 * @param recommended for the gemstone
 * @param notHandedOver while the newcomer has not been to the master
 * @param afterwards once they have
 * @param voiceOfTheMaster names the master
 * @param spiritshots how many the master pays a mage; 0 where everybody gets Soulshots, from the helper too
 */
@Builder(toBuilder = true)
record Village(
        int helper,
        Location place,
        Newcomers helps,
        PageByKind sent,
        PageByKind sentAgain,
        PageByKind recommended,
        String notHandedOver,
        String afterwards,
        int recommendation,
        String voiceOfTheMaster,
        int spiritshots,
        Master master) {
    /** Of the helper, for who is none of theirs. */
    static final String NONE_OF_OURS = "30009-006.html";

    static final Village HUMAN_FIGHTERS = builder()
            .helper(30009)
            .place(new Location(-71424, 258336, -3109))
            .helps(player -> player.getPlayerClass() == PlayerClass.FIGHTER)
            .sent(PageByKind.same("30009-001.html"))
            .sentAgain(PageByKind.same("30009-002.html"))
            .recommended(PageByKind.same("30009-003.html"))
            .notHandedOver("30009-004.html")
            .afterwards("30009-005.html")
            .recommendation(1067)
            .voiceOfTheMaster("tutorial_voice_010a")
            .spiritshots(100)
            .master(Master.builder()
                    .npcId(30008)
                    .asked("30008-001.html")
                    .paid("30008-002.html")
                    .tooEarly("30008-003.html")
                    .afterwards("30008-004.html")
                    .toKamaelVillage("30008-005.html")
                    .toTheVillage("30008-006.html")
                    .guide(new Location(-84081, 243277, -3723))
                    .paysByTheStep(true)
                    .remindsOfTheMap(true)
                    .build())
            .build();

    static final Village HUMAN_MAGES = builder()
            .helper(30019)
            .place(new Location(-91036, 248044, -3568))
            .helps(player -> player.getPlayerClass() == PlayerClass.MAGE)
            .sent(PageByKind.same("30019-001.html"))
            .sentAgain(PageByKind.same("30019-002.html"))
            .recommended(PageByKind.same("30019-003.html"))
            .notHandedOver("30019-004.html")
            .afterwards("30009-005.html")
            .recommendation(1068)
            .voiceOfTheMaster("tutorial_voice_010b")
            .spiritshots(200)
            .master(Master.builder()
                    .npcId(30017)
                    .asked("30017-001.html")
                    .paid("30017-002.html")
                    .tooEarly("30017-003.html")
                    .afterwards("30017-004.html")
                    .toKamaelVillage("30017-005.html")
                    .toTheVillage("30017-006.html")
                    .guide(new Location(-84081, 243277, -3723))
                    .showsTheGuideOfKamaelVillage(true)
                    .build())
            .build();

    static final Village ELVES = builder()
            .helper(30400)
            .place(new Location(46112, 41200, -3504))
            .helps(player -> player.getRace() == Race.ELF)
            .sent(new PageByKind("30009-001.html", "30019-001.html"))
            .sentAgain(new PageByKind("30009-002.html", "30019-002.html"))
            .recommended(new PageByKind("30400-003f.html", "30400-003m.html"))
            .notHandedOver("30400-004.html")
            .afterwards("30009-005.html")
            .recommendation(1069)
            .voiceOfTheMaster("tutorial_voice_010c")
            .spiritshots(200)
            .master(Master.builder()
                    .npcId(30370)
                    .asked("30370-001.html")
                    .paid("30370-002.html")
                    .tooEarly("30370-003.html")
                    .afterwards("30370-004.html")
                    .toKamaelVillage("30370-005.html")
                    .toTheVillage("30370-006.html")
                    .guide(new Location(45475, 48359, -3060))
                    .showsTheGuideOfKamaelVillage(true)
                    .remindsOfTheMap(true)
                    .build())
            .build();

    static final Village DARK_ELVES = builder()
            .helper(30131)
            .place(new Location(28384, 11056, -4233))
            .helps(player -> player.getRace() == Race.DARK_ELF)
            .sent(new PageByKind("30009-001.html", "30019-001.html"))
            .sentAgain(new PageByKind("30009-002.html", "30019-002.html"))
            .recommended(new PageByKind("30131-003f.html", "30131-003m.html"))
            .notHandedOver("30131-004.html")
            .afterwards("30009-005.html")
            .recommendation(1070)
            .voiceOfTheMaster("tutorial_voice_010d")
            .spiritshots(200)
            .master(Master.builder()
                    .npcId(30129)
                    .asked("30129-001.html")
                    .paid("30129-002.html")
                    .tooEarly("30129-003.html")
                    .afterwards("30129-004.html")
                    .toKamaelVillage("30129-005.html")
                    .toTheVillage("30129-006.html")
                    .guide(new Location(17024, 13296, -3744))
                    .showsTheGuideOfKamaelVillage(true)
                    .remindsOfTheMap(true)
                    .build())
            .build();

    static final Village ORCS = builder()
            .helper(30575)
            .place(new Location(-56736, -113680, -672))
            .helps(player -> player.getRace() == Race.ORC)
            .sent(new PageByKind("30009-001.html", "30575-001.html"))
            .sentAgain(new PageByKind("30009-002.html", "30575-002.html"))
            .recommended(new PageByKind("30575-003f.html", "30575-003m.html"))
            .notHandedOver("30575-004.html")
            .afterwards("30009-005.html")
            .recommendation(1496)
            .voiceOfTheMaster("tutorial_voice_010e")
            .master(Master.builder()
                    .npcId(30573)
                    .asked("30573-001.html")
                    .paid("30573-002.html")
                    .tooEarly("30573-003.html")
                    .afterwards("30573-004.html")
                    .toKamaelVillage("30573-005.html")
                    .toTheVillage("30573-006.html")
                    .guide(new Location(-45032, -113598, -192))
                    .showsTheGuideOfKamaelVillage(true)
                    .remindsOfTheMap(true)
                    .build())
            .build();

    static final Village DWARVES = builder()
            .helper(30530)
            .place(new Location(108567, -173994, -406))
            .helps(player -> player.getRace() == Race.DWARF)
            .sent(PageByKind.same("30009-001.html"))
            .sentAgain(PageByKind.same("30009-002.html"))
            .recommended(PageByKind.same("30530-003.html"))
            .notHandedOver("30530-004.html")
            .afterwards("30009-005.html")
            .recommendation(1498)
            .voiceOfTheMaster("tutorial_voice_010f")
            .spiritshots(100)
            .master(Master.builder()
                    .npcId(30528)
                    .asked("30528-001.html")
                    .paid("30528-002.html")
                    .tooEarly("30528-003.html")
                    .afterwards("30528-004.html")
                    .toKamaelVillage("30528-005.html")
                    .toTheVillage("30528-006.html")
                    .guide(new Location(115632, -177996, -905))
                    .showsTheGuideOfKamaelVillage(true)
                    .remindsOfTheMap(true)
                    .build())
            .build();

    static final Village KAMAEL = builder()
            .helper(32134)
            .place(new Location(-125872, 38016, 1251))
            .helps(player -> player.getRace() == Race.KAMAEL)
            .sent(PageByKind.same("32134-001.html"))
            .sentAgain(PageByKind.same("32134-002.html"))
            .recommended(PageByKind.same("32134-003.html"))
            .notHandedOver("32134-004.html")
            .afterwards("32134-005.html")
            .recommendation(9881)
            .voiceOfTheMaster("tutorial_voice_010g")
            .master(Master.builder()
                    .npcId(32133)
                    .asked("32133-001.html")
                    .paid("32133-002.html")
                    .tooEarly("32133-003.html")
                    .afterwards("32133-004.html")
                    .paysByTheStep(true)
                    .remindsOfTheMap(true)
                    .build())
            .build();

    static final List<Village> ALL = List.of(HUMAN_FIGHTERS, HUMAN_MAGES, ELVES, DARK_ELVES, ORCS, DWARVES, KAMAEL);

    @FunctionalInterface
    interface Newcomers {
        boolean include(Player player);
    }

    /** One page for a fighter and one for a mage. */
    @Builder(toBuilder = true)
    record PageByKind(String fighter, String mage) {
        private static PageByKind same(String page) {
            return new PageByKind(page, page);
        }

        String of(Player player) {
            return player.isMageClass() ? mage : fighter;
        }

        private Stream<String> pages() {
            return Stream.of(fighter, mage);
        }
    }

    /**
     * @param asked who brings the recommendation is asked for it
     * @param tooEarly for who has none yet
     * @param toKamaelVillage {@code null} for the one who stands in that village
     * @param toTheVillage {@code null} for the same one, as the place is
     * @param guide the place the page before it shows, near the Newbie Guide of the village
     * @param paysByTheStep each newcomer once; the others pay by what is in the bag
     */
    @Builder(toBuilder = true)
    record Master(
            int npcId,
            String asked,
            String paid,
            String tooEarly,
            String afterwards,
            @Nullable String toKamaelVillage,
            @Nullable String toTheVillage,
            @Nullable Location guide,
            boolean paysByTheStep,
            boolean showsTheGuideOfKamaelVillage,
            boolean remindsOfTheMap) {
        boolean isInKamaelVillage() {
            return toKamaelVillage == null;
        }

        private Stream<String> pages() {
            return isInKamaelVillage()
                    ? Stream.of(asked, paid, tooEarly, afterwards)
                    : Stream.of(asked, paid, tooEarly, afterwards, toKamaelVillage, toTheVillage);
        }
    }

    /** A mage has Spiritshots, but for an Orc Mystic. */
    boolean givesSpiritshotsTo(Player player) {
        return (spiritshots > 0) && player.isMageClass() && (player.getPlayerClass() != PlayerClass.ORC_MAGE);
    }

    Stream<String> pages() {
        return Stream.of(
                        sent.pages(),
                        sentAgain.pages(),
                        recommended.pages(),
                        Stream.of(notHandedOver, afterwards),
                        master.pages())
                .flatMap(pages -> pages);
    }
}
