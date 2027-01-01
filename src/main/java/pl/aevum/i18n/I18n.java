package pl.aevum.i18n;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.PropertyResourceBundle;
import java.util.ResourceBundle;

/** Napisy z languageProperties/messages*.properties wczytywane jawnie jako UTF-8. */
public final class I18n {

    private static final String BASENAME = "languageProperties/messages";
    private static final ResourceBundle.Control UTF8 = new Utf8Control();
    // Domyslnie ANGIELSKI: brak messages_en.properties -> bazowy messages.properties (EN).
    private static ResourceBundle bundle = ResourceBundle.getBundle(BASENAME, Locale.ENGLISH, UTF8);

    private I18n() { }

    public static void setLocale(Locale locale) {
        bundle = ResourceBundle.getBundle(BASENAME, locale, UTF8);
    }

    public static String get(String key) {
        try {
            return bundle.getString(key);
        } catch (MissingResourceException e) {
            return key;
        }
    }

    public static String get(String key, Object... args) {
        return MessageFormat.format(get(key), args);
    }

    private static final class Utf8Control extends ResourceBundle.Control {
        @Override
        public Locale getFallbackLocale(String baseName, Locale locale) {
            return null;   // bez tego "en" spadloby do locale SYSTEMU (pl), nie do bazowego pliku
        }

        @Override
        public ResourceBundle newBundle(String baseName, Locale locale, String format,
                                        ClassLoader loader, boolean reload) throws IOException {
            String resourceName = toResourceName(toBundleName(baseName, locale), "properties");
            try (InputStream is = loader.getResourceAsStream(resourceName)) {
                if (is == null) return null;
                try (Reader r = new InputStreamReader(is, StandardCharsets.UTF_8)) {
                    return new PropertyResourceBundle(r);
                }
            }
        }
    }
}