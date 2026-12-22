/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.config.custom.MultilingualSupportConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.logging.RateLimitedLog;
import app.l2nx.protocol.game.p267.serverpackets.GameServerPacket;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** Fills the legacy system message builder so its High Five parameter rules (NPC id offset, localisation) apply. */
@Slf4j
@Component
@RequiredArgsConstructor
public final class MessageShownMapper implements OutboundMapper<MessageShown> {
    private static final RateLimitedLog RATE = RateLimitedLog.everyTenSeconds();

    private final NpcData npcs;
    private final SkillData skills;
    private final ItemData items;

    @Override
    public Class<MessageShown> eventType() {
        return MessageShown.class;
    }

    @Override
    public boolean sharesFrames() {
        return !MultilingualSupportConfig.MULTILANG_ENABLE;
    }

    @Override
    public GameServerPacket map(MessageShown event, GameClient viewer) {
        return map(P267Messages.id(event.key()), event.params(), viewer);
    }

    public GameServerPacket map(SystemMessageId id, List<MessageParam> params, GameClient viewer) {
        final SystemMessage message = new SystemMessage(id);
        for (MessageParam param : params) {
            switch (param) {
                case MessageParam.Text text -> message.addString(text.value());
                case MessageParam.Numeric numeric -> message.addLong(numeric.value());
                case MessageParam.PlayerName name -> message.addPlayerName(name.name());
                case MessageParam.NpcTemplate npc -> addNpcName(message, npc.templateId());
                case MessageParam.ItemTemplate item ->
                    message.addItemName(item.templateId(), items.getTemplate(item.templateId()));
                case MessageParam.Skill skill -> addSkillName(message, skill);
            }
        }
        return message.toWire(viewer);
    }

    private void addNpcName(SystemMessage message, int templateId) {
        final NpcTemplate template = npcs.getTemplate(templateId);
        if (template != null) {
            message.addNpcName(template);
            return;
        }
        if (RATE.tryAcquire("unknown-npc")) {
            log.warn(
                    "No NPC template {} for SystemMessageId {}, sent as a bare NPC id",
                    templateId,
                    message.getSystemMessageId());
        }
        message.addNpcName(templateId);
    }

    // SkillData logs an unknown skill itself; the client still names it from its own data.
    private void addSkillName(SystemMessage message, MessageParam.Skill param) {
        final Skill skill = skills.getSkill(param.id(), param.level());
        if (skill != null) {
            message.addSkillName(skill);
        } else {
            message.addSkillName(param.id(), param.level());
        }
    }
}
