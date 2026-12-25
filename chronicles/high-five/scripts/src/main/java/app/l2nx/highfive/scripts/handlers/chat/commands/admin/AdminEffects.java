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
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.actor.instance.Chest;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.mechanics.skill.AbnormalVisualEffect;
import app.l2nx.highfive.mechanics.skill.VisualEffects;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.DayTimeShown;
import app.l2nx.highfive.message.view.EarthquakeFelt;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.MusicPlayed;
import app.l2nx.highfive.message.view.RedSkyShown;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.view.EmitterSwitched;
import app.l2nx.highfive.sevensigns.SevenSignsSky;
import app.l2nx.highfive.sevensigns.view.SevenSignsSkyShown;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.StringTokenizer;
import java.util.function.Consumer;
import org.apache.commons.lang3.StringUtils;

/**
 * This class handles following admin commands:
 * <li>invis/invisible/vis/visible = makes yourself invisible or visible
 * <li>earthquake = causes an earthquake of a given intensity and duration around you
 * <li>bighead/shrinkhead = changes head size
 * <li>gmspeed = temporary Super Haste effect.
 * <li>para/unpara = paralyze/remove paralysis from target
 * <li>para_all/unpara_all = same as para/unpara, affects the whole world.
 * <li>changename = temporary change name
 * <li>clearteams/setteam_close/setteam = team related commands
 * <li>social = forces an Creature instance to broadcast social action packets.
 * <li>effect = forces an Creature instance to broadcast MSU packets.
 * <li>abnormal = force changes over an Creature instance's abnormal state.
 * <li>play_sound/play_sounds = Music broadcasting related commands
 * <li>atmosphere = sky change related commands.
 */
public class AdminEffects implements IAdminCommandHandler {
    private static final String[] ADMIN_COMMANDS = {
        "admin_invis",
        "admin_invisible",
        "admin_setinvis",
        "admin_vis",
        "admin_visible",
        "admin_invis_menu",
        "admin_earthquake",
        "admin_earthquake_menu",
        "admin_bighead",
        "admin_shrinkhead",
        "admin_unpara_all",
        "admin_para_all",
        "admin_unpara",
        "admin_para",
        "admin_unpara_all_menu",
        "admin_para_all_menu",
        "admin_unpara_menu",
        "admin_para_menu",
        "admin_clearteams",
        "admin_setteam_close",
        "admin_setteam",
        "admin_social",
        "admin_effect",
        "admin_effect_menu",
        "admin_ave_abnormal",
        "admin_ave_special",
        "admin_ave_event",
        "admin_social_menu",
        "admin_play_sounds",
        "admin_play_sound",
        "admin_atmosphere",
        "admin_atmosphere_menu",
        "admin_set_displayeffect",
        "admin_set_displayeffect_menu",
        "admin_event_trigger",
    };

