/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.character.view.StartingClassesShown;
import app.l2nx.highfive.data.xml.PlayerTemplateData;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.actor.templates.PlayerTemplate;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.session.GameContexts;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
class ListStartingClassesHandler implements ContextCommandHandler<GameClient, ListStartingClasses> {
    private static final List<PlayerClass> STARTING_CLASSES = List.of(
            PlayerClass.FIGHTER,
            PlayerClass.MAGE,
            PlayerClass.ELVEN_FIGHTER,
            PlayerClass.ELVEN_MAGE,
            PlayerClass.DARK_FIGHTER,
            PlayerClass.DARK_MAGE,
            PlayerClass.ORC_FIGHTER,
            PlayerClass.ORC_MAGE,
            PlayerClass.DWARVEN_FIGHTER,
            PlayerClass.MALE_SOLDIER,
            PlayerClass.FEMALE_SOLDIER);

    @Override
    public ContextResolver<GameClient> context() {
        return GameContexts.LOBBY;
    }

    @Override
    public void handle(GameClient client, ListStartingClasses command) {
        client.port()
                .emit(new StartingClassesShown(STARTING_CLASSES.stream()
                        .map(playerClass ->
                                startingClass(PlayerTemplateData.getInstance().getTemplate(playerClass)))
                        .toList()));
    }

    private static StartingClassesShown.StartingClass startingClass(PlayerTemplate template) {
        return StartingClassesShown.StartingClass.builder()
                .race(template.getRace())
                .classId(template.getPlayerClass().getId())
                .strength(template.getBaseSTR())
                .dexterity(template.getBaseDEX())
                .constitution(template.getBaseCON())
                .intelligence(template.getBaseINT())
                .wit(template.getBaseWIT())
                .mentality(template.getBaseMEN())
                .build();
    }
}
