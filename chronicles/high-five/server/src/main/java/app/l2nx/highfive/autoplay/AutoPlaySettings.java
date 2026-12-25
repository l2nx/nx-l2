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
package app.l2nx.highfive.autoplay;

import app.l2nx.highfive.autoplay.repository.AutoPlaySettingsTable;
import app.l2nx.highfive.autoplay.repository.AutoUseTable;
import app.l2nx.highfive.autoplay.repository.CharacterAutoPlaySettings;
import app.l2nx.highfive.autoplay.repository.CharacterAutoUse;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.AutoPlaySettingsHolder;
import app.l2nx.highfive.entity.actor.holders.player.AutoUseSettingsHolder;
import app.l2nx.highfive.taskmanagers.AutoPlayTaskManager;
import app.l2nx.highfive.taskmanagers.AutoUseTaskManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** What a player has chosen for auto play comes into the game with the character. */
@Component
@RequiredArgsConstructor
public class AutoPlaySettings implements PlayerLifecycle {
    private static final ComponentKey<HuntLeft> HUNT_LEFT = ComponentKey.of(HuntLeft.class);

    private final AutoUseTable uses;
    private final AutoPlaySettingsTable settings;

    @Override
    public void loaded(Player player, SavedRows saved) {
        final AutoUseSettingsHolder used = AutoPlayChoices.useOf(player);
        for (CharacterAutoUse use : saved.of(uses)) {
            final int id = use.id().targetId();
            switch (use.id().kind()) {
                case ACTION -> used.addAutoAction(id);
                case BUFF -> used.addAutoBuff(id);
                case SKILL -> used.addAutoSkill(id);
                case SUPPLY_ITEM -> used.addAutoSupplyItem(id);
                case POTION_ITEM -> used.setAutoPotionItem(id);
            }
        }
        for (CharacterAutoPlaySettings row : saved.of(settings)) {
            final AutoPlaySettingsHolder held = AutoPlayChoices.huntOf(player);
            held.setPickup(row.pickUp());
            held.setNextTargetMode(row.nextTargetMode());
            held.setShortRange(row.shortRange());
            held.setRespectfulHunting(row.respectfulHunting());
            held.setAutoPotionPercent(row.potionPercent());
            if (row.active()) {
                HUNT_LEFT.attach(player, new HuntLeft());
            }
        }
    }

    @Override
    public void entered(Player player) {
        final boolean leftAHunt = HUNT_LEFT.get(player) != null;
        HUNT_LEFT.detach(player);
        if (leftAHunt
                && GameSettings.AUTO_HUNT.get().enabled()
                && GameSettings.AUTO_HUNT.get().resumes()) {
            AutoPlayTaskManager.getInstance().startAutoPlay(player);
            AutoUseTaskManager.getInstance().startAutoUseTask(player);
        }
    }

    /** The player hunted when the character was saved last; until it enters the world. */
    private record HuntLeft() {}
}
