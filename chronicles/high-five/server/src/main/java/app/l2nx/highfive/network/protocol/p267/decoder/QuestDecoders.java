/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.quest.command.AbandonQuest;
import app.l2nx.highfive.quest.command.PressTutorialMark;
import app.l2nx.highfive.quest.command.ReportTutorialEvent;
import app.l2nx.highfive.quest.command.ShowQuestLog;
import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public final class QuestDecoders {
    private QuestDecoders() {}

    public static Object questList(ByteBuf frame, GameConnection connection) {
        return ShowQuestLog.INSTANCE;
    }

    public static Object abort(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestQuestAbort", frame, in -> new AbandonQuest(in.readIntLE()));
    }

    public static Object pressMark(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestTutorialQuestionMark", frame, in -> new PressTutorialMark(in.readIntLE()));
    }

    public static Object reportEvent(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestTutorialClientEvent", frame, in -> new ReportTutorialEvent(in.readIntLE()));
    }
}
