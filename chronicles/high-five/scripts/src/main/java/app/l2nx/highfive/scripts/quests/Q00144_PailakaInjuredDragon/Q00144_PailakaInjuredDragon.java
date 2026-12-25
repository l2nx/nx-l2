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
package app.l2nx.highfive.scripts.quests.Q00144_PailakaInjuredDragon;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.scripts.quests.pailaka.PailakaSmith;
import app.l2nx.highfive.scripts.quests.pailaka.PailakaWeapon;
import app.l2nx.highfive.world.casting.Casting;
import java.time.Duration;
import java.util.List;

/**
 * Pailaka - Injured Dragon (144)
 * @author Zoey76, Mobius
 */
public final class Q00144_PailakaInjuredDragon implements Script {
    // NPCs
    private static final int SHAMAN = 32499;
    private static final int SUPPORTER = 32502;
    private static final int OFFICER = 32509;
    private static final int SUPPORTER_WITH_THE_REWARD = 32512;

    private static final int LATANA = 18660;

    // Items
    private static final int INSTANT_SHIELD = 13032;
    private static final int HEALING_POTION = 13033;
    private static final int SPEAR = 13052;
    private static final int ENHANCED_SPEAR = 13053;
    private static final int COMPLETE_SPEAR = 13054;
    private static final int PAILAKA_SOULSHOT = 13055;
    private static final int FIRST_SCROLL = 13056;
    private static final int SECOND_SCROLL = 13057;
    private static final int SILENOS_HAIR_ACCESSORY = 13058;
    private static final int PAILAKA_SHIRT = 13296;
    private static final int SCROLL_OF_ESCAPE = 736;

    /** The scrolls come from the Silenos, by the instance script. */
    private static final PailakaWeapon SPEAR_OF_SILENOS = PailakaWeapon.builder()
            .plain(SPEAR)
            .firstScroll(FIRST_SCROLL)
            .enhanced(ENHANCED_SPEAR)
            .secondScroll(SECOND_SCROLL)
            .complete(COMPLETE_SPEAR)
            .build();

    // Skills
    private static final SkillHolder VITALITY = new SkillHolder(5774, 2);
    /** In the order of the links on the page of the officer: "-1" is the first one. */
    private static final List<SkillHolder> BLESSINGS = List.of(
            new SkillHolder(1086, 2), // Haste
            new SkillHolder(1204, 2), // Wind Walk
            new SkillHolder(1059, 3), // Empower
            new SkillHolder(1085, 3), // Acumen
            new SkillHolder(1078, 6), // Concentration
            new SkillHolder(1068, 3), // Might
            new SkillHolder(1240, 3), // Guidance
            new SkillHolder(1077, 3), // Focus
            new SkillHolder(1242, 3), // Death Whisper
            new SkillHolder(1062, 2), // Berserker Spirit
            new SkillHolder(1268, 4), // Vampiric Rage
            new SkillHolder(1045, 6)); // Blessed Body

    private static final Location ENTRY = new Location(125738, -40933, -3770);

    // Steps
    private static final int ENTER_PAILAKA = 1;
    private static final int FIND_THE_ORCS = 2;
    private static final int DEFEAT_LATANA = 3;
    private static final int RETURN_THE_SPEAR = 4;

    // Misc
    private static final int QUEST_ID = 144;
    private static final int TEMPLATE_ID = 45;
    private static final int MIN_LEVEL = 73;
    private static final int MAX_LEVEL = 77;
    private static final int MAX_BLESSINGS = 5;

    private final Quests quests;
    private final Items items;
    private final PailakaSmith smith;
    private final Casting casting;

    private final ReflectionScope<Object> altar;

