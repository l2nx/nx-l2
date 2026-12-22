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
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.chat.ChatService;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.config.custom.AutoPlayConfig;
import app.l2nx.highfive.config.custom.CaptchaConfig;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.TeleportWhereType;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.mechanics.captcha.Captcha;
import app.l2nx.highfive.mechanics.captcha.ImageData;
import app.l2nx.highfive.mechanics.punishment.PunishmentAffect;
import app.l2nx.highfive.mechanics.punishment.PunishmentTask;
import app.l2nx.highfive.mechanics.punishment.PunishmentType;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.network.protocol.p267.serverpackets.LeaveWorld;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeCrest;
import app.l2nx.highfive.partition.BackgroundTasks;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.DDSConverter;
import app.l2nx.highfive.util.MathUtil;
import it.unimi.dsi.fastutil.ints.Int2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2LongMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;

/**
 * @author Skache
 */
@Slf4j
@SingleWriter
public class CaptchaManager {

    private static final int MAX_JAIL_TIME = 24 * 60; // minutes
    private static final int WINDOW_DELAY = 3;

    private final Int2IntMap jailCounts = new Int2IntLinkedOpenHashMap();
    private final Int2IntMap retryCounts = new Int2IntLinkedOpenHashMap();
    private final Int2LongMap lastJailTimes = new Int2LongLinkedOpenHashMap();
    private final Int2IntMap monsterCounter = new Int2IntLinkedOpenHashMap();
    private final Int2LongMap lastKillTime = new Int2LongLinkedOpenHashMap();
    private final Int2ObjectMap<Future<?>> beginValidation = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectMap<PlayerData> validation = new Int2ObjectLinkedOpenHashMap<>();
    private Map<Integer, ImageData> images;
    private int usedId = 0;
    private boolean rebuildingImages = false;

    public class PlayerData {
        public PlayerData() {
            firstWindow = true;
        }

        public boolean firstWindow;
        public BufferedImage image;
        public String captchaText = "";
        public int captchaId = 0;
    }

    protected CaptchaManager() {
        if (CaptchaConfig.ENABLE_CAPTCHA) {
            images = Captcha.getInstance().createImageList();
            log.info("Enabled.");
        }
    }

    CaptchaManager(Map<Integer, ImageData> images) {
        this.images = images;
    }

    Map<Integer, ImageData> images() {
        return images;
    }

    public void updateCounter(Creature player, Creature monster) {
        WorldPartition.assertOwner();
        if (!CaptchaConfig.ENABLE_CAPTCHA) {
            return;
        }

        if (!(player instanceof Player) || !(monster instanceof Monster)) {
            return;
        }

        final Player killer = player.controller();
        if (AutoPlayConfig.ENABLE_AUTO_PLAY && killer.isAutoPlaying()) {
            return;
        }

        if (validation.get(killer.getObjectId()) != null) {
            return;
        }

        if (CaptchaConfig.KILL_COUNTER_RESET) {
            final long currentTime = ClockBridge.gameMillis();
            final long previousKillTime = lastKillTime.getOrDefault(killer.getObjectId(), currentTime);
            if ((currentTime - previousKillTime) > CaptchaConfig.KILL_COUNTER_RESET_TIME) {
                monsterCounter.put(killer.getObjectId(), 0);
            }

            lastKillTime.put(killer.getObjectId(), currentTime);
        }

        final int count = monsterCounter.get(killer.getObjectId()) + 1;

        final int next = CaptchaConfig.KILL_COUNTER_RANDOMIZATION > 0
                ? ClockBridge.random().nextInt(CaptchaConfig.KILL_COUNTER_RANDOMIZATION)
                : 0;
        if ((CaptchaConfig.KILL_COUNTER + next) < count) {
            validationTasks(killer);
            monsterCounter.remove(killer.getObjectId());
        } else {
            monsterCounter.put(killer.getObjectId(), count);
        }
    }

