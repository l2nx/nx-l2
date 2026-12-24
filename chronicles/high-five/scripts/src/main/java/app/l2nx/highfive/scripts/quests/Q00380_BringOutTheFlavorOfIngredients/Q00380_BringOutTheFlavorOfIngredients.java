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
package app.l2nx.highfive.scripts.quests.Q00380_BringOutTheFlavorOfIngredients;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.quest.QuestClick;
import app.l2nx.highfive.quest.QuestKill;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.QuestRegistration;
import app.l2nx.highfive.quest.QuestTalk;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import java.util.Map;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/**
 * Bring Out the Flavor of Ingredients! (380)
 * @author Mobius
 */
@RequiredArgsConstructor
public final class Q00380_BringOutTheFlavorOfIngredients implements Script {
    // NPC
    private static final int ROLLAND = 30069;

    // Items
    private static final int ANTIDOTE = 1831;
    private static final int RITRON_FRUIT = 5895;
    private static final int MOON_FLOWER = 5896;
    private static final int LEECH_FLUIDS = 5897;

    // Rewards
    private static final int RITRON_RECIPE = 5959;
    private static final int RITRON_DESSERT = 5960;

    // Misc
    private static final int MIN_LEVEL = 24;
    private static final int ANTIDOTES = 2;
    private static final int RITRON_FRUITS = 4;
    private static final int MOON_FLOWERS = 20;
    private static final int LEECH_FLUID_DROPS = 10;
    private static final int PERCENT_OF_NO_RECIPE = 56;

    // The hunt moves through four steps, at which the NPC answers the same; then come four talks and the recipe.
    private static final int HUNT = 1;
    private static final int HUNT_AGAIN = 2;
    private static final int HUNT_ONCE_MORE = 3;
    private static final int HUNT_OVER = 4;
    private static final int COOKING = 5;
    private static final int SOFTENING = 6;
    private static final int GRINDING = 7;
    private static final int MARINATING = 8;
    private static final int RECIPE = 9;

    @Builder(toBuilder = true)
    private record Ingredient(int item, int limit, double chance) {}

    // Monsters
    private static final Map<Integer, Ingredient> INGREDIENTS = Map.of(
            20205, // Dire Wolf
            Ingredient.builder()
                    .item(RITRON_FRUIT)
                    .limit(RITRON_FRUITS)
                    .chance(0.1)
                    .build(),
            20206, // Kadif Werewolf
            Ingredient.builder()
                    .item(MOON_FLOWER)
                    .limit(MOON_FLOWERS)
                    .chance(0.5)
                    .build(),
            20225, // Giant Mist Leech
            Ingredient.builder()
                    .item(LEECH_FLUIDS)
                    .limit(LEECH_FLUID_DROPS)
                    .chance(0.5)
                    .build());

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 380).items(RITRON_FRUIT, MOON_FLOWER, LEECH_FLUIDS);

        quest.start(ROLLAND)
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30069-01.htm")
                .offer("30069-02.htm")
                .pages("30069-03.htm", "30069-04.htm")
                .accept("30069-05.htm");
        quest.talk(ROLLAND).atStep(HUNT, HUNT_AGAIN, HUNT_ONCE_MORE, HUNT_OVER).run(this::handOver);
        quest.talk(ROLLAND).atStep(COOKING).run(talk -> next(talk, SOFTENING, "30069-09.html"));
        quest.talk(ROLLAND).atStep(SOFTENING).run(talk -> next(talk, GRINDING, "30069-10.html"));
        quest.talk(ROLLAND).atStep(GRINDING).run(talk -> next(talk, MARINATING, "30069-11.html"));
        quest.talk(ROLLAND).atStep(MARINATING).run(this::serve);
        quest.talk(ROLLAND).atStep(RECIPE).open("30069-12.html");
        quest.link(ROLLAND, "30069-06.html").atAnyStep().open();
        quest.link(ROLLAND, "30069-13.html").atStep(RECIPE).run(this::teachRecipe);

        INGREDIENTS.forEach((monster, ingredient) ->
                quest.kill(monster).atAnyStep().byRandomMember().run(kill -> collect(kill, ingredient)));
    }

    private void collect(QuestKill kill, Ingredient ingredient) {
        final QuestProgress progress = kill.progress();
        // Asked after the draw: a member past the hunt still takes a share of it.
        if (!progress.isAtStep(HUNT, HUNT_AGAIN, HUNT_ONCE_MORE)) {
            return;
        }

        // Nothing is heard until the ingredient of this monster is full.
        if (!items.collect(
                kill.player(), kill.npc(), ingredient.item(), 1, 1, ingredient.limit(), ingredient.chance(), false)) {
            return;
        }

        if (hasIngredients(kill.player())) {
            progress.advanceTo(stepAfter(progress));
        } else {
            kill.player().tell(new SoundPlayed("ItemSound.quest_itemget"));
        }
    }

    private static int stepAfter(QuestProgress progress) {
        if (progress.isAtStep(HUNT)) {
            return HUNT_AGAIN;
        }
        return progress.isAtStep(HUNT_AGAIN) ? HUNT_ONCE_MORE : HUNT_OVER;
    }

    private boolean hasIngredients(Player player) {
        return (items.count(player, RITRON_FRUIT) >= RITRON_FRUITS)
                && (items.count(player, MOON_FLOWER) >= MOON_FLOWERS)
                && (items.count(player, LEECH_FLUIDS) >= LEECH_FLUID_DROPS);
    }

    private void handOver(QuestTalk talk) {
        if ((items.count(talk.player(), ANTIDOTE) < ANTIDOTES) || !hasIngredients(talk.player())) {
            // The hunt once ended with a fruit too few, and no monster gives any at that step.
            if (talk.progress().isAtStep(HUNT_OVER) && !hasIngredients(talk.player())) {
                talk.progress().advanceQuietlyTo(HUNT_ONCE_MORE);
            }
            talk.open("30069-07.html");
            return;
        }

        items.take(talk.player(), ANTIDOTE, ANTIDOTES);
        items.takeAll(talk.player(), RITRON_FRUIT, MOON_FLOWER, LEECH_FLUIDS);
        next(talk, COOKING, "30069-08.html");
    }

    private static void next(QuestTalk talk, int step, String page) {
        talk.progress().advanceTo(step);
        talk.open(page);
    }

    private void serve(QuestTalk talk) {
        items.reward(talk.player(), RITRON_DESSERT, 1);
        if (ClockBridge.random().nextInt(100) < PERCENT_OF_NO_RECIPE) {
            talk.progress().finishRepeatable();
            talk.open("30069-15.html");
        } else {
            next(talk, RECIPE, "30069-12.html");
        }
    }

    private void teachRecipe(QuestClick click) {
        items.reward(click.player(), RITRON_RECIPE, 1);
        click.progress().finishRepeatable();
        click.open("30069-13.html");
    }
}
