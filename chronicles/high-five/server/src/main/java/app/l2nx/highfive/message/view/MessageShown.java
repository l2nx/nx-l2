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

    /** Each step adds the next parameter. */
    public static class MessageShownBuilder {
        public MessageShownBuilder text(String text) {
            return param(new MessageParam.Text(text));
        }

        public MessageShownBuilder number(long number) {
            return param(new MessageParam.Numeric(number));
        }

        public MessageShownBuilder player(String name) {
            return param(new MessageParam.PlayerName(name));
        }

        public MessageShownBuilder npc(int templateId) {
            return param(new MessageParam.NpcTemplate(templateId));
        }

        public MessageShownBuilder item(int templateId) {
            return param(new MessageParam.ItemTemplate(templateId));
        }

        public MessageShownBuilder skill(int id, int level) {
            return param(new MessageParam.Skill(id, level));
        }

        public MessageShownBuilder residence(int id) {
            return param(new MessageParam.Residence(id));
        }

        public MessageShownBuilder instance(int templateId) {
            return param(new MessageParam.Instance(templateId));
        }

        public MessageShownBuilder place(int x, int y, int z) {
            return param(new MessageParam.Place(x, y, z));
        }

        public MessageShownBuilder element(int id) {
            return param(new MessageParam.Element(id));
        }

        public MessageShownBuilder clientString(int id) {
            return param(new MessageParam.ClientString(id));
        }
    }
}
