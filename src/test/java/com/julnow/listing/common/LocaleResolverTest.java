package com.julnow.listing.common;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class LocaleResolverTest {

    @Test
    void englishAndKhmerAreKept() {
        assertEquals("en", LocaleResolver.resolve("en"));
        assertEquals("km", LocaleResolver.resolve("km"));
    }

    @Test
    void regionAndWeightAreIgnored() {
        assertEquals("km", LocaleResolver.resolve("km-KH,km;q=0.9,en;q=0.8"));
        assertEquals("en", LocaleResolver.resolve("EN-us"));
    }

    @Test
    void underscoreRegionIsIgnored() {
        assertEquals("km", LocaleResolver.resolve("km_KH"));
        assertEquals("en", LocaleResolver.resolve("EN_us"));
        assertEquals("en", LocaleResolver.resolve("fr_FR"));
    }

    @Test
    void otherLanguageFallsBackToEnglish() {
        assertEquals("en", LocaleResolver.resolve("zh"));
        assertEquals("en", LocaleResolver.resolve("zh-CN,zh;q=0.9"));
        assertEquals("en", LocaleResolver.resolve("*"));
    }

    @Test
    void brokenHeaderFallsBackToEnglish() {
        assertEquals("en", LocaleResolver.resolve(","));
        assertEquals("en", LocaleResolver.resolve(";"));
        assertEquals("en", LocaleResolver.resolve("-"));
        assertEquals("en", LocaleResolver.resolve(",km"));
    }

    @Test
    void missingOrEmptyHeaderFallsBackToEnglish() {
        assertEquals("en", LocaleResolver.resolve(null));
        assertEquals("en", LocaleResolver.resolve(""));
        assertEquals("en", LocaleResolver.resolve("   "));
    }
}
