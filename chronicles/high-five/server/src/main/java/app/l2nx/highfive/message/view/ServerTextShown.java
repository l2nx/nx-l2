/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.TextKey;
import app.l2nx.highfive.replication.CrowdEvent;
import java.util.List;
import lombok.Builder;
import lombok.Singular;

/** A text of the server's own, in the language of the one who reads it. */
@Builder(toBuilder = true)
public record ServerTextShown(TextKey key, @Singular List<MessageParam> params) implements ViewEvent, CrowdEvent {
    public ServerTextShown {
        params = List.copyOf(params);
    }

    @Override
    public Kind crowdKind() {
        return Kind.OTHER;
    }

    public static ServerTextShown of(TextKey key) {
        return new ServerTextShown(key, List.of());
    }

    /** For a text whose parameters are added step by step. */
    public static ServerTextShownBuilder builder(TextKey key) {
        return new ServerTextShownBuilder().key(key);
    }

    public static class ServerTextShownBuilder implements ParamSteps<ServerTextShownBuilder> {}
}
