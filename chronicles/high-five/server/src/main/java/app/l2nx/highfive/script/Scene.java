/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.Movies;
import app.l2nx.highfive.message.view.CameraMoved;
import app.l2nx.highfive.message.view.EarthquakeFelt;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/** Sounds and pictures for everybody of an audience. */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class Scene {
    private static final int PARTY = 9;

    private final Supplier<Collection<Player>> audience;

    /** Where the camera stands, see {@link CameraMoved}. */
    @Builder(toBuilder = true)
    public record Shot(int distance, int yaw, int pitch, Duration travel, Duration stay) {}

    public void sound(String file) {
        show(new SoundPlayed(file));
    }

    public void camera(Npc target, Shot shot) {
        show(CameraMoved.builder()
                .target(target.getObjectId())
                .distance(shot.distance())
                .yaw(shot.yaw())
                .pitch(shot.pitch())
                .travel(shot.travel())
                .stay(shot.stay())
                .build());
    }

    /**
     * Of the client itself; whoever sees it can do nothing until its end. For up to a party it has begun when this returns, for more it
     * starts in turns, and some moments later while another crowd moves.
     */
    public void movie(Movie movie) {
        final List<Player> viewers = List.copyOf(audience.get());
        if (viewers.size() <= PARTY) {
            viewers.forEach(viewer -> Movies.play(viewer, movie));
        } else {
            viewers.forEach(viewer -> MassWork.run(Kind.CROWD, viewer, () -> Movies.play(viewer, movie)));
        }
    }

    public void camera(CameraMoved picture) {
        show(picture);
    }

    public void gesture(Npc npc, int gesture) {
        show(GestureShown.builder().handle(npc.getObjectId()).gesture(gesture).build());
    }

    public void screenLine(NpcStringId line, Duration duration, String... parameters) {
        show(ScreenLineShown.of(line, duration, parameters));
    }

    public void earthquake(Location center, int intensity, Duration duration) {
        show(EarthquakeFelt.builder()
                .x(center.getX())
                .y(center.getY())
                .z(center.getZ())
                .intensity(intensity)
                .duration(duration)
                .build());
    }

    private void show(ViewEvent event) {
        Audience.emit(event, send -> audience.get().forEach(player -> send.accept(player.getPort())));
    }
}
