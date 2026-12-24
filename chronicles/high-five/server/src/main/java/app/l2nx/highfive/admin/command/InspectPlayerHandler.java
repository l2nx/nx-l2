/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.admin.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.admin.command.InspectPlayer.Subject;
import app.l2nx.highfive.character.view.CharacterInspected;
import app.l2nx.highfive.clan.ClanWindows;
import app.l2nx.highfive.clan.view.ClanInspected;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.henna.Hennas;
import app.l2nx.highfive.henna.view.HennasInspected;
import app.l2nx.highfive.item.view.InventoryInspected;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.quest.view.QuestsInspected;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.skill.view.SkillsInspected;
import app.l2nx.highfive.skill.view.SkillsShown.ShownSkill;
import app.l2nx.highfive.warehouse.view.WarehouseInspected;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
class InspectPlayerHandler implements ContextCommandHandler<Player, InspectPlayer> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, InspectPlayer command) {
        if (!player.isGM() || !player.getAccessLevel().allowAltG()) {
            return;
        }
        final Player inspected = World.getPlayer(command.name());
        if (inspected != null) {
            inspect(player, inspected, command.subject());
        } else if (command.subject() == Subject.WAREHOUSE) {
            final Clan clan = ClanTable.getInstance().getClanByName(command.name());
            if (clan != null) {
                player.tell(WarehouseInspected.of(clan.getLeaderName(), clan.getWarehouse()));
            }
        }
    }

    private static void inspect(Player player, Player inspected, Subject subject) {
        switch (subject) {
            case STATE -> {
                player.tell(CharacterInspected.of(inspected));
                showHennas(player, inspected);
            }
            case CLAN -> {
                if (inspected.getClan() != null) {
                    player.tell(new ClanInspected(inspected.getName(), ClanWindows.windowOf(inspected.getClan())));
                }
            }
            case SKILLS -> player.tell(new SkillsInspected(inspected.getName(), skillsOf(inspected)));
            case QUESTS -> player.tell(new QuestsInspected(inspected.getName(), QuestLog.entriesOf(inspected)));
            case INVENTORY -> {
                player.tell(InventoryInspected.of(inspected));
                showHennas(player, inspected);
            }
            case WAREHOUSE -> player.tell(WarehouseInspected.of(inspected.getName(), inspected.getWarehouse()));
        }
    }

    private static void showHennas(Player player, Player inspected) {
        player.tell(new HennasInspected(Hennas.getInstance().shown(inspected)));
    }

    private static List<ShownSkill> skillsOf(Player inspected) {
        final Clan clan = inspected.getClan();
        final boolean clanSkillsOff = (clan != null) && (clan.getReputationScore() < 0);
        return inspected.getAllSkills().stream()
                .map(skill -> ShownSkill.builder()
                        .id(skill.getDisplayId())
                        .level(skill.getDisplayLevel())
                        .passive(skill.isPassive())
                        .disabled(clanSkillsOff && skill.isClanSkill())
                        .enchantable(SkillData.getInstance().isEnchantable(skill.getDisplayId()))
                        .build())
                .toList();
    }
}
