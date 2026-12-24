/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.TextKey;
import app.l2nx.highfive.message.view.ParamSteps;
import java.time.Duration;
import java.util.List;
import lombok.Builder;
import lombok.Singular;

/** A text of the server's own on the screen, in the language of the one who reads it. */
@Builder(toBuilder = true)
public record ScreenTextShown(
        TextKey key,
        @Singular List<MessageParam> params,
        Duration duration,
        ScreenLineShown.Position position,
        boolean fade,
        boolean effect)
        implements ViewEvent {
    public ScreenTextShown {
        params = List.copyOf(params);
    }

    public static ScreenTextShown of(TextKey key, Duration duration) {
        return builder(key, duration).build();
    }

    /** In the upper middle unless told otherwise. */
    public static ScreenTextShownBuilder builder(TextKey key, Duration duration) {
        return new ScreenTextShownBuilder().key(key).duration(duration).position(ScreenLineShown.Position.TOP_CENTER);
    }

    /** The line it is once it has words. */
    public ScreenLineShown line(String text) {
        final ScreenLineShown line = ScreenLineShown.of(text, duration).at(position);
        final ScreenLineShown faded = fade ? line.fading() : line;
        return effect ? faded.withEffect() : faded;
    }

    public static class ScreenTextShownBuilder implements ParamSteps<ScreenTextShownBuilder> {}
}
