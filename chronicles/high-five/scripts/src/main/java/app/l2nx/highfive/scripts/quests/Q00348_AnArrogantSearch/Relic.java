/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.quests.Q00348_AnArrogantSearch;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.QuestProgress;
import java.util.List;
import lombok.Builder;
import org.jspecify.annotations.Nullable;

/**
 * One of the three relics of Saint Solina. They are found in any order.
 *
 * @param search how far the player has come with it, one of the values below
 * @param keeper who knows where the ark is
 * @param whereItIs what the keeper says for the letter
 * @param stillSought while the player has no key
 * @param keyIsThere while the ark is still locked
 * @param thanks once it is open
 * @param key the ark opens with it
 * @param arkIsLocked without the key
 * @param lair the NPC beside which the guardian comes: the ark, or the corpse of its first guardian
 * @param whenStruck at the first blow only; {@code null} for one that says nothing then
 * @param whenDead {@code null} for one that is not killed for the key
 */
@Builder(toBuilder = true)
record Relic(
        int itemId,
        QuestCounter search,
        int keeper,
        int letter,
        String whereItIs,
        String stillSought,
        String keyIsThere,
        String thanks,
        int ark,
        Location arkPlace,
        int key,
        String arkOpens,
        String arkIsLocked,
        String arkIsEmpty,
        int lair,
        Location lairPlace,
        int guardian,
        NpcStringId whenCalled,
        @Nullable NpcStringId whenStruck,
        @Nullable NpcStringId whenDead) {
    // The values of the search
    static final int LETTER_NOT_READ = 0;
    static final int GUARDIAN_SOUGHT = 1;
    static final int GUARDIAN_BEATEN = 2;
    static final int ARK_OPENED = 3;

    // NPCs
    private static final int HARNE = 30144;
    private static final int MARTIEN = 30645;
    private static final int HOLY_ARK_OF_SECRECY_1 = 30977;
    private static final int HOLY_ARK_OF_SECRECY_2 = 30978;
    private static final int HOLY_ARK_OF_SECRECY_3 = 30979;
    private static final int ARK_GUARDIANS_CORPSE = 30980;
    private static final int CLAUDIA_ATHEBALDT = 31001;

    // Items
    private static final int HANELLINS_1ST_LETTER = 4288;
    private static final int HANELLINS_2ND_LETTER = 4289;
    private static final int HANELLINS_3RD_LETTER = 4290;
    private static final int FIRST_KEY_OF_ARK = 4291;
    private static final int SECOND_KEY_OF_ARK = 4292;
    private static final int THIRD_KEY_OF_ARK = 4293;
    private static final int BOOK_OF_SAINT = 4397;
    private static final int BLOOD_OF_SAINT = 4398;
    private static final int BOUGH_OF_SAINT = 4399;

    // Quest Monsters
    private static final int ARK_GUARDIAN_ELBEROTH = 27182;
    private static final int ARK_GUARDIAN_SHADOWFANG = 27183;
    private static final int ANGEL_KILLER = 27184;

    // Locations
    private static final Location FIRST_ARK = new Location(-418, 44174, -3568);
    private static final Location CORPSE = new Location(2908, 44128, -2712);
    private static final Location SECOND_ARK = new Location(181472, 7158, -2725);
    private static final Location THIRD_ARK = new Location(50693, 158674, 376);

    /** Its guardian was murdered; the murderer flees and leaves the key with the corpse. */
    static final Relic BLOOD = builder()
            .itemId(BLOOD_OF_SAINT)
            .search(QuestCounter.named("searchForTheBlood"))
            .keeper(HARNE)
            .letter(HANELLINS_1ST_LETTER)
            .whereItIs("30144-01.html")
            .stillSought("30144-03.html")
            .keyIsThere("30144-04.html")
            .thanks("30144-05.html")
            .ark(HOLY_ARK_OF_SECRECY_1)
            .arkPlace(FIRST_ARK)
            .key(FIRST_KEY_OF_ARK)
            .arkOpens("30977-01.html")
            .arkIsLocked("30977-03.html")
            .arkIsEmpty("30977-02.html")
            .lair(ARK_GUARDIANS_CORPSE)
            .lairPlace(CORPSE)
            .guardian(ANGEL_KILLER)
            .whenCalled(NpcStringId.I_HAVE_THE_KEY_WHY_DON_T_YOU_COME_AND_TAKE_IT)
            .build();

    static final Relic BOOK = builder()
            .itemId(BOOK_OF_SAINT)
            .search(QuestCounter.named("searchForTheBook"))
            .keeper(CLAUDIA_ATHEBALDT)
            .letter(HANELLINS_2ND_LETTER)
            .whereItIs("31001-01.html")
            .stillSought("31001-03.html")
            .keyIsThere("31001-04.html")
            .thanks("31001-05.html")
            .ark(HOLY_ARK_OF_SECRECY_2)
            .arkPlace(SECOND_ARK)
            .key(SECOND_KEY_OF_ARK)
            .arkOpens("30978-01.html")
            .arkIsLocked("30978-02.html")
            .arkIsEmpty("30978-03.html")
            .lair(HOLY_ARK_OF_SECRECY_2)
            .lairPlace(SECOND_ARK)
            .guardian(ARK_GUARDIAN_ELBEROTH)
            .whenCalled(NpcStringId.THAT_DOESN_T_BELONG_TO_YOU_DON_T_TOUCH_IT)
            .whenStruck(NpcStringId.SORRY_ABOUT_THIS_BUT_I_MUST_KILL_YOU_NOW)
            .whenDead(NpcStringId.YOU_FOOLS_WILL_GET_WHAT_S_COMING_TO_YOU)
            .build();

    static final Relic BOUGH = builder()
            .itemId(BOUGH_OF_SAINT)
            .search(QuestCounter.named("searchForTheBough"))
            .keeper(MARTIEN)
            .letter(HANELLINS_3RD_LETTER)
            .whereItIs("30645-01.html")
            .stillSought("30645-03.html")
            .keyIsThere("30645-04.html")
            .thanks("30645-05.html")
            .ark(HOLY_ARK_OF_SECRECY_3)
            .arkPlace(THIRD_ARK)
            .key(THIRD_KEY_OF_ARK)
            .arkOpens("30979-01.html")
            .arkIsLocked("30979-02.html")
            .arkIsEmpty("30979-03.html")
            .lair(HOLY_ARK_OF_SECRECY_3)
            .lairPlace(THIRD_ARK)
            .guardian(ARK_GUARDIAN_SHADOWFANG)
            .whenCalled(NpcStringId.GET_OUT_OF_MY_SIGHT_YOU_INFIDELS)
            .whenStruck(NpcStringId.I_SHALL_DRENCH_THIS_MOUNTAIN_WITH_YOUR_BLOOD)
            .whenDead(NpcStringId.YOU_GUYS_WOULDN_T_KNOW_THE_SEVEN_SEALS_ARE_ARRRGH)
            .build();

    static final List<Relic> ALL = List.of(BLOOD, BOOK, BOUGH);

    static long arksOpened(QuestProgress progress) {
        return ALL.stream()
                .filter(relic -> progress.get(relic.search) == ARK_OPENED)
                .count();
    }

    /** From the letter of Hanellin until the ark is open. */
    boolean isSought(QuestProgress progress) {
        final int stage = progress.get(search);
        return (stage == GUARDIAN_SOUGHT) || (stage == GUARDIAN_BEATEN);
    }

    boolean isKeptByItsGuardian() {
        return lair == ark;
    }
}
