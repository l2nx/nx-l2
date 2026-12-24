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
import app.l2nx.highfive.quest.view.QuestsInspected;
import app.l2nx.highfive.quest.view.TutorialEventsAwaited;
import app.l2nx.highfive.quest.view.TutorialMarkShown;
import app.l2nx.protocol.game.p557.wire.SExQuestNpcLogList;
import app.l2nx.protocol.game.p557.wire.SExShowQuestInfo;
import app.l2nx.protocol.game.p557.wire.SExShowQuestMark;
import app.l2nx.protocol.game.p557.wire.SGmViewQuestInfo;
import app.l2nx.protocol.game.p557.wire.SQuestlist;
import app.l2nx.protocol.game.p557.wire.SShowTutorialMark;
import app.l2nx.protocol.game.p557.wire.STutorialEnableClientEvent;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class QuestMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(
                        QuestsInspected.class,
                        event -> new SGmViewQuestInfo(
                                event.playerName(),
                                event.quests().stream()
                                        .map(quest -> new SGmViewQuestInfo.Quest(quest.questId(), quest.step()))
                                        .toList())),
                shared(QuestGuideOpened.class, _ -> SExShowQuestInfo.INSTANCE),
                shared(QuestKillsShown.class, QuestMappers::kills),
                shared(
                                QuestLogShown.class,
                                event -> new SQuestlist(event.quests().stream()
                                        .map(QuestMappers::quest)
                                        .toList()))
                        .sizeHint(512),
                shared(
                        QuestMarked.class,
                        event -> SExShowQuestMark.builder()
                                .questId(event.questId())
                                .step(event.step())
                                .build()),
                shared(TutorialEventsAwaited.class, event -> new STutorialEnableClientEvent(event.events())),
                shared(TutorialMarkShown.class, event -> new SShowTutorialMark(event.number())));
    }

    private static SQuestlist.Quest quest(QuestLogShown.Entry entry) {
        return SQuestlist.Quest.builder()
                .id(entry.questId())
                .state(entry.stepsDoneMask() == 0 ? entry.step() : entry.stepsDoneMask())
                .build();
    }

    private static SExQuestNpcLogList kills(QuestKillsShown event) {
        return SExQuestNpcLogList.builder()
                .questId(event.questId())
                .kills(event.kills().stream()
                        .map(kind -> SExQuestNpcLogList.Kills.builder()
                                .npcId(kind.npcId())
                                .count(kind.count())
                                .build())
                        .toList())
                .build();
    }
}
