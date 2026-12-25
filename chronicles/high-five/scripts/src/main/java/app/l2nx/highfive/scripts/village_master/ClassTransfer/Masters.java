/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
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
package app.l2nx.highfive.scripts.village_master.ClassTransfer;

import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.Builder;

/**
 * Masters who teach the same classes and say the same.
 *
 * @param pagesOf the NPC whose pages all of them show, {@code null} when each has its own
 * @param firstLinked the pages from here to {@code lastLinked} tell of the classes and link to each other
 * @param greetings the last one fits everybody
 * @param refusals for who asks for a transfer that is not open to them; whom none fits is greeted again
 */
@Builder(toBuilder = true)
record Masters(
        List<Integer> npcIds,
        Integer pagesOf,
        int firstLinked,
        int lastLinked,
        List<Answer> greetings,
        List<Answer> refusals,
        List<Transfer> transfers) {
    String greet(int npcId, PlayerClass played) {
        return page(npcId, pageFor(greetings, played));
    }

    String refuse(int npcId, PlayerClass played) {
        return page(
                npcId,
                pageFor(Stream.concat(refusals.stream(), greetings.stream()).toList(), played));
    }

    private static int pageFor(List<Answer> answers, PlayerClass played) {
        return answers.stream()
                .filter(answer -> answer.to().test(played))
                .findFirst()
                .orElseThrow()
                .page();
    }

    String page(int npcId, int number) {
        return number == Answer.NO_MORE_TRANSFERS
                ? "no-more-transfers.htm"
                : "%d-%02d.htm".formatted(pagesOf == null ? npcId : pagesOf, number);
    }

    String[] linkedPages(int npcId) {
        return IntStream.rangeClosed(firstLinked, lastLinked)
                .mapToObj(number -> page(npcId, number))
                .toArray(String[]::new);
    }

    /** Those that only an answer opens. */
    Stream<String> pages(int npcId) {
        return IntStream.concat(
                        Stream.concat(greetings.stream(), refusals.stream()).mapToInt(Answer::page),
                        transfers.stream().flatMapToInt(Transfer::pages))
                .mapToObj(number -> page(npcId, number));
    }
}
