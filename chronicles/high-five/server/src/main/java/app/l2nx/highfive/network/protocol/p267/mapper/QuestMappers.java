/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExQuestNpcLogList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowQuestInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowQuestMark;
import app.l2nx.highfive.network.protocol.p267.serverpackets.GmViewQuestInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.QuestList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.TutorialEnableClientEvent;
import app.l2nx.highfive.network.protocol.p267.serverpackets.TutorialShowQuestionMark;
import app.l2nx.highfive.quest.view.QuestGuideOpened;
import app.l2nx.highfive.quest.view.QuestKillsShown;
import app.l2nx.highfive.quest.view.QuestLogShown;
import app.l2nx.highfive.quest.view.QuestMarked;
import app.l2nx.highfive.quest.view.QuestsInspected;
import app.l2nx.highfive.quest.view.TutorialEventsAwaited;
import app.l2nx.highfive.quest.view.TutorialMarkShown;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class QuestMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(QuestsInspected.class, GmViewQuestInfo::new),
                shared(QuestGuideOpened.class, _ -> ExShowQuestInfo.STATIC_PACKET),
                shared(QuestKillsShown.class, ExQuestNpcLogList::new),
                shared(QuestLogShown.class, QuestList::new),
                shared(QuestMarked.class, event -> new ExShowQuestMark(event.questId())),
                shared(TutorialEventsAwaited.class, event -> new TutorialEnableClientEvent(event.events())),
                shared(TutorialMarkShown.class, event -> new TutorialShowQuestionMark(event.number())));
    }
}
