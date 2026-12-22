/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.quest.view.QuestLogShown;
import app.l2nx.protocol.game.p557.wire.SQuestlist;
import java.util.List;
import org.junit.jupiter.api.Test;

class QuestMappersTest {
    @Test
    void questLog_shouldTellTheStepsDone_onlyWhenSomeWereSkipped() {
        final int steps1And4 = 0x80000009;

        assertThat(Rows.packet(
                        new QuestMappers().rows(),
                        new QuestLogShown(List.of(
                                new QuestLogShown.Entry(1, 2, 0), new QuestLogShown.Entry(255, 4, steps1And4)))))
                .isEqualTo(new SQuestlist(List.of(new SQuestlist.Quest(1, 2), new SQuestlist.Quest(255, steps1And4))));
    }
}
