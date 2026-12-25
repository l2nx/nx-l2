/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.config;

import app.l2nx.highfive.data.xml.IXmlReader;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.net.URI;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.HexFormat;
import java.util.List;
import java.util.Properties;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * This class loads all the server related configurations.
 * @author Mobius
 */
@Slf4j
public class ServerConfig {

    private static final String IPCONFIG_FILE = "./config/ipconfig.xml";
    private static final String CHAT_FILTER_FILE = "./config/chatfilter.txt";
    private static final String HEXID_FILE = "./config/hexid.txt";
    private static final URI EXTERNAL_ADDRESS_SITE = URI.create("https://checkip.amazonaws.com");
    private static final int EXTERNAL_ADDRESS_TIMEOUT_MILLIS = 3_000;

    public static File DATAPACK_ROOT;
    public static List<String> GAME_SERVER_SUBNETS;
    public static List<String> GAME_SERVER_HOSTS;

    public static List<String> FILTER_LIST;
    public static int SERVER_ID;
    public static byte[] HEX_ID;

    /** At the start. A reload leaves alone what is read here: the folder, the addresses and the id. */
    public static void load() {
        try {
            DATAPACK_ROOT = new File(GameSettings.DATAPACK.get().folder()).getCanonicalFile();
        } catch (IOException e) {
            throw new UncheckedIOException("The datapack has no folder that can be read", e);
        }

        final IPConfigData ipConfigData = new IPConfigData();
        GAME_SERVER_SUBNETS = ipConfigData.getSubnets();
        GAME_SERVER_HOSTS = ipConfigData.getHosts();

        try {
            FILTER_LIST = readChatFilter();
            log.info("Loaded {} Filter Words.", FILTER_LIST.size());
        } catch (IOException e) {
            log.warn("Error while loading chat filter words!", e);
        }

        loadHexid();
    }

    /** The site may be silent for ever, and the server must start without it. */
    static String externalAddress(URI site, int timeoutMillis) {
        try {
            final URLConnection request = site.toURL().openConnection();
            request.setConnectTimeout(timeoutMillis);
            request.setReadTimeout(timeoutMillis);
            try (BufferedReader in =
                    new BufferedReader(new InputStreamReader(request.getInputStream(), StandardCharsets.US_ASCII))) {
                return InetAddress.ofLiteral(String.valueOf(in.readLine())).getHostAddress();
            }
        } catch (IOException | IllegalArgumentException e) {
            log.warn(
                    "The external address of this server is not known ({}), players from outside cannot enter. Copy"
                            + " config/default-ipconfig.xml to config/ipconfig.xml and write the address into"
                            + " <gameserver address=\"...\">.",
                    e.getMessage());
            return "127.0.0.1";
        }
    }

    static List<String> readChatFilter() throws IOException {
        try (Stream<String> lines = Files.lines(Paths.get(CHAT_FILTER_FILE), StandardCharsets.UTF_8)) {
            return lines.map(String::trim)
                    .filter(line -> (!line.isEmpty() && (line.charAt(0) != '#')))
                    .toList();
        } catch (UncheckedIOException e) {
            throw new IOException(CHAT_FILTER_FILE + " is no UTF-8 text", e);
        }
    }

    private static void loadHexid() {
        loadHexid(HEXID_FILE);
    }

    /**
     * Loads the server id and the hex id the login server registered this game server under. Without a valid file both
     * stay unset: the game server asks for the id of its settings with a newly generated hex id, as on its first start.
     */
    static void loadHexid(String fileName) {
        SERVER_ID = 0;
        HEX_ID = null;
        if (!new File(fileName).exists()) {
            log.info("No HexID file {}: the game server registers on login with a new hex id.", fileName);
            return;
        }

        final ConfigReader stored = new ConfigReader(fileName);
        final String serverId = stored.getValue("ServerID");
        final String hexId = stored.getValue("HexID");
        if ((serverId == null) || (hexId == null)) {
            log.info(
                    "The HexID file {} lacks ServerID or HexID: the game server registers on login with a new hex id.",
                    fileName);
            return;
        }

        try {
            final int id = Integer.parseInt(serverId.trim());
            final byte[] hex = HexFormat.of().parseHex(hexId.trim());
            if (hex.length == 0) {
                throw new IllegalArgumentException("the hex id is empty");
            }
            SERVER_ID = id;
            HEX_ID = hex;
        } catch (IllegalArgumentException e) {
            // A hexid.txt written by L2J Mobius holds a signed BigInteger: odd length or a minus sign fail here.
            log.info(
                    "The HexID file {} is not a server id with an even-length hex id ({}): the game server registers"
                            + " on login with a new hex id.",
                    fileName,
                    e.getMessage());
        }
    }

    /** Skips the write when the file already holds these values. */
    public static void saveHexid(int serverId, String hexId) {
        saveHexid(serverId, hexId, HEXID_FILE);
    }

