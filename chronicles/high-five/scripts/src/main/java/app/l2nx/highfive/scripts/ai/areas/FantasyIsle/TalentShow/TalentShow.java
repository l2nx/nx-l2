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
package app.l2nx.highfive.scripts.ai.areas.FantasyIsle.TalentShow;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.GameTime;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Life;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.List;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/** @author Kerberos */
@RequiredArgsConstructor
public final class TalentShow implements Script {
    private static final Duration BETWEEN_SHOWS = Duration.ofMillis(GameTime.MILLIS_PER_IG_DAY);

    private static final int HOST = 32433;
    private static final Location HOST_PLACE = place(-56698, -56430, -2008, 32768);

    private static final int LEYLA_MIRA = 32431;
    private static final int SINGER = 32432;
    private static final Duration SINGERS_STAY = Duration.ofSeconds(224);
    private static final Duration SONG = Duration.ofSeconds(215);
    private static final Duration BETWEEN_GESTURES_OF_THE_SONG = Duration.ofSeconds(6);
    private static final Location LEYLA_SINGS = place(-56657, -56338, -2008, 33102);
    private static final Location SINGERS_LEAVE = place(-56594, -56064, -2008, 32768);

    private static final Duration CIRCUS_STAYS = Duration.ofSeconds(101);
    private static final Duration UNTIL_THE_CIRCUS_LEAVES = Duration.ofSeconds(100);
    private static final Location CIRCUS_LEAVES = place(-56343, -56330, -2008, 32768);

    private static final Duration UNTIL_THE_ACROBAT_GESTURES = Duration.ofSeconds(2);

    private static final Duration STAFF_STAYS = Duration.ofMillis(20_900);
    private static final Duration UNTIL_THE_STAFF_GESTURES = Duration.ofMillis(5_500);
    private static final Duration UNTIL_THE_STAFF_GESTURES_AGAIN = Duration.ofMillis(12_500);
    private static final Duration UNTIL_THE_STAFF_SAYS_GOODBYE = Duration.ofMillis(19_700);

