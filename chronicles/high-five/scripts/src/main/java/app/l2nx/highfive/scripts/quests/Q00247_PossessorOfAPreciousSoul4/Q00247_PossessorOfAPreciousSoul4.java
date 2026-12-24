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
package app.l2nx.highfive.scripts.quests.Q00247_PossessorOfAPreciousSoul4;

import app.l2nx.highfive.character.Nobility;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00246_PossessorOfAPreciousSoul3.Q00246_PossessorOfAPreciousSoul3;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.movement.Movements;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;

/**
 * Possessor Of A PreciousSoul part 4 (247)<br>
 * Original Jython script by disKret.
 * @author nonom
 */
@RequiredArgsConstructor
public final class Q00247_PossessorOfAPreciousSoul4 implements Script {
    // NPCs
    private static final int CARADINE = 31740;
    private static final int LADY_OF_LAKE = 31745;

    // Items
    private static final int CARADINE_LETTER_LAST = 7679;
    private static final int NOBLESS_TIARA = 7694;

    // Location
    private static final Location CARADINE_LOC = new Location(143209, 43968, -3038);

    // Skill
    private static final SkillHolder MIMIRS_ELIXIR = new SkillHolder(4339, 1);

    // Misc
    private static final int MIN_LEVEL = 75;
    private static final String NO_SUBCLASS = "no_sub.html";

    private static final int GO_WITH_CARADINE = 1;
    private static final int MEET_THE_LADY = 2;

    private final Quests quests;
    private final Items items;
    private final Movements movements;
    private final Casting casting;
    private final Nobility nobility;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 247);

        quest.start(CARADINE)
                .onlyFor(player -> quests.of(player, Q00246_PossessorOfAPreciousSoul3.class)
                        .isCompleted())
                .requires(player -> player.getLevel() >= MIN_LEVEL, "31740-2.html")
                .offer("31740-1.htm")
                .requires(click -> playsSubclass(click.player()), NO_SUBCLASS)
                .accept("31740-3.html", click -> {
                    items.takeAll(click.player(), CARADINE_LETTER_LAST);
                    click.open("31740-3.html");
                });
        quest.talk(CARADINE).atAnyStep().run(talk -> talkAtStep(talk, GO_WITH_CARADINE, "31740-6.html"));
        openToASubclass(quest, CARADINE, GO_WITH_CARADINE, "31740-4.html", "31740-5.html");
        quest.link(CARADINE, "TELEPORT").atStep(GO_WITH_CARADINE).run(forSubclass(this::goToTheLady));

        quest.talk(LADY_OF_LAKE).atAnyStep().run(talk -> talkAtStep(talk, MEET_THE_LADY, "31745-1.html"));
        openToASubclass(quest, LADY_OF_LAKE, MEET_THE_LADY, "31745-2.html", "31745-3.html", "31745-4.html");
        quest.link(LADY_OF_LAKE, "31745-5.html").atStep(MEET_THE_LADY).run(forSubclass(this::becomeNoble));
    }

    private static void talkAtStep(QuestTalk talk, int step, String page) {
        if (!playsSubclass(talk.player())) {
            talk.open(NO_SUBCLASS);
        } else if (talk.progress().isAtStep(step)) {
            talk.open(page);
        } else {
            talk.openNothingHere();
        }
    }

    private static void openToASubclass(QuestRegistration quest, int npc, int step, String... pages) {
        for (String page : pages) {
            quest.link(npc, page).atStep(step).run(forSubclass(click -> click.open(page)));
        }
    }

    private static Consumer<QuestClick> forSubclass(Consumer<QuestClick> handler) {
        return click -> {
            if (playsSubclass(click.player())) {
                handler.accept(click);
            } else {
                click.open(NO_SUBCLASS);
            }
        };
    }

    private void goToTheLady(QuestClick click) {
        click.progress().advanceTo(MEET_THE_LADY);
        movements.teleport(click.player(), CARADINE_LOC);
    }

    private void becomeNoble(QuestClick click) {
        final Player player = click.player();
        nobility.grant(player);
        quests.rewardExperience(player, 93_836, 0);
        items.give(player, NOBLESS_TIARA, 1);
        casting.cast(click.npc(), player, MIMIRS_ELIXIR);
        click.progress().finish();
        quests.celebrate(player);
        click.open("31745-5.html");
    }

    private static boolean playsSubclass(Player player) {
        return PlayerClasses.of(player).isSubclassInPlay();
    }
}
