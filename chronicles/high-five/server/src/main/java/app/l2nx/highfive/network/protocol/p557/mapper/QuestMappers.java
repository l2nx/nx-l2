/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.quest.view.QuestGuideOpened;
import app.l2nx.highfive.quest.view.QuestKillsShown;
import app.l2nx.highfive.quest.view.QuestLogShown;
import app.l2nx.highfive.quest.view.QuestMarked;
import app.l2nx.highfive.quest.view.TutorialMarkShown;
import app.l2nx.protocol.game.p557.wire.SExQuestNpcLogList;
import app.l2nx.protocol.game.p557.wire.SExShowQuestInfo;
import app.l2nx.protocol.game.p557.wire.SExShowQuestMark;
import app.l2nx.protocol.game.p557.wire.SQuestlist;
import app.l2nx.protocol.game.p557.wire.SShowTutorialMark;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class QuestMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(QuestGuideOpened.class, _ -> SExShowQuestInfo.INSTANCE),
                shared(
                        QuestKillsShown.class,
                        event -> new SExQuestNpcLogList(
                                event.questId(),
                                event.kills().stream()
                                        .map(kind -> new SExQuestNpcLogList.Kills(kind.npcId(), kind.count()))
                                        .toList())),
                shared(
                        QuestLogShown.class,
                        event -> new SQuestlist(event.quests().stream()
                                .map(quest -> new SQuestlist.Quest(
                                        quest.questId(), quest.stepsDone() == 0 ? quest.step() : quest.stepsDone()))
                                .toList())),
                shared(QuestMarked.class, event -> new SExShowQuestMark(event.questId(), event.step())),
                shared(TutorialMarkShown.class, event -> new SShowTutorialMark(event.number())));
    }
}
