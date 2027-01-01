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
package app.l2nx.highfive.scripts.instances.CrystalCaverns;

import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.script.Kill;
import app.l2nx.highfive.script.Pack;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.ScriptState;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.script.TimerScope;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

// TODO: add the retail spawn when retail data is available
public final class CoralGarden implements Script {
    private static final int GUIDE_INSIDE = 32281;
    private static final int CRYSTALLINE_GOLEM = 32328;
    private static final int TEARS = 25534;
    private static final int IMAGE_OF_TEARS = 25535;
    private static final int[] MONSTERS = {22311, 22312, 22313, 22314, 22315, 22316, 22317};

    private static final int CRYSTAL_FRAGMENT = 9693;
    private static final int CLEAR_CRYSTAL = 9697;
    private static final int WATER_DRAGON_SCALE = 2369;
    private static final int LOOK_OF_A_FED_GOLEM = 5441;

    private static final List<Integer> DOORS_OF_THE_GARDEN = List.of(24220024, 24220025);
    private static final int DOOR_OF_TEARS = 24220026;

    private static final List<Location> PLACES_OF_THE_MONSTERS = List.of(
            new Location(141842, 152556, -11814, 50449),
            new Location(141503, 153395, -11814, 40738),
            new Location(141070, 153201, -11814, 39292),
            new Location(141371, 152986, -11814, 35575),
            new Location(141602, 154188, -11814, 24575),
            new Location(141382, 154719, -11814, 37640),
            new Location(141376, 154359, -11814, 12054),
            new Location(140895, 154383, -11814, 37508),
            new Location(140972, 154740, -11814, 52690),
            new Location(141045, 154504, -11814, 50674),
            new Location(140757, 152740, -11814, 39463),
            new Location(140406, 152376, -11814, 16599),
            new Location(140268, 152007, -11817, 45316),
            new Location(139996, 151485, -11814, 47403),
            new Location(140378, 151190, -11814, 58116),
            new Location(140521, 150711, -11815, 55997),
            new Location(140816, 150215, -11814, 53682),
            new Location(141528, 149909, -11814, 22020),
            new Location(141644, 150360, -11817, 13283),
            new Location(142048, 150695, -11815, 5929),
            new Location(141852, 151065, -11817, 27071),
            new Location(142408, 151211, -11815, 2402),
            new Location(142481, 151762, -11815, 12876),
            new Location(141929, 152193, -11815, 27511),
            new Location(142083, 151791, -11814, 47176),
            new Location(141435, 150402, -11814, 41798),
            new Location(140390, 151199, -11814, 50069),
            new Location(140557, 151849, -11814, 45293),
            new Location(140964, 153445, -11814, 56672),
            new Location(142851, 154109, -11814, 24920),
            new Location(142379, 154725, -11814, 30342),
            new Location(142816, 154712, -11814, 33193),
            new Location(142276, 154223, -11814, 33922),
            new Location(142459, 154490, -11814, 33184),
            new Location(142819, 154372, -11814, 21318),
            new Location(141157, 154541, -11814, 27090),
            new Location(141095, 150281, -11814, 55186));
    private static final Location PLACE_OF_TEARS = new Location(144298, 154420, -11854, 32767);
    private static final Location PLACE_OF_THE_GUIDE = new Location(144312, 154420, -11855);
    private static final Location OUTSIDE = new Location(149361, 172327, -945);

    private static final List<Location> PLACES_OF_THE_GOLEMS =
            List.of(new Location(140547, 151670, -11813, 32767), new Location(141941, 151684, -11813, 63371));
    private static final List<Location> GOALS_OF_THE_GOLEMS =
            List.of(new Location(142999, 151671, -11813), new Location(139494, 151668, -11813));
    private static final int NEAR_THE_GOAL = 100;
    private static final int SIGHT_OF_A_GOLEM = 300;
    private static final Duration A_LOOK = Duration.ofSeconds(2);
    private static final int CHANCE_TO_COMPLAIN = 5;

    private static final Set<TargetType> AREAS = Set.of(
            TargetType.AREA,
            TargetType.FRONT_AREA,
            TargetType.BEHIND_AREA,
            TargetType.AURA,
            TargetType.FRONT_AURA,
            TargetType.BEHIND_AURA);

    private static final int IMAGES = 10;
    private static final int HATE_OF_AN_IMAGE = 99_999;
    private static final int CHANCE_TO_CURE = 80;

