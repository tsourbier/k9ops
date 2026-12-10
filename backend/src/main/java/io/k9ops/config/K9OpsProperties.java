package io.k9ops.config;

import java.util.Arrays;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Typed K9Ops configuration bound from {@code k9ops.*}. */
@ConfigurationProperties(prefix = "k9ops")
public class K9OpsProperties {

    private final Security security = new Security();
    private final Installation installation = new Installation();
    private final Secrets secrets = new Secrets();
    private final Audit audit = new Audit();

    public Security getSecurity() {
        return security;
    }

    public Installation getInstallation() {
        return installation;
    }

    public Secrets getSecrets() {
        return secrets;
    }

    public Audit getAudit() {
        return audit;
    }

    public static class Security {
        private String cookieName = "K9OPS_SESSION";
        private boolean cookieSecure = true;
        private boolean allowInsecureCookies = false;
        private int sessionIdleMinutes = 30;
        private int sessionAbsoluteHours = 12;
        private int restrictedSessionMinutes = 5;
        private String trustedProxies = "";

        public String getCookieName() {
            return cookieName;
        }

        public void setCookieName(String cookieName) {
            this.cookieName = cookieName;
        }

        public boolean isCookieSecure() {
            return cookieSecure;
        }

        public void setCookieSecure(boolean cookieSecure) {
            this.cookieSecure = cookieSecure;
        }

        public boolean isAllowInsecureCookies() {
            return allowInsecureCookies;
        }

        public void setAllowInsecureCookies(boolean allowInsecureCookies) {
            this.allowInsecureCookies = allowInsecureCookies;
        }

        public int getSessionIdleMinutes() {
            return sessionIdleMinutes;
        }

        public void setSessionIdleMinutes(int sessionIdleMinutes) {
            this.sessionIdleMinutes = sessionIdleMinutes;
        }

        public int getSessionAbsoluteHours() {
            return sessionAbsoluteHours;
        }

        public void setSessionAbsoluteHours(int sessionAbsoluteHours) {
            this.sessionAbsoluteHours = sessionAbsoluteHours;
        }

        public int getRestrictedSessionMinutes() {
            return restrictedSessionMinutes;
        }

        public void setRestrictedSessionMinutes(int restrictedSessionMinutes) {
            this.restrictedSessionMinutes = restrictedSessionMinutes;
        }

        public String getTrustedProxies() {
            return trustedProxies;
        }

        public void setTrustedProxies(String trustedProxies) {
            this.trustedProxies = trustedProxies;
        }

        public List<String> trustedProxyList() {
            return Arrays.stream(trustedProxies.split(","))
                    .map(String::trim)
                    .filter(value -> !value.isEmpty())
                    .toList();
        }
    }

    public static class Installation {
        private long advisoryLockKey = 907001L;

        public long getAdvisoryLockKey() {
            return advisoryLockKey;
        }

        public void setAdvisoryLockKey(long advisoryLockKey) {
            this.advisoryLockKey = advisoryLockKey;
        }
    }

    public static class Secrets {
        private String provider = "local";
        private final OpenBao openbao = new OpenBao();
        private final Local local = new Local();

        public String getProvider() {
            return provider;
        }

        public void setProvider(String provider) {
            this.provider = provider;
        }

        public OpenBao getOpenbao() {
            return openbao;
        }

        public Local getLocal() {
            return local;
        }
    }

    public static class OpenBao {
        private String address = "";
        private String token = "";
        private String mount = "secret";

        public String getAddress() {
            return address;
        }

        public void setAddress(String address) {
            this.address = address;
        }

        public String getToken() {
            return token;
        }

        public void setToken(String token) {
            this.token = token;
        }

        public String getMount() {
            return mount;
        }

        public void setMount(String mount) {
            this.mount = mount;
        }
    }

    public static class Local {
        private String keyFile = "";
        private String directory = "./.k9ops-secrets";

        public String getKeyFile() {
            return keyFile;
        }

        public void setKeyFile(String keyFile) {
            this.keyFile = keyFile;
        }

        public String getDirectory() {
            return directory;
        }

        public void setDirectory(String directory) {
            this.directory = directory;
        }
    }

    public static class Audit {
        private int retentionDays = 365;

        public int getRetentionDays() {
            return retentionDays;
        }

        public void setRetentionDays(int retentionDays) {
            this.retentionDays = retentionDays;
        }
    }
}
