/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.ai.bosses.Frintezza;

import java.util.List;
import lombok.Builder;

/** What the camera shows in the three scenes of the Last Imperial Tomb. */
final class TombFilm {
    /** Whom the camera looks at. */
    enum Actor {
        FRINTEZZA,
        /** Dolls nobody sees, for a camera that looks at a place. */
        DOLL_BEFORE_FRINTEZZA,
        DOLL_ABOVE_THE_HALL,
        DOLL_WHERE_SCARLET_COMES,
        SCARLET
    }

    /**
     * @param atMillis since the beginning of the scene
     * @param fromHerFace whether the yaw is counted from where Scarlet looked before her change
     */
    @Builder(toBuilder = true)
    record Picture(
            int atMillis,
            Actor actor,
            int distance,
            int yaw,
            int pitch,
            int travelMillis,
            int stayMillis,
            boolean fromHerFace) {}

    static final List<Picture> OPENING = List.of(
            shot(20_000, Actor.DOLL_ABOVE_THE_HALL, 0, 75, 89, 0, 100),
            shot(20_000, Actor.DOLL_ABOVE_THE_HALL, 300, 90, 10, 6_500, 7_000),
            shot(26_500, Actor.DOLL_BEFORE_FRINTEZZA, 1_800, 90, 8, 6_500, 7_000),
            shot(27_400, Actor.DOLL_BEFORE_FRINTEZZA, 140, 90, 10, 2_500, 4_500),
            shot(31_400, Actor.FRINTEZZA, 40, 75, 10, 0, 1_000),
            shot(31_400, Actor.FRINTEZZA, 40, 75, 10, 0, 12_000),
            shot(43_150, Actor.FRINTEZZA, 240, 90, 0, 0, 1_000),
            shot(43_150, Actor.FRINTEZZA, 240, 90, 25, 5_500, 10_000),
            shot(47_650, Actor.FRINTEZZA, 100, 195, 35, 0, 10_000),
            shot(48_350, Actor.FRINTEZZA, 100, 195, 35, 0, 10_000),
            shot(49_650, Actor.FRINTEZZA, 120, 180, 45, 1_500, 10_000),
            shot(51_150, Actor.FRINTEZZA, 520, 135, 45, 8_000, 10_000),
            shot(58_650, Actor.FRINTEZZA, 1_500, 110, 25, 10_000, 13_000),
            shot(68_150, Actor.DOLL_ABOVE_THE_HALL, 930, 160, 10, 0, 1_000),
            shot(68_150, Actor.DOLL_ABOVE_THE_HALL, 1_000, 180, 0, 0, 10_000),
            shot(73_150, Actor.DOLL_WHERE_SCARLET_COMES, 800, 180, 10, 1_000, 10_000),
            shot(75_250, Actor.SCARLET, 300, 60, 8, 0, 10_000),
            shot(77_250, Actor.SCARLET, 500, 90, 10, 3_000, 5_000));

    static final List<Picture> CHANGE = List.of(
            shot(2_000, Actor.FRINTEZZA, 250, 120, 15, 0, 1_000),
            shot(2_000, Actor.FRINTEZZA, 250, 120, 15, 0, 10_000),
            shot(9_000, Actor.FRINTEZZA, 500, 70, 15, 3_000, 10_000),
            shot(12_000, Actor.FRINTEZZA, 2_500, 90, 12, 6_000, 10_000),
            ofHerFace(15_000, 250, 0, 12, 0, 1_000),
            ofHerFace(15_000, 250, 0, 12, 0, 10_000),
            ofHerFace(15_500, 450, 0, 14, 8_000, 8_000),
            ofHerFace(22_700, 450, 0, 12, 500, 14_000));

    static final List<Picture> END = List.of(
            ofHerFace(3_000, 300, -180, 5, 0, 7_000),
            ofHerFace(3_000, 200, 0, 85, 4_000, 10_000),
            shot(10_500, Actor.FRINTEZZA, 100, 120, 5, 0, 7_000),
            shot(10_500, Actor.FRINTEZZA, 100, 90, 5, 5_000, 15_000),
            shot(17_500, Actor.FRINTEZZA, 900, 90, 25, 7_000, 10_000));

    private TombFilm() {}

    private static Picture shot(
            int atMillis, Actor actor, int distance, int yaw, int pitch, int travelMillis, int stayMillis) {
        return new Picture(atMillis, actor, distance, yaw, pitch, travelMillis, stayMillis, false);
    }

    private static Picture ofHerFace(int atMillis, int distance, int yaw, int pitch, int travelMillis, int stayMillis) {
        return new Picture(atMillis, Actor.SCARLET, distance, yaw, pitch, travelMillis, stayMillis, true);
    }
}