    private static final ScriptState<Golem> GOLEMS = ScriptState.of(Golem.class, Golem::new);

    private final Caverns caverns;
    private final Timers timers;
    private final Spawns spawns;
    private final Movements movements;
    private final NpcAi ai;
    private final Speech speech;
    private final Scenes scenes;
    private final Death death;
    private final Drops drops;
    private final Parties parties;
    private final ReflectionScope<Run> dungeon;

    private enum Doing {
        HUNGRY,
        HAS_SEEN_FOOD,
        ON_ITS_WAY,
        ON_ITS_WAY_BACK
    }

    private static final class Golem {
        private Doing doing = Doing.HUNGRY;
        private int food;
        private Location placeOfTheFood;
        private Location wayBack;
    }

    private static final class Run {
        private final Pack monsters = new Pack();
        private int golemsThere;
        private List<Integer> images = List.of();
        private boolean wasInvincible;
        private final JointUse scales = new JointUse();

        private boolean isTheDoorOpen() {
            return golemsThere == PLACES_OF_THE_GOLEMS.size();
        }
    }

    CoralGarden(
            Reflections reflections,
            Caverns caverns,
            Timers timers,
            Spawns spawns,
            Movements movements,
            NpcAi ai,
            Speech speech,
            Scenes scenes,
            Death death,
            Drops drops,
            Parties parties) {
        dungeon = reflections.of(CrystalCaverns.TEMPLATE_ID, Run.class, Run::new);
        this.caverns = caverns;
        this.timers = timers;
        this.spawns = spawns;
        this.movements = movements;
        this.ai = ai;
        this.speech = speech;
        this.scenes = scenes;
        this.death = death;
        this.drops = drops;
        this.parties = parties;
    }

    @Override
    public void register(ScriptRegistration on) {
        dungeon.npc(on, GUIDE_INSIDE).talk(this::begin);
        dungeon.npc(on, MONSTERS).kill(kill -> monsterFell(kill.npc()));
        dungeon.npc(on, CRYSTALLINE_GOLEM).firstTalk(_ -> {});
        dungeon.npc(on, TEARS).attack(this::struck).skillSeen(this::cure).kill(this::slain);
    }

    private void begin(Talk talk) {
        final Npc guide = talk.npc();
        // Another player may have chosen a way while the page was open.
        if (!guide.isSpawned()) {
            return;
        }

        DOORS_OF_THE_GARDEN.forEach(door -> dungeon.openDoor(guide, door));
        dungeon.of(guide)
                .monsters
                .add(PLACES_OF_THE_MONSTERS.stream()
                        .map(place -> spawns.spawn(anyMonster(), place, guide.getInstanceId()))
                        .toList());
        spawns.despawn(guide);
    }

    private static int anyMonster() {
        return MONSTERS[ClockBridge.random().nextInt(MONSTERS.length)];
    }

    private void monsterFell(Npc monster) {
        if (!dungeon.of(monster).monsters.fell(monster)) {
            return;
        }

        final int reflection = monster.getInstanceId();
        spawns.spawn(TEARS, PLACE_OF_TEARS, reflection);
        PLACES_OF_THE_GOLEMS.forEach(place -> {
            final Npc golem = spawns.spawn(CRYSTALLINE_GOLEM, place, reflection);
            final TimerScope looks = timers.with(golem);
            looks.every(A_LOOK, () -> look(golem, looks));
        });
    }

    private void look(Npc golem, TimerScope looks) {
        final Golem state = GOLEMS.of(golem);
        final boolean hasArrived = ai.intentionOf(golem) == Intention.ACTIVE;
        switch (state.doing) {
            case HUNGRY -> lookForFood(golem, state);
            case HAS_SEEN_FOOD -> {
                state.wayBack = golem.getLocation();
                movements.moveTo(golem, state.placeOfTheFood);
                state.doing = Doing.ON_ITS_WAY;
            }
            case ON_ITS_WAY -> {
                // A fragment picked up and laid down again keeps its handle.
                if (!(World.findObject(state.food) instanceof GroundItem food)
                        || !food.getLocation().equals(state.placeOfTheFood)) {
                    movements.moveTo(golem, state.wayBack);
                    state.doing = Doing.ON_ITS_WAY_BACK;
                } else if (hasArrived) {
                    drops.takeAway(food);
                    rest(golem, state);
                    if (isThere(golem)) {
                        looks.cancelAll();
                        comeToTheGoal(golem);
                    }
                }
            }
            case ON_ITS_WAY_BACK -> {
                if (hasArrived) {
                    rest(golem, state);
                }
            }
        }
    }

