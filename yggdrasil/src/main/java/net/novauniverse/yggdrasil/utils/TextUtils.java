package net.novauniverse.yggdrasil.utils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextColor;

import java.util.Locale;
import java.util.Random;

/**
 * This class contains some Unicode characters and utils to convert data to text
 *
 * @author Zeeraa
 */
public class TextUtils {
    /**
     * Heart in Unicode
     * <p>
     * <a href="https://www.compart.com/en/unicode/U+2764">https://www.compart.com/en/unicode/U+2764</a>
     */
    public static final String ICON_HEARTH = Character.toString((char) 2764);

    /**
     * The Radioactive Sign in Unicode
     * <p>
     * <a href="https://www.compart.com/en/unicode/U+2622">https://www.compart.com/en/unicode/U+2622</a>
     */
    public static final String ICON_RADIOACTIVE = Character.toString((char) 9762);

    /**
     * Quarter Note in Unicode
     * <p>
     * <a href="https://www.compart.com/en/unicode/U+2669">https://www.compart.com/en/unicode/U+2669</a>
     */
    public static final String ICON_NOTE = Character.toString((char) 2669);

    /**
     * The Hammer and Pick in Unicode
     * <p>
     * <a href="https://www.compart.com/en/unicode/U+2692">https://www.compart.com/en/unicode/U+2692</a>
     */
    public static final String ICON_TOOLS = Character.toString((char) 9762);

    /**
     * Crossed Swords in Unicode
     * <p>
     * <a href="https://www.compart.com/en/unicode/U+2694">https://www.compart.com/en/unicode/U+2694</a>
     */
    public static final String ICON_SWORDS = Character.toString((char) 9762);

    /**
     * Warning Sign in Unicode
     * <p>
     * <a href="https://www.compart.com/en/unicode/U+26A0">https://www.compart.com/en/unicode/U+26A0</a>
     */
    public static final String ICON_WARNING = Character.toString((char) 9888);

    /**
     * Black star in Unicode
     * <p>
     * <a href="https://www.compart.com/en/unicode/U+2605">https://www.compart.com/en/unicode/U+2605</a>
     */
    public static final String ICON_BLACK_STAR = Character.toString((char) 2605);

    /**
     * White star in Unicode
     * <p>
     * <a href="https://www.compart.com/en/unicode/U+2606">https://www.compart.com/en/unicode/U+2606</a>
     */
    public static final String ICON_WHITE_STAR = Character.toString((char) 2606);

    /**
     * Skull and Crossbones in Unicode
     * <p>
     * <a href="https://www.compart.com/en/unicode/U+2620">https://www.compart.com/en/unicode/U+2620</a>
     */
    public static final String ICON_SKULL_AND_CROSSBONES = Character.toString((char) 2620);

    /**
     * Get the ordinal name of a number<br>
     * Code from <a href=
     * "https://stackoverflow.com/questions/6810336/is-there-a-way-in-java-to-convert-an-integer-to-its-ordinal-name">https://stackoverflow.com/questions/6810336/is-there-a-way-in-java-to-convert-an-integer-to-its-ordinal-name</a>
     *
     * @param i Number
     * @return Ordinal name for the number
     */
    public static String ordinal(int i) {
        String[] suffixes = new String[] { "th", "st", "nd", "rd", "th", "th", "th", "th", "th", "th" };
        return switch (i % 100) {
            case 11, 12, 13 -> i + "th";
            default -> i + suffixes[i % 10];
        };
    }

    /**
     * Convert time to string in the following format: 1 hour 10 minutes and 4
     * seconds
     *
     * @param seconds The amount of seconds
     * @return The time formated as text
     */
    public static String formatTimeToText(long seconds) {
        int h = (int) (seconds / 3600);
        int m = (int) ((seconds % 3600) / 60);
        int s = (int) (seconds % 60);

        String time = "";

        if (h > 0) {
            time += h + " hours";
            if (m > 0 && s > 0) {
                time += " ";
            } else if (m > 0 || s > 0) {
                time += " and ";
            }
        }

        if (m > 0) {
            time += m + " minutes";
            if (s > 0) {
                time += " and ";
            }
        }

        if (s > 0) {
            time += s + " seconds";
        }

        return time;
    }

    /**
     * Convert time to string in the following format: 1:12:4
     *
     * @param seconds The amount of seconds
     * @return The time formated as text
     */
    public static String formatTimeToHMS(long seconds) {
        return secondsToTime(seconds);
    }

