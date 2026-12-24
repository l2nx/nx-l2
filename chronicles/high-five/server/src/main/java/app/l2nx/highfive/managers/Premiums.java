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
package app.l2nx.highfive.managers;

import app.l2nx.highfive.config.custom.PremiumSystemConfig;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.repository.character.model.CharacterPremium;
import java.time.Instant;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** Whose premium runs now, of the account or their own, and when their own ends. */
public final class Premiums {
    private static final ComponentKey<Running> RUNNING = ComponentKey.of(Running.class);
    private static final ComponentKey<Own> OWN = ComponentKey.of(Own.class);

    private Premiums() {}

    private record Running() {}

    private record Own(Instant endsAt) {}

    public static boolean isOn(Player player) {
        return PremiumSystemConfig.PREMIUM_SYSTEM_ENABLED && (RUNNING.get(player) != null);
    }

    static void begin(Player player) {
        RUNNING.attach(player, new Running());
    }

    static void end(Player player) {
        RUNNING.detach(player);
    }

    /** @return {@code null} without a premium of their own */
    static @Nullable Instant endOf(Player player) {
        final Own own = OWN.get(player);
        return own == null ? null : own.endsAt();
    }

    /** @param endsAt {@code null} for none */
    public static void setEnd(Player player, @Nullable Instant endsAt) {
        if (endsAt == null) {
            OWN.detach(player);
        } else {
            OWN.attach(player, new Own(endsAt));
        }
    }

    public static Optional<CharacterPremium> rowOf(Player player) {
        return Optional.ofNullable(endOf(player)).map(endsAt -> new CharacterPremium(player.getCharacterId(), endsAt));
    }
}
