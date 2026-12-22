/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.DialogAction.TalkToScript;
import app.l2nx.highfive.html.DialogActionHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class TalkToScriptHandler implements DialogActionHandler<TalkToScript> {
    private final QuestWindow window;

    @Override
    public Class<TalkToScript> actionType() {
        return TalkToScript.class;
    }

    @Override
    public void follow(Player player, Npc npc, TalkToScript action, String input) {
        window.talk(player, npc, action.script());
    }
}