    /**
     * Convert seconds to mm:ss string
     *
     * @param seconds Seconds to convert
     * @return String with seconds in mm:ss format
     */
    public static String secondsToMinutesSeconds(int seconds) {
        return String.format("%02d:%02d", seconds / 60, seconds % 60);
    }

    /**
     * Convert seconds to mm:ss string
     *
     * @param seconds Seconds to convert
     * @return String with seconds in mm:ss format
     */
    public static String secondsToMinutesSeconds(long seconds) {
        return String.format("%02d:%02d", seconds / 60, seconds % 60);
    }

    /**
     * Convert seconds to time. If the time is larger then 1 hour it will display in
     * HH:mm:ss format and if the time is less than 1 hour it will display in mm:ss
     * format
     *
     * @param seconds Time in seconds
     * @return Formated time
     */
    public static String secondsToTime(int seconds) {
        return TextUtils.secondsToTime((long) seconds);
    }

    /**
     * Convert seconds to time. If the time is larger then 1 hour it will display in
     * HH:mm:ss format and if the time is less than 1 hour it will display in mm:ss
     * format
     *
     * @param seconds Time in seconds
     * @return Formated time
     */
    public static String secondsToTime(long seconds) {
        int h = (int) (seconds / 3600);
        int m = (int) ((seconds % 3600) / 60);
        int s = (int) (seconds % 60);

        if (h > 0) {
            return String.format("%02d:%02d:%02d", h, m, s);
        } else {
            return String.format("%02d:%02d", m, s);
        }
    }

    /**
     * Returns one of the provided strings
     *
     * @param strings The strings to use
     * @return One random of the provided strings or <code>null</code> if there were
     *         no strings provided
     */
    public static String randomProvidedString(String... strings) {
        return TextUtils.randomProvidedString(new Random(), strings);
    }

    /**
     * Returns one of the provided strings
     *
     * @param random  The random instance to use
     * @param strings The strings to use
     * @return One random of the provided strings or <code>null</code> if there were
     *         no strings provided
     */
    public static String randomProvidedString(Random random, String... strings) {
        if (strings.length == 0) {
            return null;
        }

        return strings[random.nextInt(strings.length)];
    }

    /**
     * Formats TPS using a smooth RGB gradient from red through yellow to green.
     * Values are clamped to 0–20 for display, and values above 20 receive a star.
     *
     * @param tps measured ticks per second
     * @return colored TPS text
     */
    public static TextComponent formatTPS(double tps) {
        double normalizedTps = Double.isNaN(tps) ? 0.0 : Math.clamp(tps, 0.0, 20.0);
        String value = String.format(Locale.ROOT, "%.2f", Math.round(normalizedTps * 100.0) / 100.0);
        String prefix = tps > 20.0 ? "*" : "";
        return Component.text(prefix + value, tpsColor(normalizedTps));
    }

    private static TextColor tpsColor(double tps) {
        if (tps <= 10.0) {
            return interpolateColor(0xFF5555, 0xFFFF55, tps / 10.0);
        }
        return interpolateColor(0xFFFF55, 0x55FF55, (tps - 10.0) / 10.0);
    }

    private static TextColor interpolateColor(int startRgb, int endRgb, double amount) {
        double boundedAmount = Math.clamp(amount, 0.0, 1.0);
        int red = interpolateChannel((startRgb >> 16) & 0xFF, (endRgb >> 16) & 0xFF, boundedAmount);
        int green = interpolateChannel((startRgb >> 8) & 0xFF, (endRgb >> 8) & 0xFF, boundedAmount);
        int blue = interpolateChannel(startRgb & 0xFF, endRgb & 0xFF, boundedAmount);
        return TextColor.color(red, green, blue);
    }

    private static int interpolateChannel(int start, int end, double amount) {
        return (int) Math.round(start + (end - start) * amount);
    }

    /**
     * Back in the days when we developed the initial version of the tournament I decided to ask ChatGPT to write a function that converts English text to uwu language.
     * I feel like I cant let that part of history die, so I will keep it here for future generations to see.
     *
     * @param input The text you want to ruin
     * @return regret
     */
    public static String englishToUwU(String input) {
        String[] words = input.split(" ");
        StringBuilder outputBuilder = new StringBuilder();

        for (String word : words) {
            if (word.length() == 1) {
                outputBuilder.append(word).append("w");
                continue;
            }

            if (word.endsWith("r")) {
                word = word.substring(0, word.length() - 1) + "w";
            }

            String[] vowels = {"a", "e", "i", "o", "u"};
            for (String vowel : vowels) {
                word = word.replaceAll(vowel, vowel + "w" + vowel);
            }

            outputBuilder.append(word).append(" ");
        }

        return outputBuilder.toString();
    }
}
