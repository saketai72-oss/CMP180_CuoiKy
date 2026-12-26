package chess.common.util;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;

/**
 * Network address helpers built on java.net.InetAddress (CMP180 Ch. 4).
 */
public final class NetworkUtils {
    public static final int DEFAULT_TCP_PORT = 5050;
    public static final int DEFAULT_RMI_PORT = 1099;
    public static final String MULTICAST_GROUP = "239.255.0.180";
    public static final int MULTICAST_PORT = 4446;

    private NetworkUtils() {}

    /**
     * Finds the machine's preferred LAN IPv4 address (site-local, non-loopback), falling back to localhost.
     */
    public static String getPreferredLanAddress() {
        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            String fallback = null;
            while (ifaces != null && ifaces.hasMoreElements()) {
                NetworkInterface nif = ifaces.nextElement();
                if (!nif.isUp() || nif.isLoopback() || nif.isVirtual()) continue;
                String display = nif.getDisplayName().toLowerCase();
                if (display.contains("virtual") || display.contains("vmware")
                        || display.contains("vbox") || display.contains("hyper-v")
                        || display.contains("wsl")) {
                    continue;
                }
                Enumeration<InetAddress> addrs = nif.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                        if (addr.isSiteLocalAddress()) {
                            return addr.getHostAddress();
                        }
                        if (fallback == null) {
                            fallback = addr.getHostAddress();
                        }
                    }
                }
            }
            if (fallback != null) return fallback;
            return InetAddress.getLocalHost().getHostAddress();
        } catch (Exception e) {
            return "127.0.0.1";
        }
    }

    /**
     * Picks an active multicast-capable IPv4 network interface (preferring LAN, then loopback).
     */
    public static NetworkInterface findMulticastInterface() {
        try {
            NetworkInterface loopback = null;
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            while (ifaces != null && ifaces.hasMoreElements()) {
                NetworkInterface nif = ifaces.nextElement();
                if (!nif.isUp() || !nif.supportsMulticast()) continue;
                boolean hasIpv4 = false;
                boolean isSiteLocal = false;
                Enumeration<InetAddress> addrs = nif.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (addr instanceof Inet4Address) {
                        hasIpv4 = true;
                        if (addr.isSiteLocalAddress()) isSiteLocal = true;
                    }
                }
                if (!hasIpv4) continue;
                if (nif.isLoopback()) {
                    loopback = nif;
                    continue;
                }
                String display = nif.getDisplayName().toLowerCase();
                if (isSiteLocal && !display.contains("virtual") && !display.contains("vmware")
                        && !display.contains("vbox") && !display.contains("wsl")) {
                    return nif;
                }
            }
            return loopback;
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean isHostReachable(String host, int timeoutMs) {
        try {
            InetAddress addr = InetAddress.getByName(host);
            return addr.isReachable(timeoutMs);
        } catch (IOException e) {
            return false;
        }
    }

    public static String formatClock(long ms) {
        long clamped = Math.max(0, ms);
        long totalSeconds = (clamped + 999) / 1000;
        long minutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }
}