    public void preValidationWindow(Player player) {
        WorldPartition.assertOwner();
        retryCounts.put(player.getObjectId(), 0);
        final HtmlDialog html = new HtmlDialog(1);
        final StringBuilder sb = new StringBuilder();
        sb.append("<html>");
        sb.append("<title>Bot Protection</title>");
        sb.append("<body><center><br><br><img src=\"L2UI_CH3.herotower_deco\" width=\"256\" height=\"32\">");
        sb.append(
                "<br><br><font color=\"a2a0a2\">If such window appears it means server suspect,<br1>that you may using"
                        + " cheating software.</font>");
        sb.append("<br><br><font color=\"b09979\">If given answer results are incorrect or no action is made character"
                + " will be punished instantly.</font>");
        sb.append("<br><br><button value=\"CONTINUE\" action=\"bypass report_continue\" width=\"100\" height=\"27\""
                + " back=\"L2UI_CT1.Button_DF_Down\" fore=\"L2UI_CT1.Button_DF\">");
        sb.append("</center></body>");
        sb.append("</html>");
        html.setHtml(sb.toString());
        player.showHtml(html);
    }

    private void validationWindow(Player player) {
        final PlayerData data = validation.get(player.getObjectId());
        final HtmlDialog html = new HtmlDialog(1);
        final StringBuilder sb = new StringBuilder();
        sb.append("<html>");
        sb.append("<title>Bot Protection</title>");
        sb.append("<body><center><br><br><img src=\"L2UI_CH3.herotower_deco\" width=\"256\" height=\"32\">");
        sb.append("<br><br><font color=\"a2a0a2\">in order to prove you are a human being<br1>you've to</font> <font"
                + " color=\"b09979\">enter the code from picture:</font>");

        sb.append("<br><br><img src=\"Crest.crest_" + ServerConfig.SERVER_ID + "_" + data.captchaId
                + "\" width=256 height=64></td></tr>");
        sb.append("<br>");
        sb.append("<br><br><edit var=\"answer\" width=110>");
        sb.append("<br><button value=\"Confirm\" action=\"bypass -h report_ $answer\" width=\"100\" height=\"27\""
                + " back=\"L2UI_CT1.Button_DF_Down\" fore=\"L2UI_CT1.Button_DF\"><br/>");
        sb.append("</center></body>");
        sb.append("</html>");

        html.setHtml(sb.toString());
        player.showHtml(html);
        QuestSound soundToPlay = QuestSound.SKILLSOUND_HORROR_1;
        player.tell(soundToPlay.getEvent());
    }

    public void punishmentWindow(Player player) {
        WorldPartition.assertOwner();
        final HtmlDialog html = new HtmlDialog(1);
        final StringBuilder sb = new StringBuilder();
        sb.append("<html>");
        sb.append("<title>Bot Protection</title>");
        sb.append("<body><center><br><br><img src=\"L2UI_CH3.herotower_deco\" width=\"256\" height=\"32\">");
        sb.append("<br><br><font color=\"a2a0a2\">If such window appears, it means character haven't passed through"
                + " prevention system.");
        sb.append("<br><br><font color=\"b09979\">In such case character get moved to nearest town.</font>");
        sb.append("</center></body>");
        sb.append("</html>");
        html.setHtml(sb.toString());
        player.showHtml(html);
    }

    public void validationTasks(Player player) {
        WorldPartition.assertOwner();
        final PlayerData data = new PlayerData();
        Captcha.getInstance().generateCaptcha(data, player);
        data.image = images.get(usedId).image;
        data.captchaId = images.get(usedId).captchaID;
        data.captchaText = images.get(usedId).captchaText;
        final PledgeCrest packet = new PledgeCrest(
                data.captchaId, DDSConverter.convertToDDS(data.image).array());
        player.sendPacket(packet);
        usedId++;

        if (usedId == 998) {
            usedId = 0;
            rebuildImages();
        }

        validation.put(player.getObjectId(), data);

        final Future<?> newTask = WorldPartition.loop()
                .schedule(new ReportCheckTask(player), CaptchaConfig.VALIDATION_TIME * 1000, TimeUnit.MILLISECONDS);
        WorldPartition.loop().schedule(new countdown(player, CaptchaConfig.VALIDATION_TIME), 0, TimeUnit.MILLISECONDS);
        beginValidation.put(player.getObjectId(), newTask);
    }

    // A thousand images take far longer than a world pass: they are drawn in the background and swapped in by a pass.
    void rebuildImages() {
        if (rebuildingImages) {
            return;
        }

        rebuildingImages = true;
        try {
            BackgroundTasks.execute(() -> {
                final Map<Integer, ImageData> images;
                try {
                    images = Captcha.getInstance().createImageList();
                } catch (RuntimeException e) {
                    log.warn("Could not rebuild the captcha images, the current ones stay in use.", e);
                    WorldPartition.offer(() -> rebuildingImages = false);
                    return;
                }

                WorldPartition.offer(() -> {
                    this.images = images;
                    rebuildingImages = false;
                });
            });
        } catch (RejectedExecutionException e) {
            rebuildingImages = false;
            log.debug("Not rebuilding the captcha images: the server is stopping.");
        }
    }