    private static final List<Round> CIRCUS = List.of(
            Round.builder()
                    .artist(32442)
                    .start(place(-56495, -56375, -2008, 32768))
                    .firstWalkAfter(Duration.ofMillis(3_000))
                    .stops(List.of(
                            stop(-56546, -56384, 1_200),
                            stop(-56597, -56384, 1_200),
                            stop(-56596, -56428, 1_200),
                            stop(-56593, -56474, 1_000),
                            stop(-56542, -56474, 1_000),
                            stop(-56493, -56473, 2_000),
                            stop(-56495, -56425, 4_000)))
                    .build(),
            Round.builder()
                    .artist(32442)
                    .start(place(-56491, -56289, -2008, 32768))
                    .firstWalkAfter(Duration.ofMillis(3_000))
                    .stops(List.of(
                            stop(-56550, -56291, 1_200),
                            stop(-56601, -56293, 1_200),
                            stop(-56603, -56247, 1_200),
                            stop(-56605, -56203, 1_000),
                            stop(-56553, -56202, 1_100),
                            stop(-56504, -56200, 2_000),
                            stop(-56503, -56243, 4_000)))
                    .build(),
            Round.builder()
                    .artist(32443)
                    .start(place(-56502, -56246, -2008, 32768))
                    .firstWalkAfter(Duration.ofMillis(3_000))
                    .stops(List.of(
                            stop(-56500, -56290, 1_200),
                            stop(-56551, -56313, 1_200),
                            stop(-56601, -56293, 1_200),
                            stop(-56651, -56294, 1_200),
                            stop(-56653, -56250, 1_200),
                            stop(-56654, -56204, 1_200),
                            stop(-56605, -56203, 1_200),
                            stop(-56554, -56202, 1_200),
                            stop(-56503, -56200, 1_200),
                            stop(-56502, -56244, 900)))
                    .build(),
            Round.builder()
                    .artist(32443)
                    .start(place(-56496, -56429, -2008, 32768))
                    .firstWalkAfter(Duration.ofMillis(3_000))
                    .stops(List.of(
                            stop(-56495, -56381, 1_200),
                            stop(-56548, -56383, 1_200),
                            stop(-56597, -56383, 1_200),
                            stop(-56643, -56385, 1_200),
                            stop(-56639, -56436, 1_200),
                            stop(-56639, -56473, 1_200),
                            stop(-56589, -56473, 1_200),
                            stop(-56541, -56473, 1_200),
                            stop(-56496, -56473, 1_200),
                            stop(-56496, -56429, 900)))
                    .build(),
            Round.builder()
                    .artist(32444)
                    .start(place(-56505, -56334, -2008, 32768))
                    .firstWalkAfter(Duration.ofMillis(3_500))
                    .stops(List.of(
                            stop(-56549, -56335, 1_000),
                            stop(-56599, -56337, 2_000),
                            stop(-56649, -56341, 26_000),
                            stop(-56600, -56341, 1_000),
                            stop(-56553, -56341, 1_000),
                            stop(-56508, -56331, 8_000)))
                    .beginsAgainAt(1)
                    .build(),
            Round.builder()
                    .artist(32445)
                    .start(place(-56545, -56427, -2008, 32768))
                    .firstWalkAfter(Duration.ofMillis(4_000))
                    .stops(List.of(
                            stop(-56595, -56428, 1_000),
                            stop(-56596, -56383, 1_000),
                            stop(-56648, -56384, 1_000),
                            stop(-56645, -56429, 1_000),
                            stop(-56644, -56475, 1_000),
                            stop(-56595, -56473, 1_000),
                            stop(-56542, -56473, 1_000),
                            stop(-56492, -56472, 1_200),
                            stop(-56495, -56426, 2_000),
                            stop(-56540, -56426, 3_000)))
                    .build(),
            Round.builder()
                    .artist(32445)
                    .start(place(-56552, -56248, -2008, 32768))
                    .firstWalkAfter(Duration.ofMillis(4_000))
                    .stops(List.of(
                            stop(-56603, -56249, 1_000),
                            stop(-56601, -56294, 1_000),
                            stop(-56651, -56295, 1_000),
                            stop(-56653, -56248, 1_000),
                            stop(-56605, -56203, 1_000),
                            stop(-56554, -56202, 1_000),
                            stop(-56504, -56201, 1_000),
                            stop(-56502, -56247, 1_200),
                            stop(-56549, -56248, 2_000),
                            stop(-56549, -56248, 3_000)))
                    .build(),
            Round.builder()
                    .artist(32446)
                    .start(place(-56493, -56473, -2008, 32768))
                    .firstWalkAfter(Duration.ofMillis(3_000))
                    .stops(List.of(
                            stop(-56493, -56426, 1_000),
                            stop(-56497, -56381, 1_200),
                            stop(-56544, -56381, 1_200),
                            stop(-56596, -56383, 1_200),
                            stop(-56594, -56428, 900),
                            stop(-56645, -56429, 1_200),
                            stop(-56647, -56384, 1_200),
                            stop(-56649, -56362, 9_200),
                            stop(-56654, -56429, 1_200),
                            stop(-56644, -56474, 900),
                            stop(-56593, -56473, 1_100),
                            stop(-56543, -56472, 1_200),
                            stop(-56491, -56471, 1_200)))
                    .build(),
            Round.builder()
                    .artist(32446)
                    .start(place(-56504, -56201, -2008, 32768))
                    .firstWalkAfter(Duration.ofMillis(3_000))
                    .stops(List.of(
                            stop(-56505, -56246, 1_000),
                            stop(-56504, -56291, 1_200),
                            stop(-56550, -56291, 1_200),
                            stop(-56600, -56292, 1_200),
                            stop(-56603, -56248, 900),
                            stop(-56653, -56249, 1_200),
                            stop(-56651, -56294, 1_200),
                            stop(-56650, -56316, 9_200),
                            stop(-56660, -56250, 1_200),
                            stop(-56656, -56205, 900),
                            stop(-56606, -56204, 1_100),
                            stop(-56554, -56203, 1_200),
                            stop(-56506, -56203, 1_200)))
                    .build());

    private final Movements movements;
    private final Spawns spawns;
    private final Speech speech;
    private final Timers timers;

    private final Life world = Lives.begin();

    @Builder(toBuilder = true)
    private record Round(int artist, Location start, Duration firstWalkAfter, List<Stop> stops, int beginsAgainAt) {
        private int after(int stop) {
            return stop + 1 < stops.size() ? stop + 1 : beginsAgainAt;
        }
    }

    private record Stop(Location place, Duration untilTheNext) {}

    @Override
    public void register(ScriptRegistration on) {
        on.whenLoaded(() -> timers.with(world).every(GameTime.until(20, 30), BETWEEN_SHOWS, this::begin));
    }