    static void saveHexid(int serverId, String hexId, String fileName) {
        // The client key packet and the captcha crests read the id now, not after the next start.
        SERVER_ID = serverId;
        HEX_ID = HexFormat.of().parseHex(hexId);
        final File file = new File(fileName);
        if (file.exists()) {
            final ConfigReader stored = new ConfigReader(fileName);
            if (String.valueOf(serverId).equals(stored.getValue("ServerID"))
                    && hexId.equals(stored.getValue("HexID"))) {
                return;
            }
        }

        final Properties hexSetting = new Properties();
        hexSetting.setProperty("ServerID", String.valueOf(serverId));
        hexSetting.setProperty("HexID", hexId);
        try (OutputStream out = new FileOutputStream(file)) {
            hexSetting.store(out, "The HexId to Auth into LoginServer");
            log.info("Saved the HexID file {} for server id {}.", fileName, serverId);
        } catch (IOException e) {
            log.warn("Failed to save the HexID file {}.", fileName, e);
        }
    }

    @Slf4j
    private static class IPConfigData implements IXmlReader {
        private final List<String> subnets = new ArrayList<>(5);
        private final List<String> hosts = new ArrayList<>(5);

        public IPConfigData() {
            load();
        }

        @Override
        public void load() {
            final File file = new File(IPCONFIG_FILE);
            if (file.exists()) {
                log.info("Network Config: ipconfig.xml exists, using manual configuration...");
                parseFile(new File(IPCONFIG_FILE));
            } else {
                log.info("Network Config: ipconfig.xml does not exist, using automatic configuration...");
                autoIpConfig();
            }
        }

        @Override
        public void parseDocument(Document document, File file) {
            NamedNodeMap attrs;
            for (Node n = document.getFirstChild(); n != null; n = n.getNextSibling()) {
                if ("gameserver".equalsIgnoreCase(n.getNodeName())) {
                    for (Node d = n.getFirstChild(); d != null; d = d.getNextSibling()) {
                        if ("define".equalsIgnoreCase(d.getNodeName())) {
                            attrs = d.getAttributes();
                            subnets.add(attrs.getNamedItem("subnet").getNodeValue());
                            hosts.add(attrs.getNamedItem("address").getNodeValue());

                            if (hosts.size() != subnets.size()) {
                                log.warn(
                                        "Failed to Load {} File - subnets does not match server addresses.",
                                        IPCONFIG_FILE);
                            }
                        }
                    }

                    final Node att = n.getAttributes().getNamedItem("address");
                    if (att == null) {
                        log.warn("Failed to load {} file - default server address is missing.", IPCONFIG_FILE);
                        hosts.add("127.0.0.1");
                    } else {
                        hosts.add(att.getNodeValue());
                    }

                    subnets.add("0.0.0.0/0");
                }
            }
        }

        protected void autoIpConfig() {
            final String externalIp = externalAddress(EXTERNAL_ADDRESS_SITE, EXTERNAL_ADDRESS_TIMEOUT_MILLIS);
            try {
                final Enumeration<NetworkInterface> niList = NetworkInterface.getNetworkInterfaces();
                while (niList.hasMoreElements()) {
                    final NetworkInterface ni = niList.nextElement();
                    if (!ni.isUp() || ni.isVirtual()) {
                        continue;
                    }

                    if (!ni.isLoopback()
                            && ((ni.getHardwareAddress() == null) || (ni.getHardwareAddress().length != 6))) {
                        continue;
                    }

                    for (InterfaceAddress ia : ni.getInterfaceAddresses()) {
                        if (ia.getAddress() instanceof Inet6Address) {
                            continue;
                        }

                        final String hostAddress = ia.getAddress().getHostAddress();
                        final int subnetPrefixLength = ia.getNetworkPrefixLength();
                        final int subnetMaskInt = IntStream.rangeClosed(1, subnetPrefixLength)
                                        .reduce((r, _) -> (r << 1) + 1)
                                        .orElse(0)
                                << (32 - subnetPrefixLength);
                        final int hostAddressInt = Arrays.stream(hostAddress.split("\\."))
                                .mapToInt(Integer::parseInt)
                                .reduce((r, e) -> (r << 8) + e)
                                .orElse(0);
                        final int subnetAddressInt = hostAddressInt & subnetMaskInt;
                        final String subnetAddress =
                                ((subnetAddressInt >> 24) & 0xFF) + "." + ((subnetAddressInt >> 16) & 0xFF) + "."
                                        + ((subnetAddressInt >> 8) & 0xFF) + "." + (subnetAddressInt & 0xFF);
                        final String subnet = subnetAddress + '/' + subnetPrefixLength;
                        if (!subnets.contains(subnet) && !subnet.equals("0.0.0.0/0")) {
                            subnets.add(subnet);
                            hosts.add(hostAddress);
                            log.info("Network Config: Adding new subnet: {} address: {}", subnet, hostAddress);
                        }
                    }
                }

                hosts.add(externalIp);
                subnets.add("0.0.0.0/0");
                log.info("Network Config: Adding new subnet: 0.0.0.0/0 address: {}", externalIp);
            } catch (SocketException e) {
                throw new IllegalStateException(
                        "Network Config: Configuration failed please configure manually using ipconfig.xml", e);
            }
        }

        protected List<String> getSubnets() {
            if (subnets.isEmpty()) {
                return Arrays.asList("0.0.0.0/0");
            }

            return subnets;
        }

        protected List<String> getHosts() {
            if (hosts.isEmpty()) {
                return Arrays.asList("127.0.0.1");
            }

            return hosts;
        }
    }
}