    protected void banPunishment(Player player) {
        validation.remove(player.getObjectId());
        beginValidation.get(player.getObjectId()).cancel(true);
        beginValidation.remove(player.getObjectId());

        switch (CaptchaConfig.PUNISHMENT) {
            case 0: {
                player.stopMove(null);
                player.teleToLocation(TeleportWhereType.TOWN);
                punishmentWindow(player);
                QuestSound soundForTeleport = QuestSound.ITEMSOUND_QUEST_GIVEUP;
                player.tell(soundForTeleport.getEvent());
                GmListTable.getInstance()
                        .getAllGms(true)
                        .forEach(gm -> ChatService.notice(
                                gm, ChatType.ALLIANCE, "Punishment", player.getName() + " has been teleported."));
                log.warn("{}[TELEPORT] Wrong Captcha maybe boting?", player);
                break;
            }
            case 1: {
                if (player.isOnline()) {
                    Disconnection.of(player).dropWith(LeaveWorld.STATIC_PACKET);
                    GmListTable.getInstance()
                            .getAllGms(true)
                            .forEach(gm -> ChatService.notice(
                                    gm, ChatType.ALLIANCE, "Punishment", player.getName() + " has been kicked."));
                    log.warn("{}[KICK] Wrong Captcha maybe boting?", player);
                    return;
                }
                break;
            }
            case 2: {
                applyJailPunishment(player);
                QuestSound soundForJail = QuestSound.ETCSOUND_ELROKI_SONG_FULL;
                player.tell(soundForJail.getEvent());
                GmListTable.getInstance()
                        .getAllGms(true)
                        .forEach(gm -> ChatService.notice(
                                gm, ChatType.ALLIANCE, "Punishment", player.getName() + " has been jailed."));
                log.warn("{}[JAIL] Wrong Captcha maybe boting?", player);
                break;
            }
            case 3: {
                changeAccessLevel(player);
                GmListTable.getInstance()
                        .getAllGms(true)
                        .forEach(gm -> ChatService.notice(
                                gm, ChatType.ALLIANCE, "Punishment", player.getName() + " has been banned."));
                log.warn("{}[BAN] Wrong Captcha maybe boting?", player);
                break;
            }
        }

        player.tell(ServerText.CAPTCHA_FAILED);
    }

    private int getPlayerJailCount(Player player) {
        return jailCounts.getOrDefault(player.getObjectId(), 0);
    }

    private void incrementPlayerJailCount(Player player) {
        jailCounts.put(player.getObjectId(), getPlayerJailCount(player) + 1);
    }

    private void applyJailPunishment(Player player) {
        if (player.isOnline()) {
            final long currentTime = ClockBridge.wallMillis();
            int jailTime;

            if (CaptchaConfig.DOUBLE_JAIL_TIME) {
                final long lastJailTime = lastJailTimes.getOrDefault(player.getObjectId(), 0L);
                final int previousJailCount = getPlayerJailCount(player);

                // Jail history older than 24 hours resets the doubling.
                if ((currentTime - lastJailTime) >= TimeUnit.HOURS.toMillis(24)) {
                    jailTime = CaptchaConfig.JAIL_TIME;
                } else {
                    jailTime =
                            Math.min((int) MathUtil.pow(2, previousJailCount) * CaptchaConfig.JAIL_TIME, MAX_JAIL_TIME);
                }

                incrementPlayerJailCount(player);

                WorldPartition.loop()
                        .schedule(() -> player.tell(ServerText.CAPTCHA_JAIL_WARNING), 2000, TimeUnit.MILLISECONDS);
            } else {
                jailTime = CaptchaConfig.JAIL_TIME;
            }

            final long punishmentTime;
            if (jailTime == 0) {
                punishmentTime = 0;
            } else {
                punishmentTime = currentTime + TimeUnit.MINUTES.toMillis(jailTime);
            }

            final PunishmentTask punishmentTask = new PunishmentTask(
                    player.getObjectId(),
                    PunishmentAffect.CHARACTER,
                    PunishmentType.JAIL,
                    punishmentTime,
                    "Bot Protection",
                    "System");
            PunishmentManager.getInstance().startPunishment(punishmentTask);

            if (jailTime != 0) {
                lastJailTimes.put(player.getObjectId(), currentTime);
                if (CaptchaConfig.DOUBLE_JAIL_TIME) {
                    lastJailTimes.put(player.getObjectId(), currentTime);
                }
            }
        }
    }

