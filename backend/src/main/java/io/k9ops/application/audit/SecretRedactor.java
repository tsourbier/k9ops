package io.k9ops.application.audit;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Central redaction policy for logs and audit details. Any key that may carry a
 * credential, token or secret reference is replaced before persistence or
 * logging. This is deliberately conservative.
 */
@Component
public class SecretRedactor {

    public static final String REDACTED = "[REDACTED]";

    private static final Pattern SENSITIVE_KEY = Pattern.compile(
            ".*(password|passwd|secret|token|credential|private[_-]?key|privatekey|totp|"
                    + "authorization|cookie|session[_-]?id|salt|hash).*",
            Pattern.CASE_INSENSITIVE);

    private static final Pattern SECRET_IN_TEXT = Pattern.compile(
            "(?i)([\"']?(?:password|passwd|secret|token|credential|private[_-]?key|totp|"
                    + "authorization|set-cookie|session)[\"']?\\s*[:=]\\s*)"
                    + "(\"[^\"]*\"|'[^']*'|[^\\s,;&}]+)");

    public Object redactValue(Object value) {
        if (value instanceof Map<?, ?> map) {
            return redactMap(map);
        }
        if (value instanceof List<?> list) {
            List<Object> redacted = new ArrayList<>(list.size());
            for (Object item : list) {
                redacted.add(redactValue(item));
            }
            return redacted;
        }
        if (value instanceof String text) {
            return redactText(text);
        }
        return value;
    }

    public Map<String, Object> redactMap(Map<?, ?> map) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (map == null) {
            return result;
        }
        map.forEach((key, value) -> {
            String name = String.valueOf(key);
            if (isSensitiveKey(name)) {
                result.put(name, REDACTED);
            } else {
                result.put(name, redactValue(value));
            }
        });
        return result;
    }

    public String redactText(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        Matcher matcher = SECRET_IN_TEXT.matcher(text);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            matcher.appendReplacement(out, Matcher.quoteReplacement(matcher.group(1) + "\"" + REDACTED + "\""));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    public boolean isSensitiveKey(String key) {
        return key != null && SENSITIVE_KEY.matcher(key).matches();
    }

    public String describe(String value) {
        return value == null ? null : REDACTED;
    }

    public String normalize(String value) {
        return value == null ? null : value.toLowerCase(Locale.ROOT);
    }
}
