package com.bookstore.customer.domain;

import com.bookstore.shared.kernel.error.ValidationException;
import com.bookstore.shared.kernel.validation.Guard;

import java.util.Arrays;
import java.util.Locale;

/**
 * The language and colour theme a customer chose for the pages, kept with the account so they
 * follow the customer from one device to another (ACC-8).
 *
 * @param language the language of the pages
 * @param theme    the colour theme
 */
public record Preferences(Language language, Theme theme) {

    /** What a new account starts with: Turkish, and the device's own light or dark setting. */
    public static final Preferences DEFAULT = new Preferences(Language.TR, Theme.SYSTEM);

    /** Checks that both values are given. */
    public Preferences {
        Guard.requireNonNull(language, "language");
        Guard.requireNonNull(theme, "theme");
    }

    /**
     * Reads the preferences as the pages send them.
     *
     * @param language the language code, {@code "tr"} or {@code "en"}, in any case
     * @param theme    the theme, {@code "system"}, {@code "light"} or {@code "dark"}, in any case
     * @return the preferences
     * @throws ValidationException if either value is unknown
     */
    public static Preferences of(String language, String theme) {
        return new Preferences(parse(Language.class, language, "language"), parse(Theme.class, theme, "theme"));
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String code, String field) {
        String wanted = Guard.requireText(code, field, 20).toUpperCase(Locale.ROOT);
        return Arrays.stream(type.getEnumConstants())
                .filter(constant -> constant.name().equals(wanted))
                .findFirst()
                .orElseThrow(() -> new ValidationException(field, "must be one of "
                        + Arrays.toString(type.getEnumConstants()).toLowerCase(Locale.ROOT)));
    }

    /** The languages the pages are written in. */
    public enum Language {

        /** Turkish, the default. */
        TR,

        /** English. */
        EN;

        /** @return the code the pages use, for example {@code "tr"} */
        public String code() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** The colour themes of the pages. */
    public enum Theme {

        /** Follows the device's light or dark setting. */
        SYSTEM,

        /** Always light. */
        LIGHT,

        /** Always dark. */
        DARK;

        /** @return the code the pages use, for example {@code "dark"} */
        public String code() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