    @Override
    public boolean onCommand(String commandValue, Player activeChar) {
        String command = commandValue;
        final StringTokenizer st = new StringTokenizer(command);
        st.nextToken();

        if (command.equals("admin_invis_menu")) {
            if (!activeChar.isInvisible()) {
                activeChar.setInvisible(true);
                activeChar.broadcastUserInfo();
                World.forEachVisibleObject(activeChar, Creature.class, target -> {
                    if ((target != null) && (target.getTarget() == activeChar)) {
                        target.setTarget(null);
                        target.abortAttack();
                        target.abortCast();
                        target.getAI().setIntentionIdle();
                    }
                });
                activeChar.sendSysMessage("Now, you cannot be seen.");
            } else {
                activeChar.setInvisible(false);
                activeChar.broadcastUserInfo();
                activeChar.sendSysMessage("Now, you can be seen.");
            }

            command = "";
            AdminHtml.showAdminHtml(activeChar, "gm_menu.htm");
        } else if (command.startsWith("admin_invis")) {
            activeChar.setInvisible(true);
            activeChar.broadcastUserInfo();
            World.forEachVisibleObject(activeChar, Creature.class, target -> {
                if ((target != null) && (target.getTarget() == activeChar)) {
                    target.setTarget(null);
                    target.abortAttack();
                    target.abortCast();
                    target.getAI().setIntentionIdle();
                }
            });
            activeChar.sendSysMessage("Now, you cannot be seen.");
        } else if (command.startsWith("admin_vis")) {
            activeChar.setInvisible(false);
            activeChar.broadcastUserInfo();
            activeChar.sendSysMessage("Now, you can be seen.");
        } else if (command.startsWith("admin_setinvis")) {
            if ((activeChar.getTarget() == null) || !activeChar.getTarget().isCreature()) {
                activeChar.tell(MessageKey.INVALID_TARGET);
                return false;
            }

            final Creature target = activeChar.getTarget().asCreature();
            target.setInvisible(!target.isInvisible());
            activeChar.sendSysMessage(
                    "You've made " + target.getName() + " " + (target.isInvisible() ? "invisible" : "visible") + ".");
            if (target.isPlayer()) {
                target.asPlayer().broadcastUserInfo();
            }
        } else if (command.startsWith("admin_earthquake")) {
            try {
                final String val1 = st.nextToken();
                final int intensity = Integer.parseInt(val1);
                final String val2 = st.nextToken();
                final int duration = Integer.parseInt(val2);
                Replication.emit(activeChar, EarthquakeFelt.at(activeChar, intensity, Duration.ofSeconds(duration)));
            } catch (Exception e) {
                activeChar.sendSysMessage("Usage: //earthquake <intensity> <duration>");
            }
        } else if (command.startsWith("admin_atmosphere")) {
            try {
                final String type = st.nextToken();
                final String state = st.nextToken();
                final int duration = Integer.parseInt(st.nextToken());
                adminAtmosphere(type, state, duration, activeChar);
            } catch (Exception ex) {
                activeChar.sendSysMessage("Usage: //atmosphere <signsky dawn|dusk>|<sky day|night|red> <duration>");
            }
        } else if (command.equals("admin_play_sounds")) {
            AdminHtml.showAdminHtml(activeChar, "songs/songs.htm");
        } else if (command.startsWith("admin_play_sounds")) {
            try {
                AdminHtml.showAdminHtml(activeChar, "songs/songs" + command.substring(18) + ".htm");
            } catch (StringIndexOutOfBoundsException e) {
                activeChar.sendSysMessage("Usage: //play_sounds <pagenumber>");
            }
        } else if (command.startsWith("admin_play_sound")) {
            try {
                playAdminSound(activeChar, command.substring(17));
            } catch (StringIndexOutOfBoundsException e) {
                activeChar.sendSysMessage("Usage: //play_sound <soundname>");
            }
        } else if (command.equals("admin_para_all")) {
            forEverybodyAround(activeChar, player -> {
                if (!player.isGM()) {
                    VisualEffects.start(player, true, AbnormalVisualEffect.PARALYZE);
                    player.setParalyzed(true);
                    player.startParalyze();
                }
            });
        } else if (command.equals("admin_unpara_all")) {
            forEverybodyAround(activeChar, player -> {
                VisualEffects.stop(player, true, AbnormalVisualEffect.PARALYZE);
                player.setParalyzed(false);
            });
        } else if (command.startsWith("admin_para")) // || command.startsWith("admin_para_menu"))
        {
            String type = "1";
            try {
                type = st.nextToken();
            } catch (Exception e) {
                // Managed bellow.
            }

            try {
                final WorldObject target = activeChar.getTarget();
                Creature creature = null;
                if (target.isCreature()) {
                    creature = target.asCreature();
                    if (type.equals("1")) {
                        VisualEffects.start(creature, true, AbnormalVisualEffect.PARALYZE);
                    } else {
                        VisualEffects.start(creature, true, AbnormalVisualEffect.FLESH_STONE);
                    }

                    creature.setParalyzed(true);
                    creature.startParalyze();
                }
            } catch (Exception e) {
                // Not important.
            }
        } else if (command.startsWith("admin_unpara")) // || command.startsWith("admin_unpara_menu"))
        {
            String type = "1";
            try {
                type = st.nextToken();
            } catch (Exception e) {
                // Managed bellow.
            }

            try {
                final WorldObject target = activeChar.getTarget();
                Creature creature = null;
                if (target.isCreature()) {
                    creature = target.asCreature();
                    if (type.equals("1")) {
                        VisualEffects.stop(creature, true, AbnormalVisualEffect.PARALYZE);
                    } else {
                        VisualEffects.stop(creature, true, AbnormalVisualEffect.FLESH_STONE);
                    }

                    creature.setParalyzed(false);
                }
            } catch (Exception e) {
                // Not important.
            }
        } else if (command.startsWith("admin_bighead")) {
            try {
                final WorldObject target = activeChar.getTarget();
                Creature creature = null;
                if (target.isCreature()) {
                    creature = target.asCreature();
                    VisualEffects.start(creature, true, AbnormalVisualEffect.BIG_HEAD);
                }
            } catch (Exception e) {
                // Not important.
            }
        } else if (command.startsWith("admin_shrinkhead")) {
            try {
                final WorldObject target = activeChar.getTarget();
                Creature creature = null;
                if (target.isCreature()) {
                    creature = target.asCreature();
                    VisualEffects.stop(creature, true, AbnormalVisualEffect.BIG_HEAD);
                }
            } catch (Exception e) {
                // Not important.
            }
        } else if (command.equals("admin_clearteams")) {
            forEverybodyAround(activeChar, player -> {
                Teams.set(player, Team.NONE);
                player.broadcastUserInfo();
            });
        } else if (command.startsWith("admin_setteam_close")) {
            try {
                final String val = st.nextToken();
                int radius = 400;
                if (st.hasMoreTokens()) {
                    radius = Integer.parseInt(st.nextToken());
                }

                final Team team = Team.valueOf(val.toUpperCase(Locale.ROOT));
                Crowd.<Player>each(
                        Kind.CROWD,
                        World.getVisibleObjectsInRange(activeChar, Player.class, radius),
                        player -> Teams.set(player, team),
                        () -> {});
            } catch (Exception e) {
                activeChar.sendSysMessage("Usage: //setteam_close <none|blue|red> [radius]");
            }
        } else if (command.startsWith("admin_setteam")) {
            try {
                final Team team = Team.valueOf(st.nextToken().toUpperCase(Locale.ROOT));
                Creature target = null;
                if (activeChar.getTarget().isCreature()) {
                    target = activeChar.getTarget().asCreature();
                } else {
                    return false;
                }

                Teams.set(target, team);
            } catch (Exception e) {
                activeChar.sendSysMessage("Usage: //setteam <none|blue|red>");
            }
        } else if (command.startsWith("admin_social")) {
            try {
                String target = null;
                WorldObject obj = activeChar.getTarget();
                if (st.countTokens() == 2) {
                    final int social = Integer.parseInt(st.nextToken());
                    target = st.nextToken();
                    if (target != null) {
                        final Player player = World.getPlayer(target);
                        if (player != null) {
                            if (performSocial(social, player, activeChar)) {
                                activeChar.sendMessage(player.getName() + " was affected by your request.");
                            }
                        } else {
                            try {
                                final int radius = Integer.parseInt(target);
                                World.forEachVisibleObjectInRange(
                                        activeChar,
                                        WorldObject.class,
                                        radius,
                                        object -> performSocial(social, object, activeChar));
                                activeChar.sendMessage(radius + " units radius affected by your request.");
                            } catch (NumberFormatException nbe) {
                                activeChar.sendSysMessage("Incorrect parameter");
                            }
                        }
                    }
                } else if (st.countTokens() == 1) {
                    final int social = Integer.parseInt(st.nextToken());
                    if (obj == null) {
                        obj = activeChar;
                    }

                    if (performSocial(social, obj, activeChar)) {
                        activeChar.sendMessage(obj.getName() + " was affected by your request.");
                    } else {
                        activeChar.tell(MessageKey.NOTHING_HAPPENED);
                    }
                } else if (!command.contains("menu")) {
                    activeChar.sendSysMessage("Usage: //social <social_id> [player_name|radius]");
                }
            } catch (Exception e) {
                // Not important.
            }
        } else if (command.startsWith("admin_ave_abnormal")
                || command.startsWith("admin_ave_special")
                || command.startsWith("admin_ave_event")) {
            if (st.countTokens() > 0) {
                final String param1 = st.nextToken();
                AbnormalVisualEffect ave;

                try {
                    ave = AbnormalVisualEffect.valueOf(param1);
                } catch (Exception e) {
                    return false;
                }

                int radius = 0;
                String param2 = null;
                if (st.countTokens() == 1) {
                    param2 = st.nextToken();
                    if (StringUtils.isNumeric(param2)) {
                        radius = Integer.parseInt(param2);
                    }
                }

                if (radius > 0) {
                    World.forEachVisibleObjectInRange(
                            activeChar, WorldObject.class, radius, object -> performAbnormalVisualEffect(ave, object));
                    activeChar.sendSysMessage("Affected all characters in radius " + param2 + " by " + param1
                            + " abnormal visual effect.");
                } else {
                    final WorldObject obj = activeChar.getTarget() != null ? activeChar.getTarget() : activeChar;
                    if (performAbnormalVisualEffect(ave, obj)) {
                        activeChar.sendMessage(obj.getName() + " affected by " + param1 + " abnormal visual effect.");
                    } else {
                        activeChar.tell(MessageKey.NOTHING_HAPPENED);
                    }
                }
            } else {
                activeChar.sendSysMessage(
                        "Usage: //" + command.replace("admin_", "") + " <AbnormalVisualEffect> [radius]");
            }
        } else if (command.startsWith("admin_effect")) {
            try {
                WorldObject obj = activeChar.getTarget();
                int level = 1;
                int hittime = 1;
                final int skill = Integer.parseInt(st.nextToken());
                if (st.hasMoreTokens()) {
                    level = Integer.parseInt(st.nextToken());
                }

                if (st.hasMoreTokens()) {
                    hittime = Integer.parseInt(st.nextToken());
                }

                if (obj == null) {
                    obj = activeChar;
                }

                if (!obj.isCreature()) {
                    activeChar.tell(MessageKey.INVALID_TARGET);
                } else {
                    final Creature target = obj.asCreature();
                    Replication.emit(target, SkillAnimationPlayed.of(target, activeChar, skill, level, hittime));
                    activeChar.sendMessage(
                            obj.getName() + " performs MSU " + skill + "/" + level + " by your request.");
                }
            } catch (Exception e) {
                activeChar.sendSysMessage("Usage: //effect skill [level | level hittime]");
            }
        } else if (command.startsWith("admin_set_displayeffect")) {
            final WorldObject target = activeChar.getTarget();
            if (!(target instanceof Npc)) {
                activeChar.tell(MessageKey.INVALID_TARGET);
                return false;
            }

            final Npc npc = target.asNpc();
            try {
                final String type = st.nextToken();
                final int diplayeffect = Integer.parseInt(type);
                npc.setDisplayEffect(diplayeffect);
            } catch (Exception e) {
                activeChar.sendSysMessage("Usage: //set_displayeffect <id>");
            }
        } else if (command.startsWith("admin_event_trigger")) {
            try {
                final int triggerId = Integer.parseInt(st.nextToken());
                final boolean enable = Boolean.parseBoolean(st.nextToken());
                final EmitterSwitched trigger = new EmitterSwitched(triggerId, enable);
                activeChar.tell(trigger);
                Replication.tell(World.getVisibleObjects(activeChar, Player.class), trigger);
            } catch (Exception e) {
                activeChar.sendSysMessage("Usage: //event_trigger id [true | false]");
            }
        }

        if (command.contains("menu") || command.contains("ave_")) {
            showMainPage(activeChar, command);
        }

        return true;
    }

