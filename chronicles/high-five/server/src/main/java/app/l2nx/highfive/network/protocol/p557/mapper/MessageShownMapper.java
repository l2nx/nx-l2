/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.protocol.p557.P557SkillLevel;
import app.l2nx.protocol.game.p557.serverpackets.SSystemMsg;
import app.l2nx.protocol.game.p557.serverpackets.SystemMessageParam;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public final class MessageShownMapper implements OutboundMapper<MessageShown> {
    private static final int NPC_ID_OFFSET = 1_000_000;

    private final SkillData skills;

    @Override
    public Class<MessageShown> eventType() {
        return MessageShown.class;
    }

    @Override
    public Object map(MessageShown event) {
        return new SSystemMsg(
                P557Messages.id(event.key()),
                event.params().stream().map(this::param).toList());
    }

    private SystemMessageParam param(MessageParam param) {
        return switch (param) {
            case MessageParam.Text text -> new SystemMessageParam.Text(text.value());
            case MessageParam.Numeric number -> new SystemMessageParam.LongNumber(number.value());
            case MessageParam.PlayerName name -> new SystemMessageParam.PlayerName(name.name());
            case MessageParam.NpcTemplate npc -> new SystemMessageParam.NpcName(NPC_ID_OFFSET + npc.templateId());
            case MessageParam.ItemTemplate item -> new SystemMessageParam.ItemName(item.templateId());
            case MessageParam.Skill skill -> skillName(skill);
        };
    }

    private SystemMessageParam skillName(MessageParam.Skill skill) {
        final P557SkillLevel level = P557SkillLevel.of(skill.id(), skill.level(), skills);
        return SystemMessageParam.SkillName.builder()
                .id(skill.id())
                .level(level.level())
                .subLevel(level.subLevel())
                .build();
    }
}
