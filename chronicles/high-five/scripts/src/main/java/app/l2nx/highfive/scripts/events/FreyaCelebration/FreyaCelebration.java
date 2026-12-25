/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.events.FreyaCelebration;

import static app.l2nx.highfive.item.Items.adena;
import static app.l2nx.highfive.item.Items.item;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.event.Events;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam.ItemTemplate;
import app.l2nx.highfive.message.MessageParam.Numeric;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Messages;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.SkillSeen;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;

/**
 * @author Gnacik
 */
@RequiredArgsConstructor
public final class FreyaCelebration implements Script {
    private static final int FREYA = 13296;

    private static final int POTION = 15440;
    private static final Duration UNTIL_THE_NEXT_POTION = Duration.ofHours(20);
    private static final CharacterValue POTION_AGAIN_AT = CharacterValue.named("FreyaCelebration", "againAt");

    private static final int GIFT = 17138;
    /** Of the presents a player may throw at Freya. */
    private static final Set<Integer> PRESENTS = Set.of(9150, 9151, 9152, 9153, 9154, 9155, 9156);

    private static final int GIFT_PERCENT = 5;
    private static final int THANKS_OF_TEN = 2;

    private static final List<NpcStringId> THANKS = List.of(
            NpcStringId
                    .EVEN_THOUGH_YOU_BRING_SOMETHING_CALLED_A_GIFT_AMONG_YOUR_HUMANS_IT_WOULD_JUST_BE_PROBLEMATIC_FOR_ME,
            NpcStringId
                    .I_JUST_DON_T_KNOW_WHAT_EXPRESSION_I_SHOULD_HAVE_IT_APPEARED_ON_ME_ARE_HUMAN_S_EMOTIONS_LIKE_THIS_FEELING,
            NpcStringId.THE_FEELING_OF_THANKS_IS_JUST_TOO_MUCH_DISTANT_MEMORY_FOR_ME,
            NpcStringId.BUT_I_KIND_OF_MISS_IT_LIKE_I_HAD_FELT_THIS_FEELING_BEFORE,
            NpcStringId.I_AM_ICE_QUEEN_FREYA_THIS_FEELING_AND_EMOTION_ARE_NOTHING_BUT_A_PART_OF_MELISSA_A_MEMORIES);

    private final Events events;
    private final Items items;
    private final Messages messages;
    private final Speech speech;

    @Override
    public void register(ScriptRegistration on) {
        events.define(on)
                .npc(FREYA)
                .firstTalk("13296.htm")
                .link("give_potion", this::sellThePotion)
                .skillSeen(this::thank);
    }

    private void sellThePotion(Click click) {
        final Player player = click.player();
        final long now = ClockBridge.wallMillis();
        final Duration left = Duration.ofMillis(POTION_AGAIN_AT.of(player) - now);
        if (!left.isNegative()) {
            messages.showPause(player, new ItemTemplate(POTION), left);
            return;
        }

        switch (items.exchange(player, adena(1), item(POTION, 1))) {
            case DONE -> POTION_AGAIN_AT.set(player, now + UNTIL_THE_NEXT_POTION.toMillis());
            case NOT_ENOUGH ->
                messages.show(
                        player,
                        MessageKey.S2_UNIT_S_OF_THE_ITEM_S1_IS_ARE_REQUIRED,
                        new ItemTemplate(Inventory.ADENA_ID),
                        new Numeric(1));
            case REFUSED -> {
                // The player has read why.
            }
        }
    }

    private void thank(SkillSeen seen) {
        if (!seen.targets().contains(seen.npc())
                || !PRESENTS.contains(seen.skill().getId())) {
            return;
        }

        if (ClockBridge.random().nextInt(100) < GIFT_PERCENT) {
            speech.say(
                    seen.npc(),
                    NpcStringId
                            .DEAR_S1_THINK_OF_THIS_AS_MY_APPRECIATION_FOR_THE_GIFT_TAKE_THIS_WITH_YOU_THERE_S_NOTHING_STRANGE_ABOUT_IT_IT_S_JUST_A_BIT_OF_MY_CAPRICIOUSNESS,
                    seen.caster().getName());
            items.give(seen.caster(), GIFT, 1);
        } else if (ClockBridge.random().nextInt(10) < THANKS_OF_TEN) {
            speech.say(seen.npc(), THANKS.get(ClockBridge.random().nextInt(THANKS.size())));
        }
    }
}