    /**
     * @param ave the abnormal visual effect
     * @param target the target
     * @return {@code true} if target's abnormal state was affected, {@code false} otherwise.
     */
    private boolean performAbnormalVisualEffect(AbnormalVisualEffect ave, WorldObject target) {
        if (target.isCreature()) {
            final Creature creature = target.asCreature();
            if (VisualEffects.has(creature, ave)) {
                VisualEffects.stop(creature, true, ave);
            } else {
                VisualEffects.start(creature, true, ave);
            }

            return true;
        }

        return false;
    }

    private boolean performSocial(int action, WorldObject target, Player activeChar) {
        try {
            if (target.isCreature()) {
                if (target instanceof Chest) {
                    activeChar.tell(MessageKey.NOTHING_HAPPENED);
                    return false;
                }

                if ((target instanceof Npc) && ((action < 1) || (action > 3))) {
                    activeChar.tell(MessageKey.NOTHING_HAPPENED);
                    return false;
                }

                if (target.isPlayer() && ((action < 2) || ((action > 18) && (action != GestureShown.LEVEL_UP)))) {
                    activeChar.tell(MessageKey.NOTHING_HAPPENED);
                    return false;
                }

                final Creature creature = target.asCreature();
                Replication.emit(creature, GestureShown.of(creature, action));
            } else {
                return false;
            }
        } catch (Exception e) {
            // Not important.
        }

        return true;
    }

