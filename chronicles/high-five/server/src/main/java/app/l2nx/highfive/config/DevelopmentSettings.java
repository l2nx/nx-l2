/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * For whoever works on the server, never for one with players.
 *
 * @param logLoadTimes how long each part of the start has taken
 * @param withoutQuests no script is loaded, the sieges of clan halls among them
 * @param withoutSpawns no NPC appears
 */
@ConfigurationProperties("l2nx.development")
public record DevelopmentSettings(
        @DefaultValue("false") boolean logLoadTimes,
        @DefaultValue("false") boolean withoutQuests,
        @DefaultValue("false") boolean withoutSpawns,
        @DefaultValue("false") boolean logQuests,
        @DefaultValue("false") boolean logScripts,
        @DefaultValue Packets packets) {
    /**
     * @param logUnknown packets of the client that the server does not answer yet
     * @param notLogged class names left out, since they come all the time
     */
    public record Packets(
            @DefaultValue("false") boolean logClient,
            @DefaultValue("false") boolean logExtendedClient,
            @DefaultValue("false") boolean logServer,
            @DefaultValue("true") boolean logUnknown,

            @DefaultValue({
                "AbnormalStatusUpdate",
                "AcquireSkillList",
                "Attack",
                "AutoAttackStart",
                "AutoAttackStop",
                "DeleteObject",
                "ExAutoSoulShot",
                "ExPacket",
                "ExStorageMaxCount",
                "ExUserInfoAbnormalVisualEffect",
                "ExUserInfoEquipSlot",
                "NpcInfo",
                "NpcSay",
                "SkillCoolTime",
                "SocialAction",
                "StatusUpdate",
                "UserInfo",
                "ValidatePosition"
            })
            Set<String> notLogged) {}
}
