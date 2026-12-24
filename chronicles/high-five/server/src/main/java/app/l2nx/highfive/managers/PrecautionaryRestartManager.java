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
import app.l2nx.highfive.Shutdown;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.GrandBoss;
import app.l2nx.highfive.entity.actor.instance.RaidBoss;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.BackgroundTasks;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.playerevent.EventPlayers;
import java.lang.management.ManagementFactory;
import java.util.concurrent.TimeUnit;
import javax.management.Attribute;
import javax.management.AttributeList;
import javax.management.MBeanServer;
import javax.management.ObjectName;
import lombok.extern.slf4j.Slf4j;

/**
 * @author Mobius
 */
@Slf4j
@SingleWriter
public class PrecautionaryRestartManager {

    private static final String SYSTEM_CPU_LOAD_VAR = "SystemCpuLoad";
    private static final String PROCESS_CPU_LOAD_VAR = "ProcessCpuLoad";

    private boolean restarting;

    protected PrecautionaryRestartManager() {
        BackgroundTasks.scheduleWithFixedDelay(
                this::measure,
                ServerConfig.PRECAUTIONARY_RESTART_DELAY,
                ServerConfig.PRECAUTIONARY_RESTART_DELAY,
                TimeUnit.MILLISECONDS);
    }

    // Background: reads the JVM and the OS only; the restart decision looks at the world in a world pass.
    private void measure() {
        if (ServerConfig.PRECAUTIONARY_RESTART_CPU) {
            final double cpuLoad = getCpuLoad(SYSTEM_CPU_LOAD_VAR);
            if (cpuLoad > ServerConfig.PRECAUTIONARY_RESTART_PERCENTAGE) {
                final double processLoad = getCpuLoad(PROCESS_CPU_LOAD_VAR);
                WorldPartition.offer(() -> {
                    if (canRestart()) {
                        log.info("CPU usage over {}%.", ServerConfig.PRECAUTIONARY_RESTART_PERCENTAGE);
                        log.info("Server is using {}%.", processLoad);
                        restart();
                    }
                });
                return;
            }
        }

        if (ServerConfig.PRECAUTIONARY_RESTART_MEMORY
                && (getProcessRamLoad() > ServerConfig.PRECAUTIONARY_RESTART_PERCENTAGE)) {
            WorldPartition.offer(() -> {
                if (canRestart()) {
                    log.info("Memory usage over {}%.", ServerConfig.PRECAUTIONARY_RESTART_PERCENTAGE);
                    restart();
                }
            });
        }
    }

    private boolean canRestart() {
        return !restarting && !(ServerConfig.PRECAUTIONARY_RESTART_CHECKS && serverBizzy());
    }

    private static void restart() {
        World.broadcastToAllOnlinePlayers(ServerLineShown.announcing(ServerText.RESTART_IN_MINUTES)
                .number(10)
                .build());
        Shutdown.getInstance().startShutdown(null, 600, true);
    }

    private static double getCpuLoad(String var) {
        try {
            final MBeanServer mbs = ManagementFactory.getPlatformMBeanServer();
            final ObjectName name = ObjectName.getInstance("java.lang:type=OperatingSystem");
            final AttributeList list = mbs.getAttributes(name, new String[] {var});

            if (list.isEmpty()) {
                return 0;
            }

            final Attribute att = (Attribute) list.get(0);
            final Double value = (Double) att.getValue();
            if (value == -1) {
                return 0;
            }

            return (value * 1000) / 10d;
        } catch (Exception e) {
        }

        return 0;
    }

    private static double getProcessRamLoad() {
        final Runtime runTime = Runtime.getRuntime();
        final long totalMemory = runTime.maxMemory();
        final long usedMemory = totalMemory - ((totalMemory - runTime.totalMemory()) + runTime.freeMemory());
        return (usedMemory * 100) / totalMemory;
    }

    private boolean serverBizzy() {
        for (Castle castle : CastleManager.getInstance().getCastles()) {
            if ((castle != null) && castle.getSiege().isInProgress()) {
                return true;
            }
        }

        for (Fort fort : FortManager.getInstance().getForts()) {
            if ((fort != null) && fort.getSiege().isInProgress()) {
                return true;
            }
        }

        for (Player player : World.getPlayers()) {
            if ((player == null) || player.isInOfflineMode()) {
                continue;
            }

            if (OlympiadMatches.isInArena(player)) {
                return true;
            }

            if (EventPlayers.isOn(player)) {
                return true;
            }

            if (player.isInInstance()) {
                return true;
            }

            final WorldObject target = player.getTarget();
            if ((target instanceof RaidBoss) || (target instanceof GrandBoss)) {
                return true;
            }
        }

        return false;
    }

    public void restartEnabled() {
        WorldPartition.assertOwner();
        restarting = true;
    }

    public void restartAborted() {
        WorldPartition.assertOwner();
        restarting = false;
    }

    public static PrecautionaryRestartManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final PrecautionaryRestartManager INSTANCE = new PrecautionaryRestartManager();
    }
}
