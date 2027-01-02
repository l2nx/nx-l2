/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.boot.integration.recording;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.withSettings;

import app.l2nx.engine.core.session.Session;
import app.l2nx.engine.core.session.SessionState;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.chat.view.NpcSpoke;
import app.l2nx.highfive.html.view.HtmlDialogShown;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.quest.view.QuestLogShown;
import app.l2nx.highfive.quest.view.QuestMarked;
import app.l2nx.network.channel.outbound.OutboundQueue;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.protocol.codec.crypt.GameFrameCipher;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** A client without a network: it keeps the pages, messages, sounds and what it is told of the quest log, and drops everything else. */
final class RecordingClient extends GameClient {
    private final List<HtmlDialogShown> pages = new ArrayList<>();
    private final SortedMap<String, Integer> messages = new TreeMap<>();
    private final List<String> questLog = new ArrayList<>();
    private final ClientPort port = new ClientPort() {
        @Override
        public void emit(ViewEvent event) {
            switch (event) {
                case HtmlDialogShown page -> pages.add(page);
                case MessageShown message -> messages.merge(message.key() + " " + message.params(), 1, Integer::sum);
                case SoundPlayed sound -> messages.merge("sound " + sound.file(), 1, Integer::sum);
                case NpcSpoke speech -> messages.merge("says " + textOf(speech.line()), 1, Integer::sum);
                case QuestLogShown log -> questLog.add(textOf(log));
                case QuestMarked mark -> questLog.add("quest mark " + mark.questId() + " step " + mark.step());
                default -> {}
            }
        }

        @Override
        public void emitAndClose(ViewEvent event) {
            emit(event);
        }
    };

    RecordingClient() {
        super(withoutNetwork());
        // The server holds the session of whoever it sends away.
        connection().bind(mock(Session.class, withSettings().stubOnly()), this);
    }

    private static String textOf(NpcLine line) {
        return switch (line) {
            case NpcLine.Text text -> text.text();
            case NpcLine.Localized localized -> localized.string().name() + " " + localized.parameters();
        };
    }

    private static String textOf(QuestLogShown log) {
        return "quest log "
                + log.quests().stream()
                        .map(quest -> quest.questId() + " step " + quest.step() + " mask " + quest.stepsDoneMask())
                        .collect(Collectors.joining(", ", "[", "]"));
    }

    static GameConnection withoutNetwork() {
        final EmbeddedChannel channel = new EmbeddedChannel();
        final GameFrameCipher cipher = GameFrameCipher.server();
        final NetworkProperties properties = NetworkProperties.defaults();
        final NetworkMetrics metrics = NetworkMetrics.noop();
        final OutboundQueue outbound = new OutboundQueue(cipher, properties, metrics);
        return new GameConnection(channel, cipher, outbound, metrics, properties);
    }

    @Override
    public ClientPort port() {
        return port;
    }

    @Override
    public SessionState getConnectionState() {
        return SessionState.AUTHED;
    }

    List<HtmlDialogShown> takePages() {
        final List<HtmlDialogShown> shown = List.copyOf(pages);
        pages.clear();
        return shown;
    }

    /** The messages and sounds and how often each came: a hunt repeats the same one for every trophy. */
    SortedMap<String, Integer> takeMessages() {
        final SortedMap<String, Integer> told = new TreeMap<>(messages);
        messages.clear();
        return told;
    }

    /** The lists and marks of the quest log in the order they came. */
    List<String> takeQuestLog() {
        final List<String> told = List.copyOf(questLog);
        questLog.clear();
        return told;
    }
}
