/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.logging.RateLimitedLog;
import app.l2nx.protocol.game.p267.serverpackets.SSystemMsg;
import app.l2nx.protocol.game.p267.serverpackets.SystemMessageParam;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public final class MessageShownMapper implements SharedMapper<MessageShown> {
    private static final int NPC_ID_OFFSET = 1_000_000;
    private static final RateLimitedLog RATE = RateLimitedLog.everyTenSeconds();

    private final NpcData npcs;
    private final SkillData skills;
    private final ItemData items;

    @Override
    public Class<MessageShown> eventType() {
        return MessageShown.class;
    }

    @Override
    public SSystemMsg map(MessageShown event) {
        final List<SystemMessageParam> params = new ArrayList<>(event.params().size());
        for (int i = 0; i < event.params().size(); i++) {
            final MessageParam param = event.params().get(i);
            if ((param instanceof MessageParam.Numeric(long number)) && !P267Messages.isLong(event.key(), i)) {
                params.add(new SystemMessageParam.IntNumber(Math.toIntExact(number)));
            } else {
                params.add(param(param));
            }
        }
        return new SSystemMsg(P267Messages.id(event.key()), params);
    }

    private SystemMessageParam param(MessageParam param) {
        return switch (param) {
            case MessageParam.Text text -> new SystemMessageParam.Text(text.value());
            case MessageParam.Numeric number -> new SystemMessageParam.LongNumber(number.value());
            case MessageParam.PlayerName name -> new SystemMessageParam.PlayerName(name.name());
            case MessageParam.NpcTemplate npc -> npcName(npc.templateId());
            case MessageParam.ItemTemplate item -> itemName(item.templateId());
            case MessageParam.Skill skill -> skillName(skill);
            case MessageParam.Residence residence -> new SystemMessageParam.CastleName(residence.id());
            case MessageParam.Instance instance -> new SystemMessageParam.InstanceName(instance.templateId());
            case MessageParam.Place place ->
                SystemMessageParam.ZoneName.builder()
                        .x(place.x())
                        .y(place.y())
                        .z(place.z())
                        .build();
            case MessageParam.Element element -> new SystemMessageParam.ElementName(element.id());
            case MessageParam.ClientString string -> new SystemMessageParam.SystemString(string.id());
            case MessageParam.OwnText own ->
                throw new IllegalArgumentException("A message of the client has no place for " + own.key());
        };
    }

    // A thing without a template goes out by its id all the same: the client names it from its own data.
    private SystemMessageParam npcName(int id) {
        final NpcTemplate template = npcs.getTemplate(id);
        if (template == null) {
            if (RATE.tryAcquire("unknown-npc")) {
                log.warn("No NPC template {} for a system message, sent as a bare NPC id", id);
            }
        } else if (template.isUsingServerSideName()) {
            return new SystemMessageParam.Text(template.getName());
        }
        return new SystemMessageParam.NpcName(NPC_ID_OFFSET + id);
    }

    private SystemMessageParam itemName(int id) {
        final ItemTemplate template = items.getTemplate(id);
        if (template == null) {
            if (RATE.tryAcquire("unknown-item")) {
                log.warn("No item template {} for a system message, sent as a bare item id", id);
            }
        } else if (template.getDisplayId() != id) {
            return new SystemMessageParam.Text(template.getName());
        }
        return new SystemMessageParam.ItemName(id);
    }

    // SkillData logs an unknown skill itself.
    private SystemMessageParam skillName(MessageParam.Skill param) {
        final Skill skill = skills.getSkill(param.id(), param.level());
        if ((skill != null) && (skill.getId() != skill.getDisplayId())) {
            return new SystemMessageParam.Text(skill.getName());
        }
        // The highest level there is may stand for the one asked for.
        return SystemMessageParam.SkillName.builder()
                .id(param.id())
                .level(skill == null ? param.level() : skill.getLevel())
                .build();
    }
}