    Q00144_PailakaInjuredDragon(
            Reflections reflections, Quests quests, Items items, PailakaSmith smith, Casting casting) {
        // Nothing is remembered of a visit.
        altar = reflections.of(TEMPLATE_ID, Object.class, Object::new);
        this.quests = quests;
        this.items = items;
        this.smith = smith;
        this.casting = casting;
    }

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, QUEST_ID)
                .items(
                        INSTANT_SHIELD,
                        HEALING_POTION,
                        SPEAR,
                        ENHANCED_SPEAR,
                        COMPLETE_SPEAR,
                        PAILAKA_SOULSHOT,
                        FIRST_SCROLL,
                        SECOND_SCROLL,
                        SILENOS_HAIR_ACCESSORY);

        registerShaman(quest);
        registerSupporter(quest);
        on.npc(OFFICER).firstTalk("32509.html");
        registerOfficer(quest);

        quest.kill(LATANA)
                .atStep(DEFEAT_LATANA)
                .byKiller()
                .run(kill -> kill.progress().advanceTo(RETURN_THE_SPEAR));

        on.npc(SUPPORTER_WITH_THE_REWARD).firstTalk(this::greet);
        quest.link(SUPPORTER_WITH_THE_REWARD, "1").atAnyStep().run(this::sayFarewell);
        quest.talkAfterwards(SUPPORTER_WITH_THE_REWARD).open("32512-02.html");
    }

    private void registerShaman(QuestRegistration quest) {
        quest.start(SHAMAN)
                .offer("32499-01.htm")
                .link("1", Q00144_PailakaInjuredDragon::storyFor)
                .link("3249905", _ -> "32499-05.htm")
                .link("2", _ -> "32499-06.htm")
                .requires(Q00144_PailakaInjuredDragon::isExperienced, "32499-03.htm")
                .requires(Q00144_PailakaInjuredDragon::isNoLegendYet, "32499-04z.htm")
                .accept("start", click -> click.open("32499-07.html"));
        quest.talk(SHAMAN).atStep(ENTER_PAILAKA).open("32499-08.html");
        quest.link(SHAMAN, "3249908").atStep(ENTER_PAILAKA).run(click -> click.open("32499-08a.html"));
        quest.link(SHAMAN, "3").atAnyStep().run(this::enter);
        quest.talk(SHAMAN)
                .atStep(FIND_THE_ORCS, DEFEAT_LATANA, RETURN_THE_SPEAR)
                .open("32499-10.html");
        quest.talkAfterwards(SHAMAN).open("32499-02.html");
    }

    private void registerSupporter(QuestRegistration quest) {
        quest.talk(SUPPORTER).atStep(FIND_THE_ORCS).open("32502-01.html");
        quest.link(SUPPORTER, "3250202").atStep(FIND_THE_ORCS).run(click -> click.open("32502-02.html"));
        quest.link(SUPPORTER, "3250203").atStep(FIND_THE_ORCS).run(click -> click.open("32502-03.html"));
        quest.link(SUPPORTER, "3250204").atStep(FIND_THE_ORCS).run(click -> click.open("32502-04.html"));
        quest.link(SUPPORTER, "2").atStep(FIND_THE_ORCS).run(click -> {
            click.progress().advanceTo(DEFEAT_LATANA);
            items.giveQuestItem(click.player(), SPEAR, 1);
            click.open("32502-05.html");
        });
        quest.talk(SUPPORTER).atStep(DEFEAT_LATANA, RETURN_THE_SPEAR).run(talk -> {
            smith.replacePlain(talk.player(), talk.progress(), SPEAR_OF_SILENOS);
            talk.open("32502-06.html");
        });
        quest.link(SUPPORTER, "3250207")
                .atStep(DEFEAT_LATANA, RETURN_THE_SPEAR)
                .run(click -> click.open("32502-07.html"));
    }

    private void registerOfficer(QuestRegistration quest) {
        quest.link(OFFICER, "1").atAnyStep().run(this::enhance);
        quest.link(OFFICER, "2")
                .atAnyStep()
                .run(click ->
                        click.open(countBlessings(click.player()) < MAX_BLESSINGS ? "32509-99.html" : "32509-96.html"));
        for (int number = 1; number <= BLESSINGS.size(); number++) {
            final SkillHolder blessing = BLESSINGS.get(number - 1);
            quest.link(OFFICER, "-" + number).atAnyStep().run(click -> bless(click, blessing));
        }
    }

    private static boolean isExperienced(Click click) {
        return click.player().getLevel() >= MIN_LEVEL;
    }

    private static boolean isNoLegendYet(Click click) {
        return click.player().getLevel() <= MAX_LEVEL;
    }

    private static String storyFor(Player player) {
        if (player.getLevel() < MIN_LEVEL) {
            return "32499-03.htm";
        }
        return player.getLevel() > MAX_LEVEL ? "32499-04z.htm" : "32499-04.htm";
    }

    private void enter(QuestClick click) {
        altar.enter(click.player(), ENTRY);
        if (click.progress().isAtStep(ENTER_PAILAKA)) {
            click.progress().advanceTo(FIND_THE_ORCS);
            click.open("32499-09.html");
        } else {
            click.open("32499-11.html");
        }
    }

    private void enhance(QuestClick click) {
        final Player player = click.player();
        final PailakaSmith.Visit visit = smith.visit(player, click.progress(), SPEAR_OF_SILENOS);
        if ((visit == PailakaSmith.Visit.ENHANCED) || (visit == PailakaSmith.Visit.COMPLETED)) {
            quests.playFound(player);
        }
        click.open(
                switch (visit) {
                    case NO_WEAPON -> "32509-01a.html";
                    case FIRST_SCROLL_MISSING -> "32509-05.html";
                    case ENHANCED -> "32509-02.html";
                    case SECOND_SCROLL_MISSING -> "32509-04.html";
                    case COMPLETED -> "32509-03.html";
                    case NOTHING_LEFT_TO_DO -> "32509-06.html";
                });
    }

    private void bless(QuestClick click, SkillHolder blessing) {
        final Player player = click.player();
        final Npc officer = click.npc();
        final long received = countBlessings(player);
        if (received >= MAX_BLESSINGS) {
            click.open("32509-96.html");
        } else if (officer.isCastingNow()) {
            click.open("32509-98.html");
        } else {
            casting.cast(officer, player, blessing);
            click.open(received == (MAX_BLESSINGS - 1) ? "32509-97.html" : "32509-98.html");
        }
    }

    private static long countBlessings(Player player) {
        return BLESSINGS.stream()
                .filter(blessing -> player.isAffectedBySkill(blessing.getSkillId()))
                .count();
    }

    private void greet(Talk talk) {
        talk.open(quests.of(talk.player(), getClass()).isCompleted() ? "32512-03.html" : "32512.html");
    }

    private void sayFarewell(QuestClick click) {
        if (!click.progress().isAtStep(RETURN_THE_SPEAR)) {
            click.openNothingHere();
            return;
        }

        final Player player = click.player();
        final Npc supporter = click.npc();
        click.progress().finish();
        items.give(player, PAILAKA_SHIRT, 1);
        items.give(player, SCROLL_OF_ESCAPE, 1);
        quests.rewardExperience(player, 28_000_000, 2_850_000);
        casting.cast(supporter, player, VITALITY);
        if (altar.isInside(supporter)) {
            altar.endIn(supporter, Duration.ofMillis(GeneralConfig.INSTANCE_FINISH_TIME));
        }
        click.open("32512-02z.html");
    }
}
