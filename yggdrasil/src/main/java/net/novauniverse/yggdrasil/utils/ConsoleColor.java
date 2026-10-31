package net.novauniverse.yggdrasil.utils;

/**
 * This class contains utilities to set the color in the console of a java
 * application
 */
public class ConsoleColor {
    /** Creates a console-color utility instance. */
    public ConsoleColor() {
    }

    /** ANSI escape sequence that resets all console text formatting. */
    public static final String RESET = "\033[0m";

    /** ANSI escape sequence for regular black foreground text. */
    public static final String BLACK = "\033[0;30m";
    /** ANSI escape sequence for regular red foreground text. */
    public static final String RED = "\033[0;31m";
    /** ANSI escape sequence for regular green foreground text. */
    public static final String GREEN = "\033[0;32m";
    /** ANSI escape sequence for regular yellow foreground text. */
    public static final String YELLOW = "\033[0;33m";
    /** ANSI escape sequence for regular blue foreground text. */
    public static final String BLUE = "\033[0;34m";
    /** ANSI escape sequence for regular purple foreground text. */
    public static final String PURPLE = "\033[0;35m";
    /** ANSI escape sequence for regular cyan foreground text. */
    public static final String CYAN = "\033[0;36m";
    /** ANSI escape sequence for regular white foreground text. */
    public static final String WHITE = "\033[0;37m";

    /** ANSI escape sequence for bold black foreground text. */
    public static final String BLACK_BOLD = "\033[1;30m";
    /** ANSI escape sequence for bold red foreground text. */
    public static final String RED_BOLD = "\033[1;31m";
    /** ANSI escape sequence for bold green foreground text. */
    public static final String GREEN_BOLD = "\033[1;32m";
    /** ANSI escape sequence for bold yellow foreground text. */
    public static final String YELLOW_BOLD = "\033[1;33m";
    /** ANSI escape sequence for bold blue foreground text. */
    public static final String BLUE_BOLD = "\033[1;34m";
    /** ANSI escape sequence for bold purple foreground text. */
    public static final String PURPLE_BOLD = "\033[1;35m";
    /** ANSI escape sequence for bold cyan foreground text. */
    public static final String CYAN_BOLD = "\033[1;36m";
    /** ANSI escape sequence for bold white foreground text. */
    public static final String WHITE_BOLD = "\033[1;37m";

    /** ANSI escape sequence for underlined black foreground text. */
    public static final String BLACK_UNDERLINED = "\033[4;30m";
    /** ANSI escape sequence for underlined red foreground text. */
    public static final String RED_UNDERLINED = "\033[4;31m";
    /** ANSI escape sequence for underlined green foreground text. */
    public static final String GREEN_UNDERLINED = "\033[4;32m";
    /** ANSI escape sequence for underlined yellow foreground text. */
    public static final String YELLOW_UNDERLINED = "\033[4;33m";
    /** ANSI escape sequence for underlined blue foreground text. */
    public static final String BLUE_UNDERLINED = "\033[4;34m";
    /** ANSI escape sequence for underlined purple foreground text. */
    public static final String PURPLE_UNDERLINED = "\033[4;35m";
    /** ANSI escape sequence for underlined cyan foreground text. */
    public static final String CYAN_UNDERLINED = "\033[4;36m";
    /** ANSI escape sequence for underlined white foreground text. */
    public static final String WHITE_UNDERLINED = "\033[4;37m";

    /** ANSI escape sequence for a black text background. */
    public static final String BLACK_BACKGROUND = "\033[40m";
    /** ANSI escape sequence for a red text background. */
    public static final String RED_BACKGROUND = "\033[41m";
    /** ANSI escape sequence for a green text background. */
    public static final String GREEN_BACKGROUND = "\033[42m";
    /** ANSI escape sequence for a yellow text background. */
    public static final String YELLOW_BACKGROUND = "\033[43m";
    /** ANSI escape sequence for a blue text background. */
    public static final String BLUE_BACKGROUND = "\033[44m";
    /** ANSI escape sequence for a purple text background. */
    public static final String PURPLE_BACKGROUND = "\033[45m";
    /** ANSI escape sequence for a cyan text background. */
    public static final String CYAN_BACKGROUND = "\033[46m";
    /** ANSI escape sequence for a white text background. */
    public static final String WHITE_BACKGROUND = "\033[47m";

    /** ANSI escape sequence for bright black foreground text. */
    public static final String BLACK_BRIGHT = "\033[0;90m";
    /** ANSI escape sequence for bright red foreground text. */
    public static final String RED_BRIGHT = "\033[0;91m";
    /** ANSI escape sequence for bright green foreground text. */
    public static final String GREEN_BRIGHT = "\033[0;92m";
    /** ANSI escape sequence for bright yellow foreground text. */
    public static final String YELLOW_BRIGHT = "\033[0;93m";
    /** ANSI escape sequence for bright blue foreground text. */
    public static final String BLUE_BRIGHT = "\033[0;94m";
    /** ANSI escape sequence for bright purple foreground text. */
    public static final String PURPLE_BRIGHT = "\033[0;95m";
    /** ANSI escape sequence for bright cyan foreground text. */
    public static final String CYAN_BRIGHT = "\033[0;96m";
    /** ANSI escape sequence for bright white foreground text. */
    public static final String WHITE_BRIGHT = "\033[0;97m";

    /** ANSI escape sequence for bold bright black foreground text. */
    public static final String BLACK_BOLD_BRIGHT = "\033[1;90m";
    /** ANSI escape sequence for bold bright red foreground text. */
    public static final String RED_BOLD_BRIGHT = "\033[1;91m";
    /** ANSI escape sequence for bold bright green foreground text. */
    public static final String GREEN_BOLD_BRIGHT = "\033[1;92m";
    /** ANSI escape sequence for bold bright yellow foreground text. */
    public static final String YELLOW_BOLD_BRIGHT = "\033[1;93m";
    /** ANSI escape sequence for bold bright blue foreground text. */
    public static final String BLUE_BOLD_BRIGHT = "\033[1;94m";
    /** ANSI escape sequence for bold bright purple foreground text. */
    public static final String PURPLE_BOLD_BRIGHT = "\033[1;95m";
    /** ANSI escape sequence for bold bright cyan foreground text. */
    public static final String CYAN_BOLD_BRIGHT = "\033[1;96m";
    /** ANSI escape sequence for bold bright white foreground text. */
    public static final String WHITE_BOLD_BRIGHT = "\033[1;97m";

    /** ANSI escape sequence for a bright black text background. */
    public static final String BLACK_BACKGROUND_BRIGHT = "\033[0;100m";
    /** ANSI escape sequence for a bright red text background. */
    public static final String RED_BACKGROUND_BRIGHT = "\033[0;101m";
    /** ANSI escape sequence for a bright green text background. */
    public static final String GREEN_BACKGROUND_BRIGHT = "\033[0;102m";
    /** ANSI escape sequence for a bright yellow text background. */
    public static final String YELLOW_BACKGROUND_BRIGHT = "\033[0;103m";
    /** ANSI escape sequence for a bright blue text background. */
    public static final String BLUE_BACKGROUND_BRIGHT = "\033[0;104m";
    /** ANSI escape sequence for a bright purple text background. */
    public static final String PURPLE_BACKGROUND_BRIGHT = "\033[0;105m";
    /** ANSI escape sequence for a bright cyan text background. */
    public static final String CYAN_BACKGROUND_BRIGHT = "\033[0;106m";
    /** ANSI escape sequence for a bright white text background. */
    public static final String WHITE_BACKGROUND_BRIGHT = "\033[0;107m";
}