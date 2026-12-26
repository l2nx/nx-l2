/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.ShadowWeapons;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ShadowWeaponsTest {
    private static final Path PAGES = Path.of("../datapack/data/html/villagemaster");
    private static final String LINK = "bypass -h Script ShadowWeapons\"";
    private static final int COUPON_D = 8869;
    private static final int COUPON_C = 8870;
    private static final int GRAND_MASTER = 30037;

    private final Bag bag = new Bag();

    @ParameterizedTest(name = "D: {0}, C: {1}")
    @CsvSource({
        "false, false, exchange_no.html",
        "true, false, exchange_d.html",
        "false, true, exchange_c.html",
        "true, true, exchange_both.html"
    })
    void talk_shouldTellWhatTheCouponsAreGoodFor(boolean hasD, boolean hasC, String page) {
        if (hasD) {
            bag.with(COUPON_D, 1);
        }
        if (hasC) {
            bag.with(COUPON_C, 1);
        }

        try (ScriptPlay play = new ScriptPlay(new ShadowWeapons(bag))) {
            final Player player = play.player();

            play.talk(player, GRAND_MASTER);

            assertThat(play.pagesOf(player)).containsExactly(page);
        }
    }

    @Test
    void talk_shouldBeAnswered_byEveryNpcWhosePageLinksToIt() throws IOException {
        final List<Integer> npcs = npcsWithTheLink();
        assertThat(npcs).hasSize(102);

        try (ScriptPlay play = new ScriptPlay(new ShadowWeapons(bag))) {
            final Player player = play.player();

            npcs.forEach(npc -> play.talk(player, npc));

            assertThat(play.pagesOf(player)).isEqualTo(Collections.nCopies(102, "exchange_no.html"));
        }
    }

    private static List<Integer> npcsWithTheLink() throws IOException {
        try (Stream<Path> pages = Files.list(PAGES)) {
            return pages.filter(page -> read(page).contains(LINK))
                    .map(page -> Integer.valueOf(page.getFileName().toString().replace(".htm", "")))
                    .toList();
        }
    }

    private static String read(Path page) {
        try {
            return Files.readString(page);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