    /**
     * @param type - atmosphere type (signssky,sky)
     * @param state - atmosphere state(night,day)
     * @param duration
     * @param activeChar
     */
    private void adminAtmosphere(String type, String state, int duration, Player activeChar) {
        if (type.equals("signsky")) {
            if (state.equals("dawn")) {
                World.broadcastToAllOnlinePlayers(new SevenSignsSkyShown(SevenSignsSky.DAWN));
            } else if (state.equals("dusk")) {
                World.broadcastToAllOnlinePlayers(new SevenSignsSkyShown(SevenSignsSky.DUSK));
            }
        } else if (type.equals("sky")) {
            if (state.equals("night")) {
                World.broadcastToAllOnlinePlayers(new DayTimeShown(true));
            } else if (state.equals("day")) {
                World.broadcastToAllOnlinePlayers(new DayTimeShown(false));
            } else if (state.equals("red")) {
                World.broadcastToAllOnlinePlayers(new RedSkyShown(Duration.ofSeconds((duration == 0) ? 10 : duration)));
            }
        } else {
            activeChar.sendSysMessage("Usage: //atmosphere <signsky dawn|dusk>|<sky day|night|red> <duration>");
        }
    }

    private void playAdminSound(Player activeChar, String sound) {
        Replication.emit(activeChar, new MusicPlayed(sound));
        activeChar.sendSysMessage("Playing " + sound + ".");
    }

    private static void forEverybodyAround(Player activeChar, Consumer<Player> work) {
        final List<Player> crowd = new ArrayList<>();
        World.forEachVisibleObject(activeChar, Player.class, crowd::add);
        Crowd.each(Kind.CROWD, crowd, work, () -> {});
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }

    private void showMainPage(Player activeChar, String command) {
        String filename = "effects_menu";
        if (command.contains("ave_abnormal")) {
            filename = "ave_abnormal";
        } else if (command.contains("ave_special")) {
            filename = "ave_special";
        } else if (command.contains("ave_event")) {
            filename = "ave_event";
        } else if (command.contains("social")) {
            filename = "social";
        }

        AdminHtml.showAdminHtml(activeChar, filename + ".htm");
    }
}
