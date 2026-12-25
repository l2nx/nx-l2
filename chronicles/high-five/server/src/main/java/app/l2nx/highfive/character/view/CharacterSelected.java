/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.character.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.Kills;
import lombok.Builder;

@Builder(toBuilder = true)
public record CharacterSelected(
        String name,
        int playerHandle,
        String title,
        int playOk1,
        int clanId,
        boolean female,
        Race race,
        int classId,
        int x,
        int y,
        int z,
        double currentHp,
        double currentMp,
        long sp,
        long exp,
        int level,
        int karma,
        int pkKills,
        int intelligence,
        int strength,
        int constitution,
        int mentality,
        int dexterity,
        int wit,
        int gameMinute)
        implements ViewEvent {
    public static CharacterSelected of(Player player, int playOk1, int gameMinute) {
        return builder()
                .name(player.getName())
                .playerHandle(player.getObjectId())
                .title(player.getTitle())
                .playOk1(playOk1)
                .clanId(player.getClanId())
                .female(player.getAppearance().isFemale())
                .race(player.getRace())
                .classId(player.getPlayerClass().getId())
                .x(player.getX())
                .y(player.getY())
                .z(player.getZ())
                .currentHp(player.getCurrentHp())
                .currentMp(player.getCurrentMp())
                .sp(player.getSp())
                .exp(player.getExp())
                .level(player.getLevel())
                .karma(Karma.of(player))
                .pkKills(Kills.murders(player))
                .intelligence(player.getINT())
                .strength(player.getSTR())
                .constitution(player.getCON())
                .mentality(player.getMEN())
                .dexterity(player.getDEX())
                .wit(player.getWIT())
                .gameMinute(gameMinute)
                .build();
    }
}
