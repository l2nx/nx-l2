/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.protocol.game.p557.serverpackets.SSystemMsg;
import app.l2nx.protocol.game.p557.serverpackets.SystemMessageParam;
import org.springframework.stereotype.Component;

@Component
public final class MessageShownMapper implements OutboundMapper<MessageShown> {
    private static final int NPC_ID_OFFSET = 1_000_000;

    @Override
    public Class<MessageShown> eventType() {
        return MessageShown.class;
    }

    @Override
    public Object map(MessageShown event) {
        return new SSystemMsg(
                P557Messages.id(event.key()),
                event.params().stream().map(MessageShownMapper::param).toList());
    }

    private static SystemMessageParam param(MessageParam param) {
        return switch (param) {
            case MessageParam.Text text -> new SystemMessageParam.Text(text.value());
            case MessageParam.Numeric number -> new SystemMessageParam.LongNumber(number.value());
            case MessageParam.PlayerName name -> new SystemMessageParam.PlayerName(name.name());
            case MessageParam.NpcTemplate npc -> new SystemMessageParam.NpcName(NPC_ID_OFFSET + npc.templateId());
            case MessageParam.ItemTemplate item -> new SystemMessageParam.ItemName(item.templateId());
            // TODO: enchanted levels need the sub-level of this client (#28).
            case MessageParam.Skill skill ->
                SystemMessageParam.SkillName.builder()
                        .id(skill.id())
                        .level(skill.level())
                        .build();
        };
    }
}