    private void begin() {
        final Npc host = spawns.spawn(HOST, HOST_PLACE);
        speech.shout(host, NpcStringId.HOW_COME_PEOPLE_ARE_NOT_HERE_WE_ARE_ABOUT_TO_START_THE_SHOW_HMM);
        shoutAt(host, 30_000, NpcStringId.UGH_I_HAVE_BUTTERFLIES_IN_MY_STOMACH_THE_SHOW_STARTS_SOON);
        shoutAt(host, 31_000, NpcStringId.THANK_YOU_ALL_FOR_COMING_HERE_TONIGHT);
        shoutAt(host, 37_000, NpcStringId.IT_IS_AN_HONOR_TO_HAVE_THE_SPECIAL_SHOW_TODAY);
        shoutAt(host, 41_000, NpcStringId.FANTASY_ISLE_IS_FULLY_COMMITTED_TO_YOUR_HAPPINESS);
        shoutAt(
                host,
                46_000,
                NpcStringId.NOW_I_D_LIKE_TO_INTRODUCE_THE_MOST_BEAUTIFUL_SINGER_IN_ADEN_PLEASE_WELCOME_LEYLA_MIRA);

        shoutAt(host, 49_000, NpcStringId.HERE_SHE_COMES);
        walkAt(host, 49_000, place(-56511, -56647, -2008, 36863));
        musicAt(host, 49_000, "NS22_F");
        at(host, 49_000, this::bringTheSingers);
        shoutAt(host, 264_000, NpcStringId.THANK_YOU_VERY_MUCH_LEYLA);
        walkAt(host, 264_000, HOST_PLACE);

        shoutAt(host, 271_000, NpcStringId.NOW_WE_RE_IN_FOR_A_REAL_TREAT);
        shoutAt(
                host,
                276_000,
                NpcStringId.JUST_BACK_FROM_THEIR_WORLD_TOUR_PUT_YOUR_HANDS_TOGETHER_FOR_THE_FANTASY_ISLE_CIRCUS);
        shoutAt(host, 281_000, NpcStringId.COME_ON_EVERYONE);
        walkAt(host, 286_000, place(-56483, -56665, -2034, 32768));
        musicAt(host, 286_000, "TP05_F");
        at(host, 286_000, () -> CIRCUS.forEach(this::bringToTheCircus));
        shoutAt(host, 386_000, NpcStringId.DID_YOU_LIKE_IT_THAT_WAS_SO_AMAZING);
        walkAt(host, 386_000, HOST_PLACE);

        shoutAt(host, 391_000, NpcStringId.NOW_WE_ALSO_INVITED_INDIVIDUALS_WITH_SPECIAL_TALENTS);
        shoutAt(host, 396_000, NpcStringId.LET_S_WELCOME_THE_FIRST_PERSON_HERE);
        at(host, 401_000, () -> bringAcrobat(32439, place(-56700, -56385, -2008, 32768), Duration.ofSeconds(49)));
        shoutAt(host, 408_000, NpcStringId.OH);
        shoutAt(host, 413_000, NpcStringId.OKAY_NOW_HERE_COMES_THE_NEXT_PERSON_COME_ON_UP_PLEASE);
        shoutAt(host, 418_000, NpcStringId.OH_IT_LOOKS_LIKE_SOMETHING_GREAT_IS_GOING_TO_HAPPEN_RIGHT);
        at(host, 418_000, () -> bringAcrobat(32440, place(-56700, -56340, -2008, 32768), Duration.ofSeconds(32)));
        shoutAt(host, 427_000, NpcStringId.OH_MY);
        shoutAt(host, 432_000, NpcStringId.THAT_S_G_GREAT_NOW_HERE_COMES_THE_LAST_PERSON);
        at(host, 437_000, () -> bringAcrobat(32441, place(-56703, -56296, -2008, 32768), Duration.ofSeconds(13)));

        shoutAt(host, 445_000, NpcStringId.NOW_THIS_IS_THE_END_OF_TODAY_S_SHOW);
        shoutAt(host, 450_000, NpcStringId.HOW_WAS_IT_I_HOPE_YOU_ALL_ENJOYED_IT);
        walkAt(host, 450_400, place(-56702, -56340, -2008, 32768));
        at(host, 450_400, this::bringTheStaff);
        walkAt(host, 453_200, place(-56730, -56340, -2008, 0));
        shoutAt(
                host,
                455_000,
                NpcStringId.PLEASE_REMEMBER_THAT_FANTASY_ISLE_IS_ALWAYS_PLANNING_A_LOT_OF_GREAT_SHOWS_FOR_YOU);
        shoutAt(
                host,
                460_000,
                NpcStringId.WELL_I_WISH_I_COULD_CONTINUE_ALL_NIGHT_LONG_BUT_THIS_IS_IT_FOR_TODAY_THANK_YOU);
        walkAt(host, 465_400, place(-56702, -56340, -2008, 0));
        walkAt(host, 467_200, place(-56730, -56340, -2008, 32768));
        at(host, 471_300, () -> spawns.despawn(host));
    }

