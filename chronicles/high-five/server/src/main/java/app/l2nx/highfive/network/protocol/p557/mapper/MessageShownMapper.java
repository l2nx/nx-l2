/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.data.xml.SendMessageLocalisationData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p557.P557SkillLevel;
import app.l2nx.protocol.game.p557.serverpackets.SSystemMsg;
import app.l2nx.protocol.game.p557.serverpackets.SystemMessageParam;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
final class MessageShownMapper {
    private static final int NPC_ID_OFFSET = 1_000_000;
    private static final int BLOCK_LIST_SIZE = 128;
    private static final int REELING_DAMAGE_PENALTY = 50;

    private final SkillData skills;

    SSystemMsg map(MessageShown event, GameClient viewer) {
        final int id = P557Messages.id(event.key());
        final String own = P557Messages.ownText(event.key());
        if (own != null) {
            return new SSystemMsg(id, List.of(new SystemMessageParam.Text(filled(own, event.params(), viewer))));
        }
        return new SSystemMsg(
                id,
                params(event.key(), event.params()).stream().map(this::param).toList());
    }

    /** Translated before it is filled: the translations are kept by the text with its placeholders. */
    private static String filled(String text, List<MessageParam> params, GameClient viewer) {
        String filled = SendMessageLocalisationData.getLocalisation(viewer == null ? null : viewer.getPlayer(), text);
        for (int i = 0; i < params.size(); i++) {
            filled = filled.replace("$s" + (i + 1), plain(params.get(i)));
        }
        return filled;
    }

    private static String plain(MessageParam param) {
        return switch (param) {
            case MessageParam.Text(String text) -> text;
            case MessageParam.PlayerName(String name) -> name;
            case MessageParam.Numeric(long number) -> Long.toString(number);
            default -> throw new IllegalArgumentException("No text of ours has a parameter like " + param);
        };
    }

    /** The parameters in the order and meaning of this client's text. */
    private static List<MessageParam> params(MessageKey key, List<MessageParam> params) {
        return switch (key) {
            // The item comes before its count.
            case S2_S3_HAVE_BEEN_CREATED_FOR_C1_AT_THE_PRICE_OF_S4_ADENA, C1_CREATED_S2_S3_AT_THE_PRICE_OF_S4_ADENA ->
                List.of(params.get(0), params.get(2), params.get(1), params.get(3));
            // Karma is a reputation below zero.
            case YOUR_KARMA_HAS_BEEN_CHANGED_TO_S1 ->
                params.stream().map(MessageShownMapper::negated).toList();
            case YOU_CAN_ONLY_ENTER_UP_TO_128_NAMES_IN_YOUR_BLOCK_LIST ->
                List.of(new MessageParam.Numeric(BLOCK_LIST_SIZE));
            case DUE_TO_YOUR_REELING_AND_OR_PUMPING_SKILL_BEING_THREE_OR_MORE_LEVELS_HIGHER_THAN_YOUR_FISHING_SKILL_A_50_DAMAGE_PENALTY_WILL_BE_APPLIED ->
                List.of(new MessageParam.Numeric(REELING_DAMAGE_PENALTY));
            default -> params;
        };
    }

    private static MessageParam negated(MessageParam param) {
        return param instanceof MessageParam.Numeric(long number) ? new MessageParam.Numeric(-number) : param;
    }

    private SystemMessageParam param(MessageParam param) {
        return switch (param) {
            case MessageParam.Text text -> new SystemMessageParam.Text(text.value());
            case MessageParam.Numeric number -> new SystemMessageParam.LongNumber(number.value());
            case MessageParam.PlayerName name -> new SystemMessageParam.PlayerName(name.name());
            case MessageParam.NpcTemplate npc -> new SystemMessageParam.NpcName(NPC_ID_OFFSET + npc.templateId());
            case MessageParam.ItemTemplate item -> new SystemMessageParam.ItemName(item.templateId());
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
