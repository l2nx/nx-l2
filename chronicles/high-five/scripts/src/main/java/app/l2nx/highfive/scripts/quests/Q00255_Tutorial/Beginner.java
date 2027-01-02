/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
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
package app.l2nx.highfive.scripts.quests.Q00255_Tutorial;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.Builder;

/**
 * What differs between the classes a character begins with. Once the class has changed, nothing here is for them any more.
 *
 * @param village whose helper waits for them
 * @param masters the page about the masters who have tasks for a newcomer
 * @param teacher the place of who teaches the class
 * @param transfer the page about the first class transfer
 * @param weapon the page about the quest for the first weapon
 */
@Builder(toBuilder = true)
record Beginner(
        PlayerClass playerClass,
        Village village,
        String firstPage,
        String firstVoice,
        String masters,
        Location teacher,
        String transfer,
        String weapon) {
    private static final List<Beginner> ALL = List.of(
            builder()
                    .playerClass(PlayerClass.FIGHTER)
                    .village(Village.HUMAN_FIGHTERS)
                    .firstPage("tutorial-human-fighter-001.html")
                    .firstVoice("tutorial_voice_001a")
                    .masters("tutorial-human-fighter-008.html")
                    .teacher(new Location(-83020, 242553, -3718))
                    .transfer("tutorial-21.html")
                    .weapon("tutorial-newbie-002a.html")
                    .build(),
            builder()
                    .playerClass(PlayerClass.MAGE)
                    .village(Village.HUMAN_MAGES)
                    .firstPage("tutorial-human-mage-001.html")
                    .firstVoice("tutorial_voice_001b")
                    .masters("tutorial-human-mage-008.html")
                    .teacher(new Location(-84981, 244764, -3726))
                    .transfer("tutorial-21a.html")
                    .weapon("tutorial-newbie-002b.html")
                    .build(),
            builder()
                    .playerClass(PlayerClass.ELVEN_FIGHTER)
                    .village(Village.ELVES)
                    .firstPage("tutorial-elven-fighter-001.html")
                    .firstVoice("tutorial_voice_001c")
                    .masters("tutorial-elf-008.html")
                    .teacher(new Location(45061, 52468, -2796))
                    .transfer("tutorial-21b.html")
                    .weapon("tutorial-newbie-002c.html")
                    .build(),
            builder()
                    .playerClass(PlayerClass.ELVEN_MAGE)
                    .village(Village.ELVES)
                    .firstPage("tutorial-elven-mage-001.html")
                    .firstVoice("tutorial_voice_001d")
                    .masters("tutorial-elf-008.html")
                    .teacher(new Location(45701, 52459, -2796))
                    .transfer("tutorial-21c.html")
                    .weapon("tutorial-newbie-002c.html")
                    .build(),
            builder()
                    .playerClass(PlayerClass.DARK_FIGHTER)
                    .village(Village.DARK_ELVES)
                    .firstPage("tutorial-delf-fighter-001.html")
                    .firstVoice("tutorial_voice_001e")
                    .masters("tutorial-delf-008.html")
                    .teacher(new Location(10447, 14620, -4242))
                    .transfer("tutorial-21g.html")
                    .weapon("tutorial-newbie-002e.html")
                    .build(),
            builder()
                    .playerClass(PlayerClass.DARK_MAGE)
                    .village(Village.DARK_ELVES)
                    .firstPage("tutorial-delf-mage-001.html")
                    .firstVoice("tutorial_voice_001f")
                    .masters("tutorial-delf-008.html")
                    .teacher(new Location(10344, 14445, -4242))
                    .transfer("tutorial-21h.html")
                    .weapon("tutorial-newbie-002d.html")
                    .build(),
            builder()
                    .playerClass(PlayerClass.ORC_FIGHTER)
                    .village(Village.ORCS)
                    .firstPage("tutorial-orc-fighter-001.html")
                    .firstVoice("tutorial_voice_001g")
                    .masters("tutorial-orc-008.html")
                    .teacher(new Location(-46389, -113905, -21))
                    .transfer("tutorial-21d.html")
                    .weapon("tutorial-newbie-002f.html")
                    .build(),
            builder()
                    .playerClass(PlayerClass.ORC_MAGE)
                    .village(Village.ORCS)
                    .firstPage("tutorial-orc-mage-001.html")
                    .firstVoice("tutorial_voice_001h")
                    .masters("tutorial-orc-008.html")
                    .teacher(new Location(-46225, -113312, -21))
                    .transfer("tutorial-21e.html")
                    .weapon("tutorial-newbie-002f.html")
                    .build(),
            builder()
                    .playerClass(PlayerClass.DWARVEN_FIGHTER)
                    .village(Village.DWARVES)
                    .firstPage("tutorial-dwarven-fighter-001.html")
                    .firstVoice("tutorial_voice_001i")
                    .masters("tutorial-dwarven-fighter-008.html")
                    .teacher(new Location(115271, -182692, -1445))
                    .transfer("tutorial-21f.html")
                    .weapon("tutorial-newbie-002g.html")
                    .build(),
            builder()
                    .playerClass(PlayerClass.MALE_SOLDIER)
                    .village(Village.KAMAEL)
                    .firstPage("tutorial-kamael-001.html")
                    .firstVoice("tutorial_voice_001k")
                    .masters("tutorial-kamael-008.html")
                    .teacher(new Location(-118132, 42788, 723))
                    .transfer("tutorial-21i.html")
                    .weapon("tutorial-newbie-002i.html")
                    .build(),
            builder()
                    .playerClass(PlayerClass.FEMALE_SOLDIER)
                    .village(Village.KAMAEL)
                    .firstPage("tutorial-kamael-001.html")
                    .firstVoice("tutorial_voice_001k")
                    .masters("tutorial-kamael-008.html")
                    .teacher(new Location(-118132, 42788, 723))
                    .transfer("tutorial-21j.html")
                    .weapon("tutorial-newbie-002i.html")
                    .build());

    static Optional<Beginner> of(Player player) {
        return ALL.stream()
                .filter(beginner -> beginner.playerClass == player.getPlayerClass())
                .findFirst();
    }

    static Stream<String> pages() {
        return ALL.stream()
                .flatMap(beginner ->
                        Stream.of(beginner.firstPage, beginner.masters, beginner.transfer, beginner.weapon));
    }
}
