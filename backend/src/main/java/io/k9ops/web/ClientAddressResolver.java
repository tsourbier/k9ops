package io.k9ops.web;

import io.k9ops.config.K9OpsProperties;
import jakarta.servlet.http.HttpServletRequest;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/** Resolves the client address and only trusts forwarded headers from configured proxies. */
@Component
public class ClientAddressResolver {

    private final List<Cidr> trusted;

    public ClientAddressResolver(K9OpsProperties properties) {
        List<Cidr> ranges = new ArrayList<>();
        for (String value : properties.getSecurity().trustedProxyList()) {
            try {
                ranges.add(Cidr.parse(value));
            } catch (RuntimeException ignored) {
                // Invalid entries are ignored; fail closed by not trusting them.
            }
        }
        this.trusted = List.copyOf(ranges);
    }

    public String resolve(HttpServletRequest request) {
        String remote = request.getRemoteAddr();
        if (isTrusted(remote)) {
            String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                String first = forwarded.split(",")[0].trim();
                if (!first.isBlank()) {
                    return first;
                }
            }
        }
        return remote;
    }

    public boolean isTrusted(String address) {
        if (address == null || trusted.isEmpty()) {
            return false;
        }
        for (Cidr cidr : trusted) {
            if (cidr.contains(address)) {
                return true;
            }
        }
        return false;
    }

    record Cidr(byte[] network, int prefix) {

        static Cidr parse(String value) {
            try {
                String[] parts = value.split("/");
                InetAddress address = InetAddress.getByName(parts[0]);
                int prefix = parts.length == 2 ? Integer.parseInt(parts[1]) : address.getAddress().length * 8;
                return new Cidr(address.getAddress(), prefix);
            } catch (Exception e) {
                throw new IllegalArgumentException("Invalid CIDR: " + value, e);
            }
        }

        boolean contains(String candidate) {
            try {
                byte[] bytes = InetAddress.getByName(candidate).getAddress();
                if (bytes.length != network.length) {
                    return false;
                }
                int remaining = prefix;
                for (int i = 0; i < bytes.length; i++) {
                    int bits = Math.min(remaining, 8);
                    if (bits <= 0) {
                        return true;
                    }
                    int mask = 0xFF << (8 - bits);
                    if ((bytes[i] & mask) != (network[i] & mask)) {
                        return false;
                    }
                    remaining -= bits;
                }
                return true;
            } catch (Exception e) {
                return false;
            }
        }
    }
}
