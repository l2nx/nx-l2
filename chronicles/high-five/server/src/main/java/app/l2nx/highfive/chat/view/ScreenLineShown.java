/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.chat.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.chat.NpcStringId;
import java.time.Duration;
import lombok.Builder;

/** @param effect the client underlines the appearing line with an effect, in the upper middle only */
@Builder(toBuilder = true)
public record ScreenLineShown(NpcLine line, Duration duration, Position position, boolean fade, boolean effect)
        implements ViewEvent {
    /** In the order of the client, which counts them from one. */
    public enum Position {
        TOP_LEFT,
        TOP_CENTER,
        TOP_RIGHT,
        MIDDLE_LEFT,
        MIDDLE_CENTER,
        MIDDLE_RIGHT,
        BOTTOM_CENTER,
        BOTTOM_RIGHT
    }

    /** In the upper middle, where the lines of NPCs are. */
    public static ScreenLineShown of(NpcLine line, Duration duration) {
        return new ScreenLineShown(line, duration, Position.TOP_CENTER, false, false);
    }

    public static ScreenLineShown of(NpcStringId string, Duration duration, String... parameters) {
        return of(NpcLine.localized(string, parameters), duration);
    }

    public static ScreenLineShown of(String text, Duration duration) {
        return of(new NpcLine.Text(text), duration);
    }

    public ScreenLineShown at(Position position) {
        return toBuilder().position(position).build();
    }

    public ScreenLineShown fading() {
        return toBuilder().fade(true).build();
    }

    public ScreenLineShown withEffect() {
        return toBuilder().effect(true).build();
    }
}
