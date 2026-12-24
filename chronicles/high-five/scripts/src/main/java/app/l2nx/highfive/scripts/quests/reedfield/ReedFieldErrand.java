/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.reedfield;

import java.util.List;
import lombok.Builder;

/**
 * What makes one of the two errands of the Reed Field differ from the other: the course is the same,
 * {@link ReedFieldCourse}.
 *
 * @param npc who gives the quest; the pages up to the yes are named after them
 * @param certificate the paper of the Winds of Change that lets the player in, handed over at the end
 * @param rival the other errand: who completed it cannot do this one
 * @param machine always leaves a piece
 * @param spirits may leave a fragment
 */
@Builder(toBuilder = true)
public record ReedFieldErrand(
        int questId,
        int npc,
        int certificate,
        Class<?> rival,
        int machine,
        int piece,
        List<Integer> spirits,
        int fragment,
        String noPieceYetPage,
        String somePiecesPage,
        String piecesBroughtPage,
        String sentForFragmentsPage,
        String noFragmentYetPage,
        String someFragmentsPage,
        String rewardPage,
        String completedPage,
        String rivalCompletedPage) {
    String page(String ending) {
        return npc + ending;
    }
}