    private void shoutAt(Npc host, int millis, NpcStringId line) {
        at(host, millis, () -> speech.shout(host, line));
    }

    private void walkAt(Npc host, int millis, Location place) {
        at(host, millis, () -> movements.moveTo(host, place));
    }

    private void musicAt(Npc host, int millis, String file) {
        at(host, millis, () -> Replication.emit(host, new SoundPlayed(file)));
    }

    private void at(Npc host, int millis, Runnable step) {
        timers.with(host).after(Duration.ofMillis(millis), step);
    }

    private void bringTheSingers() {
        movements.moveTo(bringSinger(LEYLA_MIRA, place(-56344, -56328, -2008, 32768)), LEYLA_SINGS);
        bringSinger(SINGER, place(-56552, -56245, -2008, 36863));
        bringSinger(SINGER, place(-56546, -56426, -2008, 28672));
        bringSinger(SINGER, place(-56570, -56473, -2008, 28672));
        bringSinger(SINGER, place(-56594, -56516, -2008, 28672));
        bringSinger(SINGER, place(-56580, -56203, -2008, 36863));
        bringSinger(SINGER, place(-56606, -56157, -2008, 36863));
    }

    private Npc bringSinger(int npcId, Location place) {
        final Npc singer = bring(npcId, place, SINGERS_STAY);
        final TimerScope song = timers.with(singer);
        song.every(BETWEEN_GESTURES_OF_THE_SONG, () -> gesture(singer));
        timers.with(singer).after(SONG, () -> {
            song.cancelAll();
            movements.moveTo(singer, SINGERS_LEAVE);
        });
        return singer;
    }

    private void bringToTheCircus(Round round) {
        final Npc artist = bring(round.artist, round.start, CIRCUS_STAYS);
        final TimerScope turn = timers.with(artist);
        turn.after(round.firstWalkAfter, () -> walk(artist, round, 0));
        // The round goes on: it may lead the artist away from here.
        turn.after(UNTIL_THE_CIRCUS_LEAVES, () -> movements.moveTo(artist, CIRCUS_LEAVES));
    }

    private void walk(Npc artist, Round round, int index) {
        final Stop stop = round.stops.get(index);
        movements.moveTo(artist, stop.place);
        timers.with(artist).after(stop.untilTheNext, () -> walk(artist, round, round.after(index)));
    }

    private void bringAcrobat(int npcId, Location place, Duration stay) {
        final Npc acrobat = bring(npcId, place, stay);
        timers.with(acrobat).after(UNTIL_THE_ACROBAT_GESTURES, () -> gesture(acrobat));
    }

    private void bringTheStaff() {
        bringOneOfTheStaff(32424, place(-56672, -56406, -2000, 32768));
        bringOneOfTheStaff(32425, place(-56648, -56368, -2000, 32768));
        bringOneOfTheStaff(32426, place(-56608, -56338, -2000, 32768));
        bringOneOfTheStaff(32427, place(-56652, -56307, -2000, 32768));
        bringOneOfTheStaff(32428, place(-56672, -56272, -2000, 32768));
    }

    private void bringOneOfTheStaff(int npcId, Location place) {
        final Npc one = bring(npcId, place, STAFF_STAYS);
        final TimerScope turn = timers.with(one);
        turn.after(UNTIL_THE_STAFF_GESTURES, () -> gesture(one));
        turn.after(UNTIL_THE_STAFF_GESTURES_AGAIN, () -> gesture(one));
        turn.after(UNTIL_THE_STAFF_SAYS_GOODBYE, () -> {
            speech.shout(one, NpcStringId.WE_LOVE_YOU);
            gesture(one);
        });
    }

    private Npc bring(int npcId, Location place, Duration stay) {
        final Npc npc = spawns.spawn(npcId, place);
        timers.with(npc).after(stay, () -> spawns.despawn(npc));
        return npc;
    }

    private static void gesture(Npc npc) {
        Replication.emit(npc, GestureShown.of(npc, 1));
    }

    private static Stop stop(int x, int y, int millisUntilTheNext) {
        return new Stop(place(x, y, -2008, 0), Duration.ofMillis(millisUntilTheNext));
    }

    private static Location place(int x, int y, int z, int heading) {
        return new Location(x, y, z, heading);
    }
}
