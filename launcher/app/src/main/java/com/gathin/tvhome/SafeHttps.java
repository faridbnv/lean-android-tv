package com.gathin.tvhome;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.URL;
import java.util.Locale;
import javax.net.ssl.HttpsURLConnection;

/**
 * The launcher's one way out to the network: HTTPS GET of a bounded body from a public host. Every hop (redirects
 * included) is re-checked: https on 443 only, no credentials or local names, every resolved address public.
 * Timeouts are short and the body is capped, so a slow or huge answer is dropped, never buffered.
 */
final class SafeHttps {
    /** Identifies the client to public APIs that ask for one (Wikimedia's policy); no device or account data. */
    static final String USER_AGENT = "lean-android-tv/3.4 (open-source Android TV launcher)";

    private SafeHttps() {
    }

    /**
     * The body of a 200 answer whose Content-Type starts with typePrefix, or null for anything else: a refused
     * address, more than three redirects, another status, another type, or a body over maxBytes.
     */
    static byte[] get(String source, String typePrefix, int maxBytes) throws Exception {
        URL url = new URL(source);
        for (int redirect = 0; redirect < 3; redirect++) {
            if (!allowed(url)) return null;
            for (InetAddress address : InetAddress.getAllByName(url.getHost())) {
                if (!publicAddress(address)) return null;
            }
            HttpsURLConnection connection = (HttpsURLConnection) url.openConnection();
            connection.setConnectTimeout(4000);
            connection.setReadTimeout(4000);
            connection.setInstanceFollowRedirects(false);
            connection.setRequestProperty("User-Agent", USER_AGENT);
            try {
                int status = connection.getResponseCode();
                if (status >= 300 && status < 400) {
                    String location = connection.getHeaderField("Location");
                    if (location == null) return null;
                    url = new URL(url, location);
                    continue;
                }
                if (status != 200 || connection.getContentLengthLong() > maxBytes) return null;
                String type = connection.getContentType();
                if (type == null || !type.toLowerCase(Locale.ROOT).startsWith(typePrefix)) return null;
                try (InputStream input = connection.getInputStream()) {
                    return read(input, maxBytes);
                }
            } finally {
                connection.disconnect();
            }
        }
        return null;
    }

    static boolean allowed(URL url) {
        if (!"https".equals(url.getProtocol()) || url.getUserInfo() != null || url.getPort() != -1 && url.getPort() != 443) return false;
        String host = url.getHost().toLowerCase(Locale.ROOT);
        // DNS addresses are checked on every redirect in get(); HTTPS and certificate validation stay Android's.
        return !host.isEmpty() && !host.equals("localhost") && !host.endsWith(".localhost")
                && !host.endsWith(".local") && !host.endsWith(".lan") && !host.endsWith(".home");
    }

    static boolean publicAddress(InetAddress address) {
        byte[] a = address.getAddress();
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress()) return false;
        if (a.length == 16) return (a[0] & 0xFE) != 0xFC;
        int first = a[0] & 255, second = a[1] & 255;
        return first != 0 && first < 224 && !(first == 100 && second >= 64 && second <= 127);
    }

    /** The whole stream, or null once it passes maxBytes. */
    static byte[] read(InputStream input, int maxBytes) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int count;
        while ((count = input.read(buffer)) != -1) {
            if (output.size() + count > maxBytes) return null;
            output.write(buffer, 0, count);
        }
        return output.toByteArray();
    }
}