    private void lookForFood(Npc golem, Golem state) {
        final GroundItem food = drops.nearest(golem, SIGHT_OF_A_GOLEM, CRYSTAL_FRAGMENT);
        if (food != null) {
            state.food = food.getObjectId();
            state.placeOfTheFood = food.getLocation();
            state.doing = Doing.HAS_SEEN_FOOD;
        } else if (ClockBridge.random().nextInt(100) < CHANCE_TO_COMPLAIN) {
            speech.sayInShoutChat(golem, NpcStringId.AH_I_M_HUNGRY);
        }
    }

    private void rest(Npc golem, Golem state) {
        movements.stay(golem);
        state.doing = Doing.HUNGRY;
    }

    private static boolean isThere(Npc golem) {
        return GOALS_OF_THE_GOLEMS.stream().anyMatch(goal -> golem.calculateDistance2D(goal) < NEAR_THE_GOAL);
    }

    private void comeToTheGoal(Npc golem) {
        Replication.emit(golem, SkillAnimationPlayed.of(golem, LOOK_OF_A_FED_GOLEM, 1, 1));
        final Run run = dungeon.of(golem);
        run.golemsThere++;
        if (run.isTheDoorOpen()) {
            dungeon.openDoor(golem, DOOR_OF_TEARS);
        }
    }

    private void struck(Attack attack) {
        final Npc tears = attack.npc();
        final Run run = dungeon.of(tears);
        if (!run.isTheDoorOpen()) {
            dungeon.leave(attack.player(), OUTSIDE);
            return;
        }

        final boolean imagesStand = !run.images.isEmpty();
        if (imagesStand && !isAimedAtAnArea(attack.skill())) {
            sendTheImagesAway(run);
        }
        defend(tears, attack.player(), imagesStand);
    }

    private static boolean isAimedAtAnArea(Skill skill) {
        return (skill != null) && AREAS.contains(skill.getTargetType());
    }

    /** @param imagesStood when she was struck: a blow that has sent them away calls no new ones */
    private void defend(Npc tears, Player striker, boolean imagesStood) {
        // The last blow is told after the death.
        if (tears.isDead()) {
            return;
        }

        final Run run = dungeon.of(tears);
        final double health = tears.getCurrentHp() / tears.getMaxHp();
        final int draw = ClockBridge.random().nextInt(1_000);
        if (!imagesStood && (health < 0.4) && (draw < 5)) {
            parties.partyOf(striker).forEach(scenes::loseTarget);
            run.images = callTheImages(tears);
        } else if (!run.wasInvincible && ((health < 0.1) || ((health < 0.15) && (draw > 994)))) {
            run.wasInvincible = true;
            death.prevent(tears);
        }
    }

    private List<Integer> callTheImages(Npc tears) {
        final Creature enemy = ai.enemyOf(tears);
        final Location place = new Location(tears.getX(), tears.getY(), tears.getZ());
        final List<Integer> images = new ArrayList<>(IMAGES);
        for (int i = 0; i < IMAGES; i++) {
            final Npc image = spawns.spawn(IMAGE_OF_TEARS, place, tears.getInstanceId());
            ai.attack(image, enemy, HATE_OF_AN_IMAGE);
            Health.setHp(image, tears.getCurrentHp());
            images.add(image.getObjectId());
        }
        return images;
    }

    private void sendTheImagesAway(Run run) {
        for (int handle : run.images) {
            if (World.findObject(handle) instanceof Npc image) {
                spawns.despawn(image);
            }
        }
        run.images = List.of();
    }

    private void cure(SkillSeen seen) {
        final Npc tears = seen.npc();
        final Player player = seen.caster();
        if ((seen.skill().getId() != WATER_DRAGON_SCALE)
                || !seen.targets().contains(tears)
                || !tears.isInvul()
                || ((player.getParty() == null) && !player.isGM())) {
            return;
        }

        final int users = parties.partyOf(player).size();
        if (dungeon.of(tears).scales.use(users) && (ClockBridge.random().nextInt(100) < CHANCE_TO_CURE)) {
            death.allow(tears);
        }
    }

    private void slain(Kill kill) {
        if (dungeon.of(kill.npc()).isTheDoorOpen()) {
            caverns.slain(dungeon, kill, CLEAR_CRYSTAL, PLACE_OF_THE_GUIDE);
        }
    }
}
