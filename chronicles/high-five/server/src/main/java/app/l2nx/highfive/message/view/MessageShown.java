/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.replication.CrowdEvent;
import java.util.List;
import lombok.Builder;
import lombok.Singular;

/** @param params in the order of the parameters in the High Five text */
@Builder(toBuilder = true)
public record MessageShown(MessageKey key, @Singular List<MessageParam> params) implements ViewEvent, CrowdEvent {
    public MessageShown {
        params = List.copyOf(params);
    }

    @Override
    public Kind crowdKind() {
        return Kind.OTHER;
    }

    public static MessageShown of(MessageKey key, MessageParam... params) {
        return new MessageShown(key, List.of(params));
    }

    /** For a message whose parameters are added step by step. */
    public static MessageShownBuilder builder(MessageKey key) {
        return new MessageShownBuilder().key(key);
    }

    public static class MessageShownBuilder implements ParamSteps<MessageShownBuilder> {}
}