    private static void changeAccessLevel(Player player) {
        if (player.isOnline()) {
            final PunishmentTask punishmentTask = new PunishmentTask(
                    player.getObjectId(),
                    PunishmentAffect.CHARACTER,
                    PunishmentType.BAN,
                    0,
                    "Bot Protection",
                    "System");
            PunishmentManager.getInstance().startPunishment(punishmentTask);
        }
    }

    public void open(Player player) {
        WorldPartition.assertOwner();
        if (validation.containsKey(player.getObjectId())) {
            validationWindow(player);
            validation.get(player.getObjectId()).firstWindow = false;
        }
    }

    /** @param code as typed, {@code null} for an empty answer */
    public void answer(Player player, String code) {
        WorldPartition.assertOwner();
        final PlayerData data = validation.get(player.getObjectId());
        if (data == null) {
            return;
        }

        if ((code == null) || !code.equalsIgnoreCase(data.captchaText)) {
            int retries = retryCounts.getOrDefault(player.getObjectId(), 0) + 1;
            retryCounts.put(player.getObjectId(), retries);

            if (retries >= CaptchaConfig.CAPTCHA_ATTEMPTS) {
                banPunishment(player);
            } else {
                player.tell(ServerTextShown.builder(ServerText.CAPTCHA_WRONG_CODE)
                        .number(CaptchaConfig.CAPTCHA_ATTEMPTS - retries)
                        .build());
                validationWindow(player);

                player.tell(QuestSound.ITEMSOUND_BROKEN_KEY.getEvent());
            }
        } else {
            player.tell(ServerText.CAPTCHA_PASSED);
            validation.remove(player.getObjectId());
            beginValidation.get(player.getObjectId()).cancel(true);
            beginValidation.remove(player.getObjectId());

            player.tell(QuestSound.ITEMSOUND_SOW_SUCCESS.getEvent());
        }
    }

    protected class countdown implements Runnable {
        private final Player player;
        private final int time;

        public countdown(Player player, int time) {
            this.time = time;
            this.player = player;
        }

        @Override
        public void run() {
            if (player.isOnline()) {
                if (validation.containsKey(player.getObjectId()) && validation.get(player.getObjectId()).firstWindow) {
                    if ((time % WINDOW_DELAY) == 0) {
                        preValidationWindow(player);
                    }
                }

                switch (time) {
                    case 300:
                    case 240:
                    case 180:
                    case 120:
                    case 60: {
                        player.tell(ServerTextShown.builder(ServerText.CAPTCHA_MINUTES_LEFT)
                                .number(time / 60)
                                .build());
                        break;
                    }
                    case 30:
                    case 10:
                    case 5:
                    case 4:
                    case 3:
                    case 2:
                    case 1: {
                        player.tell(ServerTextShown.builder(ServerText.CAPTCHA_SECONDS_LEFT)
                                .number(time)
                                .build());
                        break;
                    }
                }

                if ((time > 1) && validation.containsKey(player.getObjectId())) {
                    WorldPartition.loop().schedule(new countdown(player, time - 1), 1000, TimeUnit.MILLISECONDS);
                }
            }
        }
    }

    public void captchaSuccessfull(Player player) {
        WorldPartition.assertOwner();
        if (validation.get(player.getObjectId()) != null) {
            validation.remove(player.getObjectId());
        }
    }

    public boolean isAlredyInReportMode(Player player) {
        WorldPartition.assertOwner();
        return validation.get(player.getObjectId()) != null;
    }

    private class ReportCheckTask implements Runnable {
        private final Player player;

        public ReportCheckTask(Player player) {
            this.player = player;
        }

        @Override
        public void run() {
            if (validation.get(player.getObjectId()) != null) {
                banPunishment(player);
            }
        }
    }

    public static CaptchaManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final CaptchaManager INSTANCE = new CaptchaManager();
    }
}
