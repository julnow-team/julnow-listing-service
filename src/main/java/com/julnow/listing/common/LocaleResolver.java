package com.julnow.listing.common;

import java.util.List;
import java.util.Locale;

// Turns the Accept-Language header into the language code used for names in the database
public final class LocaleResolver {

    public static final String DEFAULT_LOCALE = "en";
    // To add a language, add its code here (and allow it in the database CHECK)
    private static final List<String> SUPPORTED = List.of("en", "km");

    private LocaleResolver() {
    }

    // Returns "en" or "km". Missing, empty or unknown language gives "en"
    public static String resolve(String acceptLanguage) {
        if (acceptLanguage == null || acceptLanguage.isBlank()) {
            return DEFAULT_LOCALE;
        }
        // Header can be "km-KH,km;q=0.9,en;q=0.8": take the first entry, keep the language part
        // The -1 keeps empty parts, so a header like "," does not give an empty array
        String first = acceptLanguage.split(",", -1)[0].split(";", -1)[0].trim();
        String language = first.split("[-_]", -1)[0].toLowerCase(Locale.ROOT);
        return SUPPORTED.contains(language) ? language : DEFAULT_LOCALE;
    }
}
