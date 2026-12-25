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
package app.l2nx.highfive.scripts.events.GiftOfVitality;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.event.Events;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.message.MessageParam.Skill;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Messages;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.casting.Casting;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * @author Gnacik, Adry_85
 */
@RequiredArgsConstructor
public final class GiftOfVitality implements Script {
    private static final int STEVE_SHYAGEL = 4306;

    private static final SkillHolder GIFT_OF_VITALITY = new SkillHolder(23179, 1);
    private static final SkillHolder JOY_OF_VITALITY = new SkillHolder(23180, 1);
    private static final Duration UNTIL_THE_NEXT_GIFT = Duration.ofHours(5);
    private static final CharacterValue GIFT_AGAIN_AT = CharacterValue.named("GiftOfVitality", "againAt");

    private static final int LOWEST_LEVEL_FOR_MEMORIES = 76;

    private static final SkillHolder WIND_WALK = new SkillHolder(5627, 1);
    private static final SkillHolder SHIELD = new SkillHolder(5628, 1);
    private static final SkillHolder BLESS_THE_BODY = new SkillHolder(5629, 1);
    private static final SkillHolder VAMPIRIC_RAGE = new SkillHolder(5630, 1);
    private static final SkillHolder REGENERATION = new SkillHolder(5631, 1);
    private static final SkillHolder HASTE = new SkillHolder(5632, 1);
    private static final SkillHolder BLESS_THE_SOUL = new SkillHolder(5633, 1);
    private static final SkillHolder ACUMEN = new SkillHolder(5634, 1);
    private static final SkillHolder CONCENTRATION = new SkillHolder(5635, 1);
    private static final SkillHolder EMPOWER = new SkillHolder(5636, 1);
    private static final SkillHolder MAGIC_BARRIER = new SkillHolder(5637, 1);

    private static final List<SkillHolder> FOR_FIGHTERS =
            List.of(WIND_WALK, SHIELD, MAGIC_BARRIER, BLESS_THE_BODY, VAMPIRIC_RAGE, REGENERATION, HASTE);
    private static final List<SkillHolder> FOR_MAGES =
            List.of(WIND_WALK, SHIELD, MAGIC_BARRIER, BLESS_THE_SOUL, ACUMEN, CONCENTRATION, EMPOWER);
    private static final List<SkillHolder> FOR_SERVITORS = List.of(
            WIND_WALK,
            SHIELD,
            MAGIC_BARRIER,
            BLESS_THE_BODY,
            BLESS_THE_SOUL,
            VAMPIRIC_RAGE,
            ACUMEN,
            REGENERATION,
            CONCENTRATION,
            HASTE,
            EMPOWER);

    private final Events events;
    private final Casting casting;
    private final Messages messages;

    @Override
    public void register(ScriptRegistration on) {
        events.define(on)
                .npc(STEVE_SHYAGEL)
                .firstTalk("4306.htm")
                .pages("4306.htm", "4306-02.htm", "4306-03.htm", "4306-04.htm", "4306-05.htm")
                .link("vitality", this::giveVitality)
                .link("memories_player", this::blessThePlayer)
                .link("memories_summon", this::blessTheServitor);
    }

    private void giveVitality(Click click) {
        final Player player = click.player();
        final long now = ClockBridge.wallMillis();
        final Duration left = Duration.ofMillis(GIFT_AGAIN_AT.of(player) - now);
        if (left.isPositive()) {
            messages.showPause(
                    player, new Skill(GIFT_OF_VITALITY.getSkillId(), GIFT_OF_VITALITY.getSkillLevel()), left);
            click.open("4306-notime.htm");
            return;
        }

        casting.castThemselves(player, GIFT_OF_VITALITY);
        casting.castThemselvesBeside(player, JOY_OF_VITALITY);
        GIFT_AGAIN_AT.set(player, now + UNTIL_THE_NEXT_GIFT.toMillis());
        click.open("4306-okvitality.htm");
    }

    private void blessThePlayer(Click click) {
        final Player player = click.player();
        if (player.getLevel() < LOWEST_LEVEL_FOR_MEMORIES) {
            click.open("4306-nolevel.htm");
        } else {
            bless(click, player, player.isMageClass() ? FOR_MAGES : FOR_FIGHTERS);
        }
    }

    private void blessTheServitor(Click click) {
        final Player player = click.player();
        if (player.getLevel() < LOWEST_LEVEL_FOR_MEMORIES) {
            click.open("4306-nolevel.htm");
        } else if (!player.hasServitor()) {
            click.open("4306-nosummon.htm");
        } else {
            bless(click, player.getSummon(), FOR_SERVITORS);
        }
    }

    private void bless(Click click, Creature blessed, List<SkillHolder> blessings) {
        blessings.forEach(blessing -> casting.cast(click.npc(), blessed, blessing));
        click.open("4306-okbuff.htm");
    }
}
